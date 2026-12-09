package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AsrBoundarySnapperTest {
    private val config = AsrBoundarySnapper.Config()

    @Test
    fun `boundaries snap outward to nearest pause`() {
        val segments = listOf(AsrSegment(2_250L, 4_100L, "hello"))
        val pauses = listOf(SilenceSpan(2_000L, 2_300L), SilenceSpan(4_000L, 4_400L))

        val snapped = AsrBoundarySnapper.snap(segments, pauses, config)

        assertEquals(2_300L, snapped[0].startMs)
        assertEquals(4_000L, snapped[0].endMs)
        assertEquals("hello", snapped[0].text)
    }

    @Test
    fun `pause farther than maxShift is ignored`() {
        val segments = listOf(AsrSegment(5_000L, 7_000L, "far"))
        val pauses = listOf(SilenceSpan(3_000L, 3_300L), SilenceSpan(8_000L, 8_500L))
        assertEquals(segments, AsrBoundarySnapper.snap(segments, pauses, config))
    }

    @Test
    fun `no usable silence keeps segments untouched`() {
        val segments = listOf(
            AsrSegment(1_000L, 2_000L, "a"),
            AsrSegment(2_000L, 3_000L, "b"),
        )
        assertEquals(segments, AsrBoundarySnapper.snap(segments, emptyList(), config))
        assertEquals(
            segments,
            AsrBoundarySnapper.snap(segments, listOf(SilenceSpan(500L, 600L)), config),
        )
    }

    @Test
    fun `pause inside cue far from both edges does not move boundaries`() {
        val segments = listOf(AsrSegment(1_000L, 6_000L, "long"))
        val pauses = listOf(SilenceSpan(3_000L, 3_400L))
        assertEquals(segments, AsrBoundarySnapper.snap(segments, pauses, config))
    }

    @Test
    fun `snapping never creates overlap or empty cue`() {
        val segments = listOf(
            AsrSegment(1_000L, 2_500L, "first"),
            AsrSegment(2_600L, 3_500L, "second"),
        )
        val pauses = listOf(SilenceSpan(2_600L, 3_000L), SilenceSpan(2_200L, 2_400L))

        val snapped = AsrBoundarySnapper.snap(segments, pauses, config)

        assertEquals(2_400L, snapped[0].endMs)
        assertEquals(2_400L, snapped[1].startMs)
        assertTrue(snapped[0].endMs <= snapped[1].startMs)
        assertTrue(snapped.all { it.endMs > it.startMs })
    }

    @Test
    fun `end is clamped to media duration`() {
        val segments = listOf(AsrSegment(1_000L, 5_000L, "x"))
        val pauses = listOf(SilenceSpan(5_000L, 5_300L))

        val snapped = AsrBoundarySnapper.snap(
            segments,
            pauses,
            config.copy(mediaDurationMs = 4_800L),
        )

        assertEquals(4_800L, snapped[0].endMs)
    }

    @Test
    fun `order is preserved even when input is unordered`() {
        val segments = listOf(
            AsrSegment(2_000L, 3_000L, "second"),
            AsrSegment(0L, 1_000L, "first"),
        )
        val snapped = AsrBoundarySnapper.snap(segments, emptyList(), config)
        assertEquals("first", snapped[0].text)
        assertEquals("second", snapped[1].text)
    }

    @Test
    fun `empty input stays empty`() {
        assertTrue(AsrBoundarySnapper.snap(emptyList(), listOf(SilenceSpan(0L, 500L))).isEmpty())
    }
}
