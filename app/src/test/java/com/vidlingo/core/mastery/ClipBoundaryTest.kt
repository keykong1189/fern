package com.vidlingo.core.mastery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipBoundaryTest {
    @Test
    fun `short word is expanded to 600ms and clamped`() {
        val result = ClipBoundary.forWord(1000, 1100, "a", 0, 1)
        assertEquals(1000L, result.startMs)
        assertEquals(1100L, result.endMs) // cue 本身不足 600ms，只能 clamp
    }

    @Test
    fun `normal word keeps 200ms margins`() {
        val result = ClipBoundary.forWord(0, 10_000, "I love this flower", 2, 6)
        assertTrue(result.startMs in 900L..920L)
        assertTrue(result.endMs in 3_500L..3_550L)
    }

    @Test
    fun `first word is clamped to cue start`() {
        val result = ClipBoundary.forWord(5_000, 9_000, "Hello world", 0, 5)
        assertEquals(5_000L, result.startMs)
        assertTrue(result.endMs > 5_000L)
    }

    @Test
    fun `last word is clamped to cue end`() {
        val result = ClipBoundary.forWord(5_000, 9_000, "Hello world", 6, 11)
        assertEquals(9_000L, result.endMs)
        assertTrue(result.startMs < 9_000L)
    }
}
