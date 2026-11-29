package com.vidlingo.core.subtitle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleParserTest {

    private fun read(name: String): String =
        javaClass.classLoader!!.getResourceAsStream("subtitles/$name")!!.use {
            it.readBytes().toString(Charsets.UTF_8)
        }

    // ---------------- SRT ----------------

    @Test
    fun `parse srt sample1 with sequence numbers and comma milliseconds`() {
        val cues = SubtitleParser.parseSrt(read("sample1.srt"))
        assertEquals(2, cues.size)

        assertEquals(1000L, cues[0].startMs)
        assertEquals(3500L, cues[0].endMs)
        assertEquals("你好，世界", cues[0].zh)
        assertEquals("Hello, world!", cues[0].en)
        assertEquals("你好，世界\nHello, world!", cues[0].raw)

        assertEquals(4000L, cues[1].startMs)
        assertEquals(6000L, cues[1].endMs)
        assertEquals("欢迎使用", cues[1].zh)
        assertEquals("Welcome to VidLingo", cues[1].en)
    }

    @Test
    fun `parse srt sample2 with dot milliseconds and inline mixed text`() {
        val cues = SubtitleParser.parseSrt(read("sample2.srt"))
        assertEquals(2, cues.size)

        assertEquals(100L, cues[0].startMs)
        assertEquals(2200L, cues[0].endMs)
        assertEquals("你好", cues[0].zh)
        assertEquals("Hello", cues[0].en)

        assertEquals(2300L, cues[1].startMs)
        assertEquals(4400L, cues[1].endMs)
        assertEquals("北京", cues[1].zh)
        assertEquals("I love", cues[1].en)
    }

    @Test
    fun `parse srt sample3 skips VTT style header`() {
        val cues = SubtitleParser.parseSrt(read("sample3.srt"))
        assertEquals(2, cues.size)
        assertEquals(1000L, cues[0].startMs)
        assertEquals("全中文内容", cues[0].zh)
        assertEquals("", cues[0].en)
        assertEquals(2500L, cues[1].startMs)
        assertEquals("", cues[1].zh)
        assertEquals("Pure English line", cues[1].en)
    }

    // ---------------- VTT ----------------

    @Test
    fun `parse vtt sample1 skips header and NOTE and strips tags`() {
        val cues = SubtitleParser.parseVtt(read("sample1.vtt"))
        assertEquals(2, cues.size)

        assertEquals(1000L, cues[0].startMs)
        assertEquals(3000L, cues[0].endMs)
        assertEquals("你好", cues[0].zh)
        assertEquals("Hello", cues[0].en)
        assertEquals("你好 Hello", cues[0].raw)

        assertEquals(4000L, cues[1].startMs)
        assertEquals("欢迎", cues[1].zh)
        assertEquals("Welcome", cues[1].en)
    }

    @Test
    fun `parse vtt sample2 skips STYLE and REGION and keeps cue settings out of text`() {
        val cues = SubtitleParser.parseVtt(read("sample2.vtt"))
        assertEquals(2, cues.size)

        assertEquals(60000L, cues[0].startMs)
        assertEquals(62500L, cues[0].endMs)
        assertEquals("第一行中文", cues[0].zh)
        assertEquals("Second line English", cues[0].en)
        assertEquals("第一行中文\nSecond line English", cues[0].raw)

        assertEquals(63000L, cues[1].startMs)
        assertEquals("北京", cues[1].zh)
        assertEquals("Hello", cues[1].en)
    }

    @Test
    fun `parse vtt sample3 keeps pure language lines on their own side`() {
        val cues = SubtitleParser.parseVtt(read("sample3.vtt"))
        assertEquals(2, cues.size)

        assertEquals(500L, cues[0].startMs)
        assertEquals(1500L, cues[0].endMs)
        assertEquals("", cues[0].zh)
        assertEquals("This is entirely English text", cues[0].en)

        assertEquals(2000L, cues[1].startMs)
        assertEquals("这是完全中文的文本", cues[1].zh)
        assertEquals("", cues[1].en)
    }

    // ---------------- ASS ----------------

    @Test
    fun `parse ass sample1 reads only Events Dialogue lines`() {
        val cues = SubtitleParser.parseAss(read("sample1.ass"))
        assertEquals(3, cues.size)

        assertEquals(1000L, cues[0].startMs)
        assertEquals(3500L, cues[0].endMs)
        assertEquals("你好，世界", cues[0].zh)
        assertEquals("", cues[0].en)

        assertEquals(4000L, cues[1].startMs)
        assertEquals("Hello world", cues[1].raw)
        assertEquals("Hello world", cues[1].en)

        assertEquals(7000L, cues[2].startMs)
        assertEquals("第一行\n第二行", cues[2].raw)
        assertEquals("第一行 第二行", cues[2].zh)
    }

    @Test
    fun `parse ass sample2 handles 1 digit centiseconds and inline mixed text`() {
        val cues = SubtitleParser.parseAss(read("sample2.ass"))
        assertEquals(2, cues.size)

        assertEquals(1000L, cues[0].startMs)
        assertEquals(2000L, cues[0].endMs)
        assertEquals("你好", cues[0].zh)
        assertEquals("Hello", cues[0].en)

        assertEquals(60500L, cues[1].startMs)
        assertEquals(62500L, cues[1].endMs)
        assertEquals("北京", cues[1].zh)
        assertEquals("is great", cues[1].en)
    }

    @Test
    fun `parse ass sample3 ignores Comment lines and outside sections`() {
        val cues = SubtitleParser.parseAss(read("sample3.ass"))
        assertEquals(2, cues.size)
        assertEquals(10000L, cues[0].startMs)
        assertEquals("Welcome", cues[0].en)
        assertEquals(12000L, cues[1].startMs)
        assertEquals("完全中文", cues[1].zh)
    }

    // ---------------- 分派 / 拆分 / 查找 ----------------

    @Test
    fun `parse dispatches by extension case insensitively and sorts by start`() {
        val srt = SubtitleParser.parse("movie.SRT", read("sample2.srt"))
        assertEquals(2, srt.size)
        assertEquals(100L, srt[0].startMs)
        assertTrue(srt[0].startMs <= srt[1].startMs)

        assertEquals(2, SubtitleParser.parse("movie.VTT", read("sample3.vtt")).size)
        assertEquals(2, SubtitleParser.parse("movie.ASS", read("sample3.ass")).size)
        assertTrue(SubtitleParser.parse("movie.mp4", "not a subtitle").isEmpty())
    }

    @Test
    fun `splitBilingual handles upper lower lines and inline mixing`() {
        assertEquals("你好" to "world", SubtitleParser.splitBilingual("你好\nworld"))
        assertEquals("北京" to "I love", SubtitleParser.splitBilingual("I love 北京"))
        assertEquals("你好 世界" to "Hello world", SubtitleParser.splitBilingual("Hello 你好 world 世界"))
    }

    @Test
    fun `splitBilingual handles pure Chinese and pure English`() {
        assertEquals("这是纯中文" to "", SubtitleParser.splitBilingual("这是纯中文"))
        assertEquals("" to "Pure English", SubtitleParser.splitBilingual("Pure English"))
        assertEquals("" to "", SubtitleParser.splitBilingual("  \n  "))
    }

    @Test
    fun `CJK ratio boundary is strictly greater than 0_3`() {
        // 3 / 10 == 0.3，不满足 > 0.3，整行归英文
        val atBoundary = SubtitleParser.splitBilingual("你好啊.......")
        assertEquals("", atBoundary.first)
        assertEquals("你好啊.......", atBoundary.second)

        // 4 / 10 == 0.4 > 0.3，归中文
        val aboveBoundary = SubtitleParser.splitBilingual("你好啊呀......")
        assertEquals("你好啊呀......", aboveBoundary.first)
        assertEquals("", aboveBoundary.second)
    }

    @Test
    fun `findCue hits ranges including boundaries`() {
        val cues = listOf(
            Cue(1000, 2000, "a", "", "a"),
            Cue(2000, 3000, "b", "", "b"),
            Cue(3000, 4000, "c", "", "c"),
        )
        assertEquals("a", SubtitleParser.findCue(cues, 1000)?.zh)
        assertEquals("a", SubtitleParser.findCue(cues, 1500)?.zh)
        assertEquals("b", SubtitleParser.findCue(cues, 2000)?.zh)
        assertEquals("c", SubtitleParser.findCue(cues, 3999)?.zh)
    }

    @Test
    fun `findCue in gap falls back to closest prior end that is not earlier than position`() {
        val cues = listOf(
            Cue(1000, 5000, "long", "", "long"),
            Cue(2000, 3000, "short", "", "short"),
            Cue(6000, 7000, "later", "", "later"),
        )
        assertEquals("long", SubtitleParser.findCue(cues, 3500)?.zh)
        assertEquals("long", SubtitleParser.findCue(cues, 4500)?.zh)
        assertNull(SubtitleParser.findCue(cues, 5500))
    }

    @Test
    fun `findCue returns null when out of bounds or empty`() {
        val cues = listOf(Cue(1000, 2000, "a", "", "a"))
        assertNull(SubtitleParser.findCue(cues, 999))
        assertNull(SubtitleParser.findCue(cues, 2001))
        assertNull(SubtitleParser.findCue(emptyList(), 1000))
    }
}
