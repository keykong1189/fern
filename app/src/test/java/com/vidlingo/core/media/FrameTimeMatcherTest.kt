package com.vidlingo.core.media

import org.junit.Assert.assertEquals
import org.junit.Test

class FrameTimeMatcherTest {
    @Test
    fun `monotonic frames map to sorted targets`() {
        val matcher = FrameTimeMatcher(listOf(1_000L, 2_000L, 3_000L))
        // 30fps-ish PTS around each target.
        val frames = listOf(0L, 500L, 980L, 1_010L, 1_500L, 1_990L, 2_020L, 2_990L, 3_010L, 4_000L)
            .map { it * 1_000L }
        val matched = frames.mapNotNull(matcher::offer)
        assertEquals(listOf(1_000L, 2_000L, 3_000L), matched)
        assertEquals(emptyList<Long>(), matcher.unmatched())
    }

    @Test
    fun `frame after target is preferred and early frames beyond quarter tolerance are skipped`() {
        val matcher = FrameTimeMatcher(listOf(1_000L), toleranceMs = 40L)
        // -30ms 超出 1/4 容差（10ms），直接略过；-10ms 命中。
        assertEquals(null, matcher.offer(970_000L))
        assertEquals(1_000L, matcher.offer(990_000L))
        assertEquals(null, matcher.offer(1_010_000L))
    }

    @Test
    fun `frames outside tolerance skip the target`() {
        val matcher = FrameTimeMatcher(listOf(1_000L, 2_000L), toleranceMs = 40L)
        assertEquals(null, matcher.offer(900_000L))
        assertEquals(null, matcher.offer(1_100_000L)) // 越过 1000ms 目标，跳过
        assertEquals(2_000L, matcher.offer(2_000_000L))
        assertEquals(emptyList<Long>(), matcher.unmatched())
    }

    @Test
    fun `duplicate and unsorted targets are normalized`() {
        val matcher = FrameTimeMatcher(listOf(2_000L, 1_000L, 1_000L))
        assertEquals(1_000L, matcher.offer(1_000_000L))
        assertEquals(2_000L, matcher.offer(2_000_000L))
        assertEquals(null, matcher.offer(3_000_000L))
    }

    @Test
    fun `empty targets never match`() {
        val matcher = FrameTimeMatcher(emptyList())
        assertEquals(null, matcher.offer(1_000_000L))
        assertEquals(emptyList<Long>(), matcher.unmatched())
    }

    @Test
    fun `zero time target matches zero PTS`() {
        val matcher = FrameTimeMatcher(listOf(0L))
        assertEquals(0L, matcher.offer(0L))
    }
}
