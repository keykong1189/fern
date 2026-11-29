package com.vidlingo.feature.player

import com.vidlingo.core.model.ListeningMode
import com.vidlingo.feature.subtitle.MaskMode

/**
 * 三档模式的纯决策逻辑（无 Android 依赖，可 JVM 单测）。
 * 界面只负责把结果应用到字幕层与播放器，不在布局层做分支。
 */
object ListeningModeController {

    // v3.0.0 bugfix：字幕模式不再改动播放倍速。倍速是独立的用户设置，
    // 切盲听只隐藏字幕/强制无遮罩，退出只恢复遮罩，避免平板上一点字幕模式倍速就跳变。

    /**
     * 硬约束：盲听时遮罩强制 NONE，避免「模糊块悬浮在空白处」。
     * 用户切出的恢复由界面保存 blindListenPrevMaskMode 完成；这里只给当前有效值。
     */
    fun effectiveMask(mode: ListeningMode, preferred: MaskMode): MaskMode =
        if (mode == ListeningMode.BLIND) MaskMode.NONE else preferred

    /**
     * 字幕显隐：盲听恒隐藏；验证由 verifyRevealed 控制（Space 切换）；精听恒显示。
     * 字幕层是视频容器内的 overlay，隐藏不参与布局，故不会引起视频区域跳动。
     */
    fun subtitleVisible(mode: ListeningMode, verifyRevealed: Boolean): Boolean =
        when (mode) {
            ListeningMode.BLIND -> false
            ListeningMode.VERIFY -> verifyRevealed
            ListeningMode.INTENSIVE -> true
        }

    /** 切档不改变倍速：任何模式都原样返回用户当前倍速。 */
    fun speedFor(mode: ListeningMode, userSpeed: Float): Float = userSpeed
}
