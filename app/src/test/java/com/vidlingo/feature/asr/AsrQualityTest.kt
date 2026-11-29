package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AsrQualityTest {
    @Test
    fun `ambient captions are detected`() {
        assertTrue(AsrQuality.isAmbientCaption("[Birds]"))
        assertTrue(AsrQuality.isAmbientCaption("(crying)"))
        assertTrue(AsrQuality.isAmbientCaption("  (sad music)  "))
        assertTrue(AsrQuality.isAmbientCaption("[crickets chirping]"))
    }

    @Test
    fun `real speech is not filtered out`() {
        assertFalse(AsrQuality.isAmbientCaption("that's called art"))
        assertFalse(AsrQuality.isAmbientCaption("那叫艺术"))
        assertFalse(AsrQuality.isAmbientCaption("[laughs] loudly"))
        assertFalse(AsrQuality.isAmbientCaption("(2024) highlights"))
    }

    @Test
    fun `usable segments drop hallucinations only`() {
        val segments = listOf(
            AsrSegment(0L, 2_000L, "[Birds]"),
            AsrSegment(2_000L, 4_000L, "that's called art"),
            AsrSegment(4_000L, 6_000L, "(crickets chirping)"),
        )
        val usable = AsrQuality.usableSegments(segments)
        assertEquals(1, usable.size)
        assertEquals("that's called art", usable.first().text)
        assertTrue(AsrQuality.usableSegments(listOf(segments.first(), segments.last())).isEmpty())
    }
}
