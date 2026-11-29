package com.vidlingo.feature.player

import androidx.media3.common.Player

/** 播完态/拖动 seek 的纯决策逻辑，便于 JVM 单测。 */
object PlaybackControlPolicy {
    /** 播放结束后再点播放，必须先 seek 到 0，否则 ExoPlayer 停在末尾无反应。 */
    fun shouldRestart(
        playbackState: Int,
        currentPositionMs: Long,
        durationMs: Long,
    ): Boolean = playbackState == Player.STATE_ENDED ||
        (durationMs > 0 && currentPositionMs >= durationMs - END_TOLERANCE_MS)

    /** 进度条任意 x 位置 → 合法 seek 位置；无时长时返回 0。 */
    fun seekPosition(x: Float, width: Float, durationMs: Long): Long {
        if (width <= 0f || durationMs <= 0L) return 0L
        val fraction = (x / width).coerceIn(0f, 1f)
        return (fraction * durationMs).toLong().coerceIn(0L, durationMs)
    }

    private const val END_TOLERANCE_MS = 250L
}
