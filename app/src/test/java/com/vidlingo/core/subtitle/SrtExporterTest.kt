package com.vidlingo.core.subtitle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** v3.8.5：导出 SRT 的时间格式与说话人前缀。 */
class SrtExporterTest {

    @Test
    fun `srt uses comma milliseconds and keeps speaker label`() {
        val srt = SrtExporter.format(
            listOf(
                Cue(1_100, 3_205, "", "I went to the store", "", 0),
                Cue(3_300, 4_000, "谢谢", "This afternoon.", "", 1),
            ),
        )
        assertTrue(srt.startsWith("1\n00:00:01,100 --> 00:00:03,205\n[S1] I went to the store\n"))
        assertTrue(srt.contains("2\n00:00:03,300 --> 00:00:04,000\n[S2] This afternoon.\n谢谢\n"))
        assertEquals(2, srt.trim().split("\n\n").size)
    }
}
