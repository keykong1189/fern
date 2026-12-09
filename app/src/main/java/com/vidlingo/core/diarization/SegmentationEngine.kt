package com.vidlingo.core.diarization

import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Streaming pyannote-segmentation-3.0 LiteRT engine.
 *
 * Signature (verified in P0/P1.1):
 *   in  args_0         [1, 1, 16000]   float32  1 s @16 kHz in [-1,1]
 *   in  args_1         [2, 8, 1, 128]  float32  LSTM state (zeros initially)
 *   out output_0       [1, 56, 7]      float32  powerset log-probabilities (logits)
 *   out output_1       [2, 8, 1, 128]  float32  next LSTM state
 *
 * P1.2 change vs POC: the Interpreter is injected from [DiarizationModels] and
 * never closed here. Buffers are per-call scratch (thread-confined to the single
 * analysis coroutine), so a single engine instance can be reused for the whole run.
 */
class SegmentationEngine(
    private val interpreter: Interpreter,
) {
    private val inAudio = ByteBuffer.allocateDirect(16000 * 4).order(ByteOrder.nativeOrder())
    private val inState = ByteBuffer.allocateDirect(2 * 8 * 1 * 128 * 4).order(ByteOrder.nativeOrder())
    private val outPost = ByteBuffer.allocateDirect(56 * 7 * 4).order(ByteOrder.nativeOrder())
    private val outState = ByteBuffer.allocateDirect(2 * 8 * 1 * 128 * 4).order(ByteOrder.nativeOrder())
    // Numeric tensor indices in this model are 7483/7485, NOT 0/1 — must bind by name.
    private val inputs = mapOf("args_0" to inAudio as Any, "args_1" to inState as Any)
    private val outputs = mapOf("output_0" to outPost as Any, "output_1" to outState as Any)

    /**
     * Segment 16 kHz PCM. Only full 1 s chunks are handled (remainder dropped).
     * @param overlapMs fixed 0 in production per the A/C decision; kept as a
     *   parameter only so the P0 0/200/500 comparison remains reproducible.
     */
    fun segment(samples: FloatArray, overlapMs: Int = 0): SegResult {
        resetState()
        return segmentChunk(samples, overlapMs)
    }

    /** 重置 LSTM state。仅整段重新开始时调用；分块流式推理不能调用。 */
    fun resetState() {
        inState.clear()
        for (i in 0 until 2 * 8 * 1 * 128) inState.putFloat(0f)
    }

    /**
     * 流式分段：保留上一块留下的 LSTM state，避免整片 PCM 一次性驻留堆内。
     * P1.4 真机全片 OOM 修复（375MB FloatArray → 每 5s 一块约 640KB）。
     */
    fun segmentChunk(samples: FloatArray, overlapMs: Int = 0): SegResult {
        val chunkSize = 16000
        if (samples.size < chunkSize) return SegResult(emptyArray(), 0f, emptyList())
        val hop = if (overlapMs > 0) 16000 - (overlapMs * 16) else chunkSize
        val keepFrames = if (overlapMs > 0) 56 - (overlapMs * 56 / 1000) else 56
        // 56 frames per second -> 1000/56 ms per frame (NOT chunkSize/56).
        val frameMs = 1000f / 56f

        val allClasses = mutableListOf<Int>()
        val timings = mutableListOf<Long>()
        var pos = 0
        var chunkIndex = 0
        while (pos + chunkSize <= samples.size) {
            inAudio.clear()
            var i = 0
            while (i < chunkSize) {
                inAudio.putFloat(samples[pos + i].coerceIn(-1f, 1f))
                i++
            }
            inAudio.rewind()
            inState.rewind()
            outPost.clear()
            outState.clear()
            val t0 = System.currentTimeMillis()
            interpreter.runSignature(inputs, outputs, "serving_default")
            timings.add(System.currentTimeMillis() - t0)

            outPost.rewind()
            val post = FloatArray(56 * 7)
            for (i in post.indices) post[i] = outPost.getFloat()

            val from = if (chunkIndex == 0) 0 else 56 - keepFrames
            for (f in from until 56) {
                var bestClass = 0
                var bestVal = post[f * 7]
                for (c in 1 until 7) {
                    val v = post[f * 7 + c]
                    if (v > bestVal) {
                        bestVal = v
                        bestClass = c
                    }
                }
                allClasses.add(bestClass)
            }

            outState.rewind()
            val stateArr = FloatArray(2 * 8 * 1 * 128)
            for (i in stateArr.indices) stateArr[i] = outState.getFloat()
            inState.clear()
            for (v in stateArr) inState.putFloat(v)

            pos += hop
            chunkIndex++
        }
        return SegResult(
            classes = allClasses.toIntArray().let { arr -> Array(arr.size) { arr[it] } },
            frameMs = frameMs,
            chunkTimingsMs = timings,
        )
    }

    data class SegResult(
        val classes: Array<Int>,
        val frameMs: Float,
        val chunkTimingsMs: List<Long>,
    )

    companion object {
        /** Powerset classes: ∅, s1, s2, s3, s1s2, s1s3, s2s3 */
        val POWERSET = arrayOf(
            emptySet<Int>(),
            setOf(0), setOf(1), setOf(2),
            setOf(0, 1), setOf(0, 2), setOf(1, 2),
        )
        const val FRAMES_PER_10S = 560
    }
}
