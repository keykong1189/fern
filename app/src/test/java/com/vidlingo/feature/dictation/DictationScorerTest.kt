package com.vidlingo.feature.dictation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DictationScorerTest {
    private fun statusOf(expected: String, actual: String, word: String): TokenStatus =
        DictationScorer.score(expected, actual).first { it.expected.equals(word, true) }.status

    @Test
    fun `sink against think is phonetic not wrong`() {
        val result = DictationScorer.score("I think so", "I sink so")
        assertEquals(TokenStatus.PHONETIC, statusOf("I think so", "I sink so", "think"))
        assertEquals("th 咬舌，不是 s", result.first { it.expected == "think" }.note)
        assertEquals("θ", result.first { it.expected == "think" }.ipa)
    }

    @Test
    fun `all six confusion families are recognized`() {
        assertEquals(TokenStatus.PHONETIC, statusOf("their book", "there book", "their"))
        assertEquals(TokenStatus.PHONETIC, statusOf("two cats", "too cats", "two"))
        assertEquals(TokenStatus.PHONETIC, statusOf("your book", "you're book", "your"))
        assertEquals(TokenStatus.PHONETIC, statusOf("its tail", "it's tail", "its"))
        assertEquals(TokenStatus.PHONETIC, statusOf("very good", "wery good", "very"))
        assertEquals(TokenStatus.PHONETIC, statusOf("action", "ashun", "action"))
        assertEquals(TokenStatus.PHONETIC, statusOf("decision", "dezhun", "decision"))
        assertEquals(TokenStatus.PHONETIC, statusOf("want to go", "wanna go", "want"))
    }

    @Test
    fun `missing and extra are classified by position`() {
        val missing = DictationScorer.score("I am the best", "I am best")
        assertEquals(TokenStatus.MISSING, missing.first { it.expected == "the" }.status)
        assertTrue(missing.first { it.expected == "the" }.note.contains("弱读"))

        val extra = DictationScorer.score("I think so", "I really think so")
        assertEquals(TokenStatus.EXTRA, extra.first { it.actual == "really" }.status)
    }

    @Test
    fun `spelling uses edit distance threshold`() {
        assertEquals(TokenStatus.SPELLING, statusOf("a beautiful day", "a beatiful day", "beautiful"))
        assertEquals(TokenStatus.WRONG, statusOf("I love cats", "I love dogs", "cats"))
    }

    @Test
    fun `lcs keeps matched words correct`() {
        val result = DictationScorer.score("I think so", "I sink so")
        assertEquals(TokenStatus.CORRECT, result.first { it.expected == "i" }.status)
        assertEquals(TokenStatus.CORRECT, result.first { it.expected == "so" }.status)
    }
}
