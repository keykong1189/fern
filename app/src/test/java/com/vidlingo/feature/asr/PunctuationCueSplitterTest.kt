package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PunctuationCueSplitterTest {

    @Test
    fun `aligns punctuated tokens back to words`() {
        val words = listOf(
            AlignedWord(0, 100, "i"),
            AlignedWord(100, 200, "bought"),
            AlignedWord(200, 300, "snacks"),
            AlignedWord(300, 400, "all"),
            AlignedWord(400, 500, "right"),
        )
        val result = PunctuationCueSplitter.apply(words, "I bought snacks. All right.")
        assertEquals(5, result.words.size)
        assertEquals("snacks.", result.words[2].text)
        assertEquals("right.", result.words[4].text)
        assertTrue(2 in result.breaks)
        assertTrue(4 in result.breaks)
    }
}
