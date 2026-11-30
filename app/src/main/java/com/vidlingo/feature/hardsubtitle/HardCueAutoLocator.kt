package com.vidlingo.feature.hardsubtitle

import android.graphics.Bitmap
import android.util.Log
import com.vidlingo.core.dispatchers.DispatcherProvider
import com.vidlingo.core.media.FrameExtractor
import com.vidlingo.core.model.NormalizedBox
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** 抽多帧全画面 OCR，自动推断覆盖整段字幕的框；仅 debug 入口/UI 主动触发，不后台偷偷跑。 */
@Singleton
class HardCueAutoLocator @Inject constructor(
    private val frameExtractor: FrameExtractor,
    private val ocrEngine: OcrEngine,
    private val dispatchers: DispatcherProvider,
) {
    suspend fun detect(videoUri: String, durationMs: Long): NormalizedBox? = withContext(dispatchers.io) {
        if (durationMs <= 0) return@withContext null
        val ratios = listOf(0.15f, 0.5f, 0.85f)
        val boxes = ratios.mapNotNull { ratio ->
            val frame = frameExtractor.extractFrame(videoUri, (durationMs * ratio).toLong()) ?: return@mapNotNull null
            // 全尺寸帧跑两套 ML Kit 识别太慢；自动定位只需要版面位置，720px 足够。
            val scaled = downscale(frame)
            val result = runCatching { ocrEngine.recognize(scaled) }.getOrNull()
            if (scaled !== frame) scaled.recycle()
            frame.recycle()
            result?.let(AutoBboxPolicy::fromLines)
        }
        val fallback = NormalizedBox(0.02f, 0.45f, 0.96f, 0.45f)
        Log.d(TAG, "auto bbox samples=${boxes.size} -> ${if (boxes.isEmpty()) fallback else AutoBboxPolicy.combine(boxes, fallback)}")
        if (boxes.isEmpty()) fallback else AutoBboxPolicy.combine(boxes, fallback)
    }

    private fun downscale(bitmap: Bitmap): Bitmap {
        val scale = minOf(1f, MAX_OCR_EDGE / maxOf(bitmap.width, bitmap.height).toFloat())
        if (scale >= 1f) return bitmap
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1),
            true,
        )
    }

    private companion object {
        const val TAG = "HardCueAutoLocator"
        const val MAX_OCR_EDGE = 720f
    }
}
