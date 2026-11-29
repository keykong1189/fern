package com.vidlingo.feature.player

import com.vidlingo.core.model.ListeningMode
import com.vidlingo.feature.subtitle.MaskMode

/**
 * 面向用户的中文文案映射。v3.1 P1：彻底消除 HIDE_EN / NONE 这类内部枚举名泄漏。
 */
object PlayerLabels {
    fun mask(mode: MaskMode): String = when (mode) {
        MaskMode.NONE -> "无遮挡"
        MaskMode.HIDE_ZH -> "隐藏中文"
        MaskMode.HIDE_EN -> "隐藏英文"
        MaskMode.BLUR_ZH -> "模糊中文"
        MaskMode.BLUR_EN -> "模糊英文"
        MaskMode.CLOZE -> "挖空练习"
    }

    fun listening(mode: ListeningMode): String = when (mode) {
        ListeningMode.BLIND -> "盲听"
        ListeningMode.VERIFY -> "验证"
        ListeningMode.INTENSIVE -> "精听"
    }
}
