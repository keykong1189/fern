package com.vidlingo.core.ui

/**
 * 长视频布局（布局 A）视频舞台高度策略。
 * v3.1 P0：视频物理高度只由「容器尺寸 + 视频比例」决定，与下方字幕列表长度完全无关，
 * 从根上杜绝列表撑高导致画面被挤压变形。
 */
object VideoStagePolicy {
    /** 视频舞台最多占可用高度的 40%，其余留给字幕列表与控制区。 */
    const val MAX_HEIGHT_FRACTION = 0.40f

    /**
     * @param containerWidth 可用宽度（px 或 dp 均可，单位一致即可）
     * @param containerHeight 可用高度
     * @param videoRatio 视频宽/高；<=0 时按 16:9 兜底
     * @return 锁定后的视频舞台高度；注意函数不接收任何列表相关参数，
     *         因此字幕列表再长也不会改变视频高度。
     */
    fun lockedStageHeight(containerWidth: Float, containerHeight: Float, videoRatio: Float): Float {
        val ratio = if (videoRatio > 0f) videoRatio else 16f / 9f
        val heightByWidth = containerWidth / ratio
        val cap = containerHeight * MAX_HEIGHT_FRACTION
        return minOf(heightByWidth, cap).coerceAtLeast(1f)
    }
}
