package com.vidlingo.feature.player

import com.vidlingo.core.subtitle.Cue
import com.vidlingo.feature.subtitle.MaskMode

/** 遮挡模式轮转：跳过对当前字幕无效果的模式，避免点了像没反应。 */
object MaskCycle {
    fun next(current: MaskMode, cue: Cue?): MaskMode {
        val modes = MaskMode.entries
        for (step in 1..modes.size) {
            val candidate = modes[(current.ordinal + step) % modes.size]
            if (applies(candidate, cue)) return candidate
        }
        return current
    }

    private fun applies(mode: MaskMode, cue: Cue?): Boolean = when (mode) {
        MaskMode.NONE -> true
        MaskMode.HIDE_ZH, MaskMode.BLUR_ZH -> !cue?.zh.isNullOrBlank()
        MaskMode.HIDE_EN, MaskMode.BLUR_EN, MaskMode.CLOZE -> !cue?.en.isNullOrBlank()
    }
}
