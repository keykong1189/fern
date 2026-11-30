package com.vidlingo.feature.player

/**
 * 播放器竖向手势方向策略。
 *
 * Compose 的 verticalDragAmount 向下为正；用户直觉是「上滑增大、下滑减小」，
 * 所以送给音量/亮度的增量必须取反。
 */
object PlayerGesturePolicy {
    fun upwardDelta(verticalDragAmount: Float): Float = -verticalDragAmount

    fun isRaise(verticalDragAmount: Float): Boolean = verticalDragAmount < 0f
}
