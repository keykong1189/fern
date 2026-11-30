package com.vidlingo.feature.player

import com.vidlingo.core.subtitle.Cue
import com.vidlingo.feature.subtitle.MaskMode
import org.junit.Assert.assertEquals
import org.junit.Test

class MaskCycleTest {
    @Test
    fun `bilingual cue cycles through every mode`() {
        val cue = Cue(0, 1_000, "你好", "Hello", "raw")
        assertEquals(MaskMode.HIDE_ZH, MaskCycle.next(MaskMode.NONE, cue))
        assertEquals(MaskMode.HIDE_EN, MaskCycle.next(MaskMode.HIDE_ZH, cue))
    }

    @Test
    fun `english-only hard cue skips chinese-only modes`() {
        val cue = Cue(0, 1_000, "", "Hello", "Hello")
        assertEquals(MaskMode.HIDE_EN, MaskCycle.next(MaskMode.NONE, cue))
        assertEquals(MaskMode.BLUR_EN, MaskCycle.next(MaskMode.HIDE_EN, cue))
        assertEquals(MaskMode.CLOZE, MaskCycle.next(MaskMode.BLUR_EN, cue))
        assertEquals(MaskMode.NONE, MaskCycle.next(MaskMode.CLOZE, cue))
    }
}
