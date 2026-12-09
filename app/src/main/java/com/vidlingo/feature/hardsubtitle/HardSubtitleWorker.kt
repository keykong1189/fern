package com.vidlingo.feature.hardsubtitle

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.Log
import androidx.core.net.toUri
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.vidlingo.core.database.CueDao
import com.vidlingo.core.database.HardCueDao
import com.vidlingo.core.dispatchers.DispatcherProvider
import com.vidlingo.core.media.BatchFrameExtractor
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

/** 短视频 2fps / 2 小时内 1fps 抽帧 OCR；每块 400 帧，避免单个 Worker 超过 10 分钟限制。 */
class HardSubtitleWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface HardSubtitleEntryPoint {
        fun frameExtractor(): FrameExtractor
        fun batchFrameExtractor(): BatchFrameExtractor
        fun ocrEngine(): OcrEngine
        fun hardCueDao(): HardCueDao
        fun cueDao(): CueDao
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
            try {
                val bbox = ep.settingsRepository().hardSubtitleBbox(mediaId).first()
                    ?: return@withContext failure("missing_bbox")
                val media = ep.mediaRepository().getById(mediaId)
                    ?: return@withContext failure("missing_media")
                // DB 里的 durationMs 可能为 0/small；直接按 120s 兜底会让 OCR 只覆盖前 2 分钟。
                val probedMs = probeDurationMs(media.uri)
                val durationMs = when {
                    media.durationMs > 0 -> media.durationMs
                    probedMs > 0 -> probedMs
                    else -> DEFAULT_DURATION_MS
                }
                val frameStepMs = HardSubtitleSamplingPolicy.frameStepMs(durationMs)
                val totalFrames = HardSubtitleSamplingPolicy.frameCount(durationMs, MAX_FRAMES)
                val chunks = (totalFrames + FRAMES_PER_CHUNK - 1) / FRAMES_PER_CHUNK
                Log.d(TAG, "start media=$mediaId chunk=$chunkIndex/${chunks - 1} duration=$durationMs step=$frameStepMs frames=$totalFrames")
                if (chunkIndex >= chunks) return@withContext Result.success()

                val startFrame = chunkIndex * FRAMES_PER_CHUNK
                val endFrame = minOf(startFrame + FRAMES_PER_CHUNK, totalFrames)
                val samples = mutableListOf<OcrSample>()
                // 相邻抽帧画面完全相同时复用上一次 OCR：静态字幕常持续数秒，
                // 每帧都跑双模型是硬字幕识别最大的无效开销。空白帧同样复用，
                // 仍保留采样点供 HardCueTiming 二分定位边界。
                var lastSignature: Long? = null
                var lastCropKey: String? = null
                var lastSample: OcrSample? = null
                var reusedFrames = 0
                // 补帧也走同一取样逻辑：空字幕帧必须保留，才能二分定位「字幕出现/消失」的边界。
                // 帧由调用方提供（顺序解码批量交付或 MMR 单帧兜底），签名复用状态跨两批共享。
                suspend fun consumeFrame(frame: Bitmap, timeMs: Long): OcrSample {
                    return try {
                        val sampleRegion = OcrCropPolicy.expand(bbox)
                        val cropX = (sampleRegion.x * frame.width).toInt().coerceIn(0, frame.width - 1)
                        val cropY = (sampleRegion.y * frame.height).toInt().coerceIn(0, frame.height - 1)
                        val cropW = (sampleRegion.w * frame.width).toInt().coerceAtLeast(1)
                            .coerceAtMost(frame.width - cropX)
                        val cropH = (sampleRegion.h * frame.height).toInt().coerceAtLeast(1)
                            .coerceAtMost(frame.height - cropY)
                        val cropKey = "$cropX,$cropY,$cropW,$cropH"
                        val signature = FrameSignaturePolicy.signature(cropW, cropH) { x, y ->
                            frame.getPixel(cropX + x, cropY + y)
                        }
                        val cached = lastSample
                        if (cached != null && cropKey == lastCropKey && signature == lastSignature) {
                            reusedFrames++
                            return cached.copy(timeMs = timeMs)
                        }
                        val sample = collectSample(frame, timeMs, bbox, ep.ocrEngine())
                            ?: OcrSample(timeMs, "", NormalizedBox(0f, 0f, 0f, 0f))
                        lastSignature = signature
                        lastCropKey = cropKey
                        lastSample = sample
                        sample
                    } catch (t: Throwable) {
                        // 单帧 OCR 失败不能杀掉整批字幕；保留空采样供边界二分。
                        Log.w(TAG, "sampleAt($timeMs) failed: ${t.javaClass.simpleName}: ${t.message}")
                        OcrSample(timeMs, "", NormalizedBox(0f, 0f, 0f, 0f))
                    }
                }

                suspend fun sampleAt(timeMs: Long): OcrSample? {
                    val frame = ep.frameExtractor().extractFrame(media.uri, timeMs) ?: return null
                    return try {
                        consumeFrame(frame, timeMs)
                    } finally {
                        frame.recycle()
                    }
                }

                // 粗采样优先走顺序解码：一次 seek + 一次解码覆盖整块。
                // 任一目标缺帧/解码异常时整批回退 MMR OPTION_CLOSEST，不改变采样口径。
                // force_mmr 仅供 debug 同包 A/B 对照，正式路径不传入。
                // 顺序解码经 MuMu 同包对照未达标（文本回退 + 无净提速），默认关闭；
                // 仅 debug 广播显式 force_mmr=false 时启用，正式路径保持 MMR。
                val forceMmr = inputData.getBoolean(KEY_FORCE_MMR, true)
                val coarseTimes = (startFrame until endFrame).map { it * frameStepMs }
                val coarseMap = mutableMapOf<Long, OcrSample>()
                val batchCount = if (forceMmr) -1 else {
                    ep.batchFrameExtractor().extractFrames(media.uri, coarseTimes) { time, bitmap ->
                        coarseMap[time] = consumeFrame(bitmap, time)
                    }
                }
                if (batchCount < 0) {
                    Log.w(TAG, "sequential decode unavailable; fallback to MMR")
                    coarseMap.clear()
                    lastSignature = null
                    lastCropKey = null
                    lastSample = null
                    reusedFrames = 0
                }
                // 按时间顺序重建采样；顺序解码漏掉的个别时刻用 MMR 单帧补齐。
                for (time in coarseTimes) {
                    if (isStopped) return@withContext Result.success()
                    val sample = coarseMap[time] ?: sampleAt(time)
                    if (sample != null) samples += sample
                }
                for (frameIndex in startFrame until endFrame) {
                    if (isStopped) return@withContext Result.success()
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
                Log.d(TAG, "sampled=${samples.size} nonBlank=${samples.count { it.text.isNotBlank() }} ocrReused=$reusedFrames")

                // 二分补帧的候选时刻是可预知的超集：先顺序解码一次取出，
                // refine 按实际分支查表；表外或批量失败才回退 MMR 单帧。
                val probeTimes = HardCueTiming.candidateProbeTimes(samples, frameStepMs)
                val probeCache = mutableMapOf<Long, OcrSample>()
                if (probeTimes.isNotEmpty() && !forceMmr) {
                    val count = ep.batchFrameExtractor().extractFrames(media.uri, probeTimes) { time, bitmap ->
                        probeCache[time] = consumeFrame(bitmap, time)
                    }
                    Log.d(TAG, "probe batch count=$count/${probeTimes.size}")
                }

                // 精修是「锦上添花」：失败时退回粗采样，绝不把整批字幕清零。
                val refined = try {
                    HardCueTiming.refine(samples, frameStepMs, { time ->
                        probeCache[time] ?: sampleAt(time)
                    })
                } catch (t: Throwable) {
                    Log.w(TAG, "refine failed: ${t.javaClass.simpleName}: ${t.message}", t)
                    samples
                }
                val drafts = try {
                    HardCueMerger.merge(
                        refined,
                        maxGapMs = maxOf(HardCueMerger.MAX_GAP_MS, frameStepMs + 300L),
                        frameDurationMs = frameStepMs,
                    )
                } catch (t: Throwable) {
                    Log.w(TAG, "merge failed: ${t.javaClass.simpleName}: ${t.message}", t)
                    emptyList()
                }
                val cues = drafts.map { it.toEntity(mediaId) }
                Log.d(TAG, "refined=${refined.size} drafts=${drafts.size} cues=${cues.size}")

                if (chunkIndex == 0) {
                    ep.hardCueDao().deleteForMedia(mediaId)
                    // 硬字幕 OCR 取代该视频的语音识别字幕：残留 ASR cue 会让播放器
                    // autoHard 判断（cues.isEmpty()）失效，气泡继续显示旧 ASR 句，
                    // 与画面/硬字幕列表错位。只在首块成功写库时清一次。
                    ep.cueDao().deleteForMediaAndSource(mediaId, "ASR")
                }
                if (cues.isNotEmpty()) ep.hardCueDao().insertAll(cues)
                Log.d(TAG, "persisted chunk=$chunkIndex cues=${cues.size}")

                if (chunkIndex + 1 < chunks) {
                    val next = OneTimeWorkRequestBuilder<HardSubtitleWorker>()
                        .setInputData(
                            Data.Builder()
                        .putString(KEY_MEDIA_ID, mediaId)
                        .putInt(KEY_CHUNK_INDEX, chunkIndex + 1)
                        .putBoolean(KEY_FORCE_MMR, forceMmr)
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
            } catch (t: Throwable) {
                Log.e(TAG, "worker failed: ${t.javaClass.simpleName}: ${t.message}", t)
                failure(t.stackTraceToString().take(2000))
            }
        }
    }

    private fun probeDurationMs(uri: String): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(applicationContext, uri.toUri())
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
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
        // 扩展取样保证不裁字；这里再按原框做纵向约束，剔除相邻行/无关文字。
        // 信任带内无行时不过滤，空采样仍由 HardCueTiming 用于定位边界。
        val lines = OcrRegionPolicy.filter(ocr.recognize(crop), region, sampleRegion)
        crop.recycle()
        if (lines.isEmpty()) {
            // 保留空采样点：HardCueTiming 需要它来定位字幕出现/消失的边界。
            return OcrSample(timeMs, "", NormalizedBox(0f, 0f, 0f, 0f))
        }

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

    private fun failure(reason: String): Result = Result.failure(
        Data.Builder().putString(FAILURE_REASON, reason).build(),
    )

    companion object {
        private const val TAG = "VidLingoHardOcr"
        const val KEY_MEDIA_ID = "media_id"
        const val KEY_CHUNK_INDEX = "chunk_index"
        const val KEY_FORCE_MMR = "force_mmr"
        const val PROGRESS = "ocr_progress"
        const val DONE = "ocr_done"
        const val TOTAL = "ocr_total"
        const val CHUNK = "ocr_chunk"
        const val CHUNKS = "ocr_chunks"
        const val FAILURE_REASON = "hard_ocr_failure_reason"
        const val FRAME_STEP_MS = 500L
        const val FRAMES_PER_CHUNK = 400
        const val MAX_FRAMES = 7_200
        const val DEFAULT_DURATION_MS = 120_000L
        const val WORK_NAME_PREFIX = "hard_ocr_"
        fun tagFor(mediaId: String): String = "$WORK_NAME_PREFIX$mediaId"
    }
}
