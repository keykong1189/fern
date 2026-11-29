package com.vidlingo.core.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleTextLayoutTest {
    @Test
    fun `normalize preserves digits punctuation and collapses invisible spaces`() {
        val text = "  He  neglected \t number 1.\n"
        assertEquals("He neglected number\u00A01.", SubtitleTextLayout.normalize(text))
    }

    @Test
    fun `annotate keeps original text instead of rebuilding from tokens`() {
        val input = "Costs rose 6.2%, and the number 1. is critical."
        val annotated = SubtitleTextLayout.prepare(input)
        assertEquals(SubtitleTextLayout.normalize(input), annotated.text)
        assertTrue(annotated.text.contains("6.2%"))
        assertTrue(annotated.text.contains("1."))
        assertFalse(annotated.text.endsWith(" "))
    }

    @Test
    fun `word annotations are lowercase and never contain trailing spaces`() {
        val annotated = SubtitleTextLayout.prepare("Neglected NUMBER one.")
        val words = annotated.getStringAnnotations(SubtitleTextLayout.WORD_ANNOTATION, 0, annotated.length)
        assertEquals(listOf("neglected", "number", "one"), words.map { it.item })
        assertTrue(words.all { !it.item.contains(' ') })
    }

    @Test
    fun `trailing number is bound to previous word with non breaking space`() {
        val annotated = SubtitleTextLayout.prepare("... neglected number 1.")
        val index = annotated.text.indexOf("number")
        assertTrue(index >= 0)
        assertTrue(annotated.text[index + 6] == '\u00A0')
    }
}
