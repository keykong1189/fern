package com.vidlingo.core.subtitle

import org.junit.Assert.assertEquals
import org.junit.Test

class CueEditFeedbackTest {

    @Test
    fun `start nudge keeps positive duration`() {
        assertEquals(1_100L, CueTimeEdit.nudgeStart(1_000L, 3_000L, 100L))
        assertEquals(900L, CueTimeEdit.nudgeStart(1_000L, 3_000L, -100L))
        assertEquals(2_999L, CueTimeEdit.nudgeStart(2_990L, 3_000L, 100L))
        assertEquals(0L, CueTimeEdit.nudgeStart(50L, 3_000L, -100L))
    }

    @Test
    fun `end nudge never crosses start`() {
        assertEquals(3_100L, CueTimeEdit.nudgeEnd(1_000L, 3_000L, 100L))
        assertEquals(2_900L, CueTimeEdit.nudgeEnd(1_000L, 3_000L, -100L))
        assertEquals(1_001L, CueTimeEdit.nudgeEnd(1_000L, 1_020L, -100L))
    }

    @Test
    fun `shift moves whole cue and preserves duration`() {
        val (start, end) = CueTimeEdit.shift(0L, 2_000L, 3_000L)
        assertEquals(3_000L to 5_000L, start to end)
        val (left, right) = CueTimeEdit.shift(500L, 2_500L, -700L)
        assertEquals(0L to 2_000L, left to right)
    }

    @Test
    fun `edit time labels show milliseconds`() {
        assertEquals("00:00:00.100", CueTimeEdit.format(100L))
        assertEquals("00:01:02.345", CueTimeEdit.format(62_345L))
    }

    @Test
    fun `export result tells user where file went`() {
        val ok = SrtExporter.resultMessage("demo-subs.srt", 28)
        assertEquals(true, ok.contains("下载"))
        assertEquals(true, ok.contains("demo-subs.srt"))
        assertEquals(true, ok.contains("28"))
        assertEquals(true, SrtExporter.resultMessage(null, 28).contains("失败"))
    }
}
