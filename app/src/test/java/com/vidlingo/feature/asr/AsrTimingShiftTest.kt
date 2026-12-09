package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Test

class AsrTimingShiftTest {
    @Test
    fun shiftsStartAndEndBySameAmount() {
        val segs = listOf(AsrSegment(1_000L, 2_000L, "hello"))
        val out = AsrTimingShift.apply(segs, AsrTimingShift.Config(shiftMs = 200L))
        assertEquals(1_200L, out[0].startMs)
        assertEquals(2_200L, out[0].endMs)
        assertEquals(1_000L, out[0].endMs - out[0].startMs)
    }

    @Test
    fun doesNotExceedMediaDuration() {
        val segs = listOf(AsrSegment(9_000L, 9_500L, "end"))
        val out = AsrTimingShift.apply(
            segs,
            AsrTimingShift.Config(shiftMs = 200L, mediaDurationMs = 9_600L),
        )
        assertEquals(9_200L, out[0].startMs)
        assertEquals(9_600L, out[0].endMs)
    }

    @Test
    fun neverStartsBeforeZero() {
        val segs = listOf(AsrSegment(0L, 800L, "start"))
        val out = AsrTimingShift.apply(segs, AsrTimingShift.Config(shiftMs = -500L))
        assertEquals(0L, out[0].startMs)
    }

    @Test
    fun preservesOrderAndNoOverlap() {
        // 后句起点早于前句终点+shift 时，钳制到前句终点，不制造重叠。
        val segs = listOf(
            AsrSegment(1_000L, 2_000L, "a"),
            AsrSegment(1_900L, 2_500L, "b"),
        )
        val out = AsrTimingShift.apply(segs, AsrTimingShift.Config(shiftMs = 200L))
        assertEquals(2, out.size)
        assertEquals(1_200L, out[0].startMs)
        assertEquals(2_200L, out[0].endMs)
        assertEquals(2_200L, out[1].startMs) // 钳到前句终点
        assertEquals(2_700L, out[1].endMs)
    }

    @Test
    fun zeroShiftIsNoop() {
        val segs = listOf(AsrSegment(1_000L, 2_000L, "a"))
        val out = AsrTimingShift.apply(segs, AsrTimingShift.Config(shiftMs = 0L))
        assertEquals(segs, out)
    }

    @Test
    fun emptyInputReturnsEmpty() {
        assertEquals(emptyList<AsrSegment>(), AsrTimingShift.apply(emptyList()))
    }
}
