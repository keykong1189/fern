package com.vidlingo.core.diarization

import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * WeSpeaker ResNet34 speaker embedding via LiteRT.
 * Signature (verified): in [1,500,80] float32, out [1,256] float32.
 * Input is Kaldi fbank with CMN applied; output is L2-normalized here.
 *
 * P1.2 change vs POC: Interpreter injected from [DiarizationModels], never closed.
 */
class EmbeddingEngine(
    private val interpreter: Interpreter,
) {
    private val inBuf = ByteBuffer.allocateDirect(500 * 80 * 4).order(ByteOrder.nativeOrder())
    private val outBuf = ByteBuffer.allocateDirect(256 * 4).order(ByteOrder.nativeOrder())
    private val fbank = Fbank()

    /** Embeds a snippet of 16 kHz PCM in [-1,1], tile-padding to 5.015 s. */
    fun embed(snippet: FloatArray, timings: MutableList<Long>? = null): FloatArray {
        val padded = fbank.tilePad80240(snippet)
        val features = fbank.compute(padded)
        fbank.cmn(features)
        require(features.size == 500 && features[0].size == 80) {
            "bad fbank shape ${features.size}x${features[0].size}"
        }
        inBuf.clear()
        for (frame in features) {
            for (v in frame) inBuf.putFloat(v)
        }
        inBuf.rewind()
        outBuf.rewind()
        val t0 = System.currentTimeMillis()
        interpreter.run(inBuf, outBuf)
        timings?.add(System.currentTimeMillis() - t0)

        outBuf.clear()
        val out = FloatArray(256) { outBuf.getFloat() }
        var norm = 0f
        for (v in out) norm += v * v
        norm = sqrt(norm)
        if (norm > 1e-8f) {
            for (i in out.indices) out[i] /= norm
        }
        return out
    }
}
