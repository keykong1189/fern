package com.vidlingo.feature.asr

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.vidlingo.core.database.CueDao
import com.vidlingo.core.database.CueEntity
import com.vidlingo.core.dispatchers.DispatcherProvider
import com.vidlingo.core.media.AudioExtractor
import com.vidlingo.core.storage.MediaRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.withContext

/** 无字幕视频：全片 PCM → 30s 分块 Whisper → 20 句/批翻译 → 写 source=ASR 的 Cue。 */
class AsrSubtitleWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface AsrEntryPoint {
        fun mediaRepository(): MediaRepository
        fun audioExtractor(): AudioExtractor
        fun asrEngine(): AsrEngine
        fun translationRepository(): AsrTranslationRepository
        fun cueDao(): CueDao
        fun dispatchers(): DispatcherProvider
    }

    override suspend fun doWork(): Result {
        val mediaId = inputData.getString(KEY_MEDIA_ID) ?: return Result.failure()
        val ep = EntryPointAccessors.fromApplication(applicationContext, AsrEntryPoint::class.java)

        return withContext(ep.dispatchers().io) {
            val media = ep.mediaRepository().getById(mediaId) ?: return@withContext Result.failure()
            val durationMs = media.durationMs.takeIf { it > 0 } ?: DEFAULT_DURATION_MS
            setProgress(progress(0, "解码音频"))

            val pcm = ep.audioExtractor().extractPcmWithProgress(
                media.uri,
                0L,
                durationMs,
                SAMPLE_RATE_HZ,
            ) { fraction ->
                val decodePercent = (fraction * 5).toInt().coerceIn(0, 5)
                setProgress(progress(decodePercent, "解码音频 ${(fraction * 100).toInt()}%"))
            } ?: return@withContext Result.failure()
            Log.d(TAG, "pcm bytes=${pcm.size}, durationMs=$durationMs, uri=${media.uri}")
            if (isStopped) return@withContext Result.success()

            val chunks = AsrChunker.chunk(pcm, SAMPLE_RATE_HZ, CHUNK_MS)
            Log.d(TAG, "asr chunks=${chunks.size}")
            val segments = mutableListOf<AsrSegment>()
            var failedChunks = 0
            // 关键优化：模型 context 只加载一次，所有 30s 分块复用，避免每块重复 init。
            val session = runCatching { ep.asrEngine().openSession() }
                .onFailure { Log.w(TAG, "asr session open failed, fallback to per-chunk", it) }
                .getOrNull()
            try {
                chunks.forEachIndexed { index, chunk ->
                    if (isStopped) return@withContext Result.success()
                    // 纯静音块直接跳过 Whisper：长视频里停顿/空白不必占用 CPU。
                    if (AsrAudioPolicy.shouldSkip(chunk.bytes)) {
                        Log.d(TAG, "asr chunk $index skipped silent")
                        setProgress(
                            progress(
                                5 + (index + 1) * 45 / chunks.size.coerceAtLeast(1),
                                "语音识别 ${index + 1}/${chunks.size}（静音跳过）",
                            ),
                        )
                        return@forEachIndexed
                    }
                    val local = runCatching {
                        session?.transcribe(chunk.bytes, AsrLanguagePolicy.WHISPER_LANGUAGE)
                            ?: ep.asrEngine().transcribe(chunk.bytes, AsrLanguagePolicy.WHISPER_LANGUAGE)
                    }.onFailure { Log.w(TAG, "asr chunk $index failed", it) }
                        .getOrElse {
                            failedChunks++
                            emptyList()
                        }
                    local.forEach { segment ->
                        segments += AsrSegment(
                            startMs = chunk.offsetMs + segment.startMs,
                            endMs = (chunk.offsetMs + segment.endMs).coerceAtMost(durationMs),
                            text = segment.text.trim(),
                        )
                    }
                    Log.d(TAG, "asr chunk $index localSegments=${local.size}")
                    setProgress(
                        progress(
                            5 + (index + 1) * 45 / chunks.size.coerceAtLeast(1),
                            "语音识别 ${index + 1}/${chunks.size}",
                        ),
                    )
                }
            } finally {
                session?.close()
            }
            // 全部 chunk 都抛错时按失败处理，不能伪装成「未识别到语音」误导用户。
            if (chunks.isNotEmpty() && failedChunks == chunks.size) {
                setProgress(progress(100, "语音识别失败"))
                return@withContext Result.failure()
            }
            Log.d(TAG, "asr total segments=${segments.size}")
            // 过滤 Whisper 在音乐/环境音上的幻觉字幕（[Birds] / (crying) 等），
            // 避免写进字幕列表后用户以为“识别到了但内容不对”。
            val usable = AsrQuality.usableSegments(segments)
            Log.d(TAG, "asr usable segments=${usable.size}")

            if (isStopped) return@withContext Result.success()
            setProgress(progress(50, "翻译字幕"))
            val english = usable.map { it.text }
            val chinese = if (english.isEmpty()) {
                emptyList()
            } else {
                ep.translationRepository().translate(english) { done, total ->
                    setProgress(progress(50 + done * 50 / total.coerceAtLeast(1), "翻译字幕"))
                }
            }

            if (isStopped) return@withContext Result.success()
            val cues = usable.mapIndexed { index, segment ->
                val en = segment.text
                val zh = chinese.getOrNull(index).orEmpty()
                CueEntity(
                    id = "$mediaId:asr:${segment.startMs}:$index",
                    mediaItemId = mediaId,
                    startMs = segment.startMs,
                    endMs = segment.endMs.coerceAtLeast(segment.startMs + 500L),
                    zh = zh,
                    en = en,
                    raw = listOf(en, zh).filter { it.isNotBlank() }.joinToString("\n"),
                    source = SOURCE_ASR,
                )
            }
            ep.cueDao().deleteForMediaAndSource(mediaId, SOURCE_ASR)
            if (cues.isNotEmpty()) ep.cueDao().insertAll(cues)
            Log.d(TAG, "asr cues written=${cues.size}")
            setProgress(progress(100, "完成"))
            Result.success(Data.Builder().putInt(KEY_CUE_COUNT, cues.size).build())
        }
    }

    private fun progress(percent: Int, stage: String): Data = Data.Builder()
        .putInt(PROGRESS, percent.coerceIn(0, 100))
        .putString(STAGE, stage)
        .build()

    companion object {
        private const val TAG = "AsrSubtitleWorker"
        const val KEY_MEDIA_ID = "media_id"
        const val PROGRESS = "asr_progress"
        const val STAGE = "asr_stage"
        const val SAMPLE_RATE_HZ = 16_000
        const val CHUNK_MS = 30_000L
        const val DEFAULT_DURATION_MS = 120_000L
        const val SOURCE_ASR = "ASR"
        const val KEY_CUE_COUNT = "asr_cue_count"
        const val WORK_NAME_PREFIX = "asr_"
        fun tagFor(mediaId: String): String = "$WORK_NAME_PREFIX$mediaId"
    }
}
