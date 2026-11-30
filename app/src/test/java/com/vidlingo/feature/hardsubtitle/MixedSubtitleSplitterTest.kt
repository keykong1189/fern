package com.vidlingo.feature.hardsubtitle

import org.junit.Assert.assertEquals
import org.junit.Test

class MixedSubtitleSplitterTest {
    @Test
    fun `english first mixed line is split into two fields`() {
        val split = MixedSubtitleSplitter.split(
            "to the cutest prettiest girl in the whole world 世界上最可爱最漂亮的女孩",
        )
        assertEquals("to the cutest prettiest girl in the whole world", split.en)
        assertEquals("世界上最可爱最漂亮的女孩", split.zh)
    }

    @Test
    fun `chinese first mixed line is split into two fields`() {
        val split = MixedSubtitleSplitter.split("你好 world")
        assertEquals("world", split.en)
        assertEquals("你好", split.zh)
    }

    @Test
    fun `single language stays single field`() {
        assertEquals("hello", MixedSubtitleSplitter.split("hello").en)
        assertEquals("", MixedSubtitleSplitter.split("hello").zh)
        assertEquals("你好", MixedSubtitleSplitter.split("你好").zh)
        assertEquals("", MixedSubtitleSplitter.split("你好").en)
    }
}
