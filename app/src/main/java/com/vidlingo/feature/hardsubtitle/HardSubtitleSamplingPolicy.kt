package com.vidlingo.feature.hardsubtitle

/**
 * 硬字幕 OCR 抽帧策略：短视频 2fps，2 小时内 1fps，超长视频再降频。
 * 2s 步进会整句漏掉 2s 以内的短字幕，并让字幕边界最多偏移 2s；
 * 1s 步进配合 7200 帧上限可完整覆盖 1 小时视频而不显著增加单次 Worker 时长。
 */
object HardSubtitleSamplingPolicy {
    private const val MINUTE_MS = 60_000L
    const val FINE_STEP_MS = 500L
    const val MEDIUM_STEP_MS = 1_000L
    const val VERY_LONG_STEP_MS = 4_000L

    fun frameStepMs(durationMs: Long): Long = when {
        durationMs <= 10 * MINUTE_MS -> FINE_STEP_MS
        durationMs <= 120 * MINUTE_MS -> MEDIUM_STEP_MS
        else -> VERY_LONG_STEP_MS
    }

    fun frameCount(durationMs: Long, maxFrames: Int): Int {
        if (durationMs <= 0 || maxFrames <= 0) return 0
        val step = frameStepMs(durationMs)
        return ((durationMs + step - 1) / step).toInt().coerceAtMost(maxFrames)
    }
}
