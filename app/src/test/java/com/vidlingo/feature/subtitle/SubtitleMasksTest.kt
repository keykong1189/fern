package com.vidlingo.feature.subtitle

import com.vidlingo.core.subtitle.Cue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleMasksTest {
    private val cue = Cue(1_000, 3_000, "你好", "Hello world again", "raw")

    @Test
    fun `six mask modes are declared`() {
        assertEquals(6, MaskMode.entries.size)
    }

    @Test
    fun `hide modes drop exactly one language`() {
        assertNull(SubtitleMasks.apply(MaskMode.HIDE_ZH, cue).zh)
        assertEquals("Hello world again", SubtitleMasks.apply(MaskMode.HIDE_ZH, cue).en)
        assertEquals("你好", SubtitleMasks.apply(MaskMode.HIDE_EN, cue).zh)
        assertNull(SubtitleMasks.apply(MaskMode.HIDE_EN, cue).en)
    }

    @Test
    fun `cloze keeps word lengths and every third word blanked`() {
        assertEquals("Hello world _____", SubtitleMasks.cloze("Hello world again"))
        assertEquals("你好", SubtitleMasks.apply(MaskMode.CLOZE, cue).zh)
    }

    @Test
    fun `blur hides text until reveal expires after 3 seconds`() {
        assertTrue(SubtitleMasks.blurred(MaskMode.BLUR_EN, false))
        assertFalse(SubtitleMasks.blurred(MaskMode.BLUR_EN, true))
        assertFalse(SubtitleMasks.blurred(MaskMode.NONE, false))
        assertTrue(SubtitleMasks.revealActive(10_000, 8_000))
        assertFalse(SubtitleMasks.revealActive(11_001, 8_000))
        assertFalse(SubtitleMasks.revealActive(8_000, 0))
    }

    @Test
    fun `blur modes affect only their own language and cloze is not blurred`() {
        assertTrue(SubtitleMasks.blurredZh(MaskMode.BLUR_ZH, false))
        assertFalse(SubtitleMasks.blurredEn(MaskMode.BLUR_ZH, false))
        assertTrue(SubtitleMasks.blurredEn(MaskMode.BLUR_EN, false))
        assertFalse(SubtitleMasks.blurredZh(MaskMode.BLUR_EN, false))
        assertFalse(SubtitleMasks.blurred(MaskMode.CLOZE, false))
    }
}
