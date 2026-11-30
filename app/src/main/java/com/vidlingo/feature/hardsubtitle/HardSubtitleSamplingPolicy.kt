package com.vidlingo.feature.hardsubtitle

/**
 * 硬字幕 OCR 抽帧策略：短视频保持 2fps，长视频降频覆盖全片。
 * 旧实现固定 500ms 且总帧数封顶 3600，1 小时视频实际只识别前 30 分钟，还会跑很久。
 */
object HardSubtitleSamplingPolicy {
    private const val MINUTE_MS = 60_000L
    const val FINE_STEP_MS = 500L
    const val MEDIUM_STEP_MS = 1_000L
    const val COARSE_STEP_MS = 2_000L
    const val VERY_LONG_STEP_MS = 4_000L

    fun frameStepMs(durationMs: Long): Long = when {
        durationMs <= 10 * MINUTE_MS -> FINE_STEP_MS
        durationMs <= 30 * MINUTE_MS -> MEDIUM_STEP_MS
        durationMs <= 120 * MINUTE_MS -> COARSE_STEP_MS
        else -> VERY_LONG_STEP_MS
    }

    fun frameCount(durationMs: Long, maxFrames: Int): Int {
        if (durationMs <= 0 || maxFrames <= 0) return 0
        val step = frameStepMs(durationMs)
        return ((durationMs + step - 1) / step).toInt().coerceAtMost(maxFrames)
    }
}
