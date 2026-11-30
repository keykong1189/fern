package com.vidlingo.feature.hardsubtitle

import android.content.Context
import android.graphics.Bitmap
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.vidlingo.core.database.HardCueDao
import com.vidlingo.core.dispatchers.DispatcherProvider
import com.vidlingo.core.media.FrameExtractor
import com.vidlingo.core.model.NormalizedBox
import com.vidlingo.core.storage.MediaRepository
import com.vidlingo.core.storage.SettingsRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** 2fps 抽帧 OCR：每 5 分钟一块，避免单个 Worker 超过 10 分钟限制。 */
class HardSubtitleWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface HardSubtitleEntryPoint {
        fun frameExtractor(): FrameExtractor
        fun ocrEngine(): OcrEngine
        fun hardCueDao(): HardCueDao
        fun mediaRepository(): MediaRepository
        fun settingsRepository(): SettingsRepository
        fun dispatchers(): DispatcherProvider
    }

    override suspend fun doWork(): Result {
        val mediaId = inputData.getString(KEY_MEDIA_ID) ?: return Result.failure()
        val chunkIndex = inputData.getInt(KEY_CHUNK_INDEX, 0)
        val ep = EntryPointAccessors.fromApplication(
            applicationContext,
            HardSubtitleEntryPoint::class.java,
        )

        return withContext(ep.dispatchers().io) {
            val bbox = ep.settingsRepository().hardSubtitleBbox(mediaId).first() ?: return@withContext Result.failure()
            val media = ep.mediaRepository().getById(mediaId) ?: return@withContext Result.failure()
            val durationMs = media.durationMs.takeIf { it > 0 } ?: DEFAULT_DURATION_MS
            val frameStepMs = HardSubtitleSamplingPolicy.frameStepMs(durationMs)
            val totalFrames = HardSubtitleSamplingPolicy.frameCount(durationMs, MAX_FRAMES)
            val chunks = (totalFrames + FRAMES_PER_CHUNK - 1) / FRAMES_PER_CHUNK
            if (chunkIndex >= chunks) return@withContext Result.success()

            val startFrame = chunkIndex * FRAMES_PER_CHUNK
            val endFrame = minOf(startFrame + FRAMES_PER_CHUNK, totalFrames)
            val samples = mutableListOf<OcrSample>()
            var done = 0

            for (frameIndex in startFrame until endFrame) {
                if (isStopped) return@withContext Result.success()
                val timeMs = frameIndex * frameStepMs
                val frame = ep.frameExtractor().extractFrame(media.uri, timeMs)
                if (frame != null) {
                    collectSample(frame, timeMs, bbox, ep.ocrEngine())?.let { samples += it }
                    frame.recycle()
                }
                done++
                setProgress(
                    Data.Builder()
                        .putInt(PROGRESS, (frameIndex + 1) * 100 / totalFrames)
                        .putInt(DONE, frameIndex + 1)
                        .putInt(TOTAL, totalFrames)
                        .putInt(CHUNK, chunkIndex + 1)
                        .putInt(CHUNKS, chunks)
                        .build(),
                )
            }

            val cues = HardCueMerger.merge(
                samples,
                maxGapMs = maxOf(HardCueMerger.MAX_GAP_MS, frameStepMs + 300L),
                frameDurationMs = frameStepMs,
            ).map { it.toEntity(mediaId) }
            if (chunkIndex == 0) ep.hardCueDao().deleteForMedia(mediaId)
            if (cues.isNotEmpty()) ep.hardCueDao().insertAll(cues)

            if (chunkIndex + 1 < chunks) {
                val next = OneTimeWorkRequestBuilder<HardSubtitleWorker>()
                    .setInputData(
                        Data.Builder()
                            .putString(KEY_MEDIA_ID, mediaId)
                            .putInt(KEY_CHUNK_INDEX, chunkIndex + 1)
                            .build(),
                    )
                    .addTag(tagFor(mediaId))
                    .build()
                WorkManager.getInstance(applicationContext).enqueueUniqueWork(
                    "${WORK_NAME_PREFIX}${mediaId}_${chunkIndex + 1}",
                    ExistingWorkPolicy.KEEP,
                    next,
                )
            }
            Result.success()
        }
    }

    private suspend fun collectSample(
        frame: Bitmap,
        timeMs: Long,
        region: NormalizedBox,
        ocr: OcrEngine,
    ): OcrSample? {
        // 用户框可能只圈到第一行；取样外扩，OCR 后只保留实际识别到的文字区域。
        val sampleRegion = OcrCropPolicy.expand(region)
        val cropX = (sampleRegion.x * frame.width).toInt().coerceIn(0, frame.width - 1)
        val cropY = (sampleRegion.y * frame.height).toInt().coerceIn(0, frame.height - 1)
        val cropW = (sampleRegion.w * frame.width).toInt().coerceAtLeast(1)
            .coerceAtMost(frame.width - cropX)
        val cropH = (sampleRegion.h * frame.height).toInt().coerceAtLeast(1)
            .coerceAtMost(frame.height - cropY)
        val crop = Bitmap.createBitmap(frame, cropX, cropY, cropW, cropH)
        val lines = ocr.recognize(crop)
        crop.recycle()
        if (lines.isEmpty()) return null

        val text = lines.joinToString(" ") { it.text }
        val left = lines.minOf { it.left }
        val top = lines.minOf { it.top }
        val right = lines.maxOf { it.right }
        val bottom = lines.maxOf { it.bottom }
        val fullBox = NormalizedBox(
            x = sampleRegion.x + left * sampleRegion.w,
            y = sampleRegion.y + top * sampleRegion.h,
            w = (right - left) * sampleRegion.w,
            h = (bottom - top) * sampleRegion.h,
        )
        return OcrSample(timeMs, text, fullBox)
    }

    companion object {
        const val KEY_MEDIA_ID = "media_id"
        const val KEY_CHUNK_INDEX = "chunk_index"
        const val PROGRESS = "ocr_progress"
        const val DONE = "ocr_done"
        const val TOTAL = "ocr_total"
        const val CHUNK = "ocr_chunk"
        const val CHUNKS = "ocr_chunks"
        const val FRAME_STEP_MS = 500L
        const val FRAMES_PER_CHUNK = 600
        const val MAX_FRAMES = 3_600
        const val DEFAULT_DURATION_MS = 120_000L
        const val WORK_NAME_PREFIX = "hard_ocr_"
        fun tagFor(mediaId: String): String = "$WORK_NAME_PREFIX$mediaId"
    }
}
