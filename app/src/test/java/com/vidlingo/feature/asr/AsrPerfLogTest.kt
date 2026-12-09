package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** 性能日志必须能在设置页导出后直接算出各阶段耗时。 */
class AsrPerfLogTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun `stages record relative time and finish writes total`() {
        val dir: File = tmp.newFolder("crash-logs")
        val t0 = 1_000L
        AsrPerfLog.stageAt(dir, t0, 1_000L, "decodeDone", "pcmDurationMs=5860517")
        AsrPerfLog.stageAt(dir, t0, 130_000L, "chunks", "count=208")
        AsrPerfLog.finishAt(dir, t0, 500_000L, cueCount = 1579, failedChunks = 0, segments = 2151)

        val text = File(dir, AsrPerfLog.FILE_NAME).readText()
        val lines = text.trim().split('\n')
        assertEquals(3, lines.size)
        assertEquals("stage decodeDone t+0ms pcmDurationMs=5860517", lines[0])
        assertEquals("stage chunks t+129000ms count=208", lines[1])
        assertEquals(
            "FINISH totalMs=499000 cues=1579 segments=2151 failedChunks=0",
            lines[2],
        )
    }

    @Test
    fun `finish total can be derived from stage timestamps`() {
        val dir: File = tmp.newFolder("crash-logs")
        val t0 = 0L
        AsrPerfLog.stageAt(dir, t0, 62_000L, "decodeDone")
        AsrPerfLog.finishAt(dir, t0, 71_000L, cueCount = 10, failedChunks = 0, segments = 12)
        val text = File(dir, AsrPerfLog.FILE_NAME).readText()
        val decode = Regex("stage decodeDone t\\+(\\d+)ms").find(text)!!.groupValues[1].toLong()
        val total = Regex("FINISH totalMs=(\\d+)").find(text)!!.groupValues[1].toLong()
        assertTrue(decode < total)
        assertTrue(total - decode == 9_000L)
    }

    @Test
    fun `summary records full chain stage durations and rtf`() {
        val dir: File = tmp.newFolder("summary-logs")
        AsrPerfLog.summaryAt(
            dir = dir,
            audioMs = 10_000L,
            totalMs = 2_000L,
            decodeMs = 200L,
            loadMs = 100L,
            recognizeMs = 1_200L,
            postMs = 200L,
            alignMs = 0L,
            translateMs = 250L,
            writeMs = 50L,
            moonshineTranscribeMs = 1_000L,
            cueCount = 5,
            faSegments = 0,
            faAligned = 0,
        )
        val line = File(dir, AsrPerfLog.FILE_NAME).readText().trim()
        assertEquals(
            "SUMMARY audioMs=10000 totalMs=2000 decodeMs=200 loadMs=100 recognizeMs=1200 " +
                "postMs=200 alignMs=0 translateMs=250 writeMs=50 rtfTotal=0.2000 " +
                "rtfMoonshine=0.1000 speedX=5.00 cues=5 faSegments=0 faAligned=0",
            line,
        )
    }

    @Test
    fun `summary records forced alignment stats`() {
        val dir: File = tmp.newFolder("fa-logs")
        AsrPerfLog.summaryAt(
            dir = dir,
            audioMs = 10_000L,
            totalMs = 2_500L,
            decodeMs = 200L,
            loadMs = 100L,
            recognizeMs = 1_200L,
            postMs = 200L,
            alignMs = 450L,
            translateMs = 300L,
            writeMs = 50L,
            moonshineTranscribeMs = 1_000L,
            cueCount = 12,
            faSegments = 10,
            faAligned = 9,
        )
        val line = File(dir, AsrPerfLog.FILE_NAME).readText().trim()
        assertTrue(line.contains("alignMs=450"))
        assertTrue(line.contains("faSegments=10 faAligned=9"))
    }
}
