package com.vidlingo.feature.vocabulary

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class VocabularyFormatTest {
    @Test
    fun `short due date has no time or separators that cause wrapping`() {
        val text = formatDueShort(1_763_000_000_000L)
        assertEquals(5, text.length)
        assertFalse(text.contains(":"))
        assertFalse(text.contains(" "))
    }
}
