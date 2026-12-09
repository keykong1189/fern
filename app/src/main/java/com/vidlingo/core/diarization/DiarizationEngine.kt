package com.vidlingo.core.diarization

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Singleton entry point for the diarization branch (strategy C).
 *
 * Lifecycle硬约束 (P1.2): the two LiteRT interpreters are created exactly once
 * by [DiarizationModels] and kept for the whole process. This engine NEVER
 * creates/closes a model per inference, avoiding the MuMu `close()` SIGABRT.
 *
 * Graceful degradation硬约束: any failure — including `UnsatisfiedLinkError`
 * from a missing .so — is caught, logged, and converted to `null`. The ASR
 * Worker treats `null` as "no speaker labels" and continues Moonshine normally.
 */
object DiarizationEngine {

    private const val TAG = "DiarizationEngine"

    @Volatile
    private var pipeline: DiarizationPipeline? = null
    private val lock = Any()
    /** 单例的 ByteBuffer scratch 不是线程安全的；多个 Worker 也必须串行跑。 */
    private val runMutex = Mutex()

    /**
     * Optional warm-up — call from a background thread when entering an
     * analysis pipeline so first-run model load is not on the critical path.
     * Safe to call repeatedly; failures are swallowed (degradation).
     * @return true if the engine is ready.
     */
    fun warmUp(context: Context): Boolean = try {
        pipeline(context)
        true
    } catch (t: Throwable) {
        Log.w(TAG, "warmUp failed, speaker labels disabled", t)
        false
    }

    fun isReady(): Boolean = pipeline != null

    /**
     * Run diarization over an on-disk 16 kHz mono PCM16 file.
     * @return null on ANY failure (so load, model load, OOM, bad audio) — caller
     *   must treat null as "skip speaker labels, continue ASR".
     */
    suspend fun diarize(
        context: Context,
        pcmPath: String,
        startMs: Long = 0L,
        durationMs: Long,
        overlapMs: Int = 0,
        onProgress: ((doneMs: Long, totalMs: Long) -> Unit)? = null,
    ): SpeakerTimeline? = withContext(Dispatchers.Default) {
        try {
            runMutex.withLock {
                val pipe = pipeline(context)
                // P1.4: 长片走流式分块，避免整片 PCM 375MB FloatArray 导致 OOM。
                val result = pipe.runFromFile(File(pcmPath), startMs, durationMs, overlapMs, onProgress)
                return@withContext SpeakerTimeline(
                    turns = result.timeline,
                    speakerCount = result.speakerCount,
                    frameCount = result.frameCount,
                    activeFrameRatio = result.activeFrameRatio,
                    elapsedMs = result.timings.segmentationMs +
                        result.timings.embeddingMs +
                        result.timings.clusteringMs +
                        result.timings.stitchingMs,
                    stats = result.stats,
                    switchCount = result.switchCount,
                    unitCount = result.unitCount,
                )
            }
        } catch (t: Throwable) {
            Log.w(TAG, "diarize failed, degrading to no speaker labels", t)
            null
        }
    }

    /** In-memory variant for tests / in-process callers. Same degradation contract. */
    suspend fun diarize(
        context: Context,
        pcm: FloatArray,
        overlapMs: Int = 0,
    ): SpeakerTimeline? = withContext(Dispatchers.Default) {
        try {
            runMutex.withLock {
                val pipe = pipeline(context)
                val result = pipe.run(pcm, overlapMs)
                return@withContext SpeakerTimeline(
                    turns = result.timeline,
                    speakerCount = result.speakerCount,
                    frameCount = result.frameCount,
                    activeFrameRatio = result.activeFrameRatio,
                    elapsedMs = result.timings.segmentationMs +
                        result.timings.embeddingMs +
                        result.timings.clusteringMs +
                        result.timings.stitchingMs,
                    stats = result.stats,
                    switchCount = result.switchCount,
                    unitCount = result.unitCount,
                )
            }
        } catch (t: Throwable) {
            Log.w(TAG, "diarize(pcm) failed, degrading to no speaker labels", t)
            null
        }
    }

    private fun pipeline(context: Context): DiarizationPipeline {
        pipeline?.let { return it }
        return synchronized(lock) {
            pipeline?.let { return@synchronized it }
            // Any Throwable here (UnsatisfiedLinkError, model IO, OOM) propagates
            // to the caller's catch and becomes a silent null.
            val models = DiarizationModels.get(context)
            DiarizationPipeline(
                segmentation = SegmentationEngine(models.segmentation),
                embedding = EmbeddingEngine(models.embedding),
                clusterer = SpeakerClusterer(),
            ).also { pipeline = it }
        }
    }
}
