package com.vidlingo.feature.player

/** A-B 循环区间（毫秒）。 */
data class LoopRange(val startMs: Long, val endMs: Long)

object LoopUtils {
    /** 超过 B 点回到 A 点；Choreographer 每帧调用，误差 ~16ms。 */
    fun nextPosition(currentMs: Long, loop: LoopRange?): Long? =
        loop?.takeIf { currentMs >= it.endMs && it.endMs > it.startMs }?.startMs

    /** 单句循环：在句尾前 30ms 回到句首，避免跨句。 */
    fun cueLoopPosition(currentMs: Long, cueStartMs: Long, cueEndMs: Long, enabled: Boolean): Long? =
        takeIf { enabled && currentMs >= cueEndMs - 30 && cueEndMs > cueStartMs }?.let { cueStartMs }

    /** 键盘 1-5 对应 0.5x/0.75x/1x/1.25x/1.5x。 */
    fun speedForKey(keyCode: Int): Float? = when (keyCode) {
        android.view.KeyEvent.KEYCODE_1 -> 0.5f
        android.view.KeyEvent.KEYCODE_2 -> 0.75f
        android.view.KeyEvent.KEYCODE_3 -> 1f
        android.view.KeyEvent.KEYCODE_4 -> 1.25f
        android.view.KeyEvent.KEYCODE_5 -> 1.5f
        else -> null
    }
}
