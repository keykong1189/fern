package com.vidlingo.feature.hardsubtitle

import com.vidlingo.core.database.HardCue
import com.vidlingo.core.subtitle.CueAlignmentPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class HardCueDisplayTest {
    @Test
    fun `hard cues are sorted and exposed as displayable english cues`() {
        val input = listOf(
            HardCue("h2", "m1", 2_000, 3_000, "second", 0f, 0f, 1f, 1f),
            HardCue("h1", "m1", 0, 1_000, "first", 0f, 0f, 1f, 1f),
        )

        val result = HardCueDisplay.asCues(input)

        assertEquals(listOf("first", "second"), result.map { it.en })
        assertEquals(listOf(0L, 2_000L), result.map { it.startMs })
        assertEquals(listOf("", ""), result.map { it.zh })
    }

    @Test
    fun `first display cue skips near-same-start variant that was filtered`() {
        // 真机首句：0ms 变体与 250ms 正句仅差 250ms，prepared 只留后者；
        // 自动跳首句必须跳到 250ms，否则落在空档看不到气泡。
        val input = listOf(
            HardCue("h0", "m1", 0, 500, "to the autest prettiest ...", 0f, 0f, 1f, 1f),
            HardCue("h1", "m1", 250, 2_000, "bought your favorite snacks 我买了你爱吃的零食", 0f, 0f, 1f, 1f),
        )
        val first = HardCueDisplay.asCues(input).first()
        assertEquals(250L, first.startMs)
        assertEquals(false, HardCueDisplay.cueAt(input, 100L)?.en?.isNotBlank() ?: false)
        assertEquals(true, HardCueDisplay.cueAt(input, first.startMs + 100L)?.en?.isNotBlank() ?: false)
    }

    @Test
    fun `stored ocr duplicates are hidden in display list`() {
        val input = listOf(
            HardCue("h1", "m1", 0, 1_000, "I knew those two tubs of ice cream were yours 我就知道", 0f, 0f, 1f, 1f),
            HardCue("h2", "m1", 1_000, 2_000, "I knew those two tubs of le ream were yours 我就知道", 0f, 0f, 1f, 1f),
        )

        val result = HardCueDisplay.asCues(input)

        assertEquals(1, result.size)
        assertEquals(0L, result[0].startMs)
        assertEquals(2_000L, result[0].endMs)
    }

    @Test
    fun `same-start ocr variants keep last cue with real duration`() {
        val input = listOf(
            HardCue("h1", "m1", 0, 2_000, "variant a", 0f, 0f, 1f, 1f),
            HardCue("h2", "m1", 0, 3_000, "variant b", 0f, 0f, 1f, 1f),
        )

        val result = HardCueDisplay.asCues(input)

        assertEquals(1, result.size)
        assertEquals(0L, result[0].startMs)
        assertEquals(3_000L, result[0].endMs)
        assertEquals(true, HardCueDisplay.cueAt(input, 0L)?.en?.isNotBlank())
    }

    @Test
    fun `mixed ocr text is exposed as separate english and chinese fields`() {
        val input = listOf(
            HardCue("h1", "m1", 0, 1_000, "hello 你好", 0f, 0f, 1f, 1f),
        )

        val cue = HardCueDisplay.asCues(input).single()

        assertEquals("hello", cue.en)
        assertEquals("你好", cue.zh)
    }

    @Test
    fun `overlapping cues select latest start and stale cue ends at next start`() {
        val input = listOf(
            HardCue(
                "h10", "m1", 18_000, 22_000,
                "but lucky's a good girl 但是乐乐是个好孩子",
                0f, 0f, 1f, 1f,
            ),
            HardCue(
                "h11", "m1", 20_000, 24_000,
                "lucky always listens 乐乐一直都很听话",
                0f, 0f, 1f, 1f,
            ),
        )

        val active = HardCueDisplay.cueAt(input, 21_000)!!
        assertEquals("lucky always listens", active.en)
        assertEquals("乐乐一直都很听话", active.zh)

        val display = HardCueDisplay.asCues(input)
        assertEquals(20_000L, display[0].endMs)
        assertEquals(20_000L, display[1].startMs)
    }

    @Test
    fun `active cue keeps bilingual split so chinese masks work`() {
        val input = listOf(
            HardCue(
                "h1", "m1", 0, 6_000,
                "hid everything in the freezer under that drawer where you usually keep your stuff 把所有东西都藏在放东西的抽屉下面的冰箱里",
                0f, 0f, 1f, 1f,
            ),
        )

        val cue = HardCueDisplay.cueAt(input, 6_000)!!

        assertEquals(
            "hid everything in the freezer under that drawer where you usually keep your stuff",
            cue.en,
        )
        assertEquals("把所有东西都藏在放东西的抽屉下面的冰箱里", cue.zh)
    }

    @Test
    fun `short gap between cues is filled so bubble stays visible`() {
        val input = listOf(
            HardCue("h1", "m1", 27_000, 29_000, "we're keeping her 我们留下她", 0f, 0f, 1f, 1f),
            HardCue("h2", "m1", 32_000, 34_000, "all right then 那好吧", 0f, 0f, 1f, 1f),
        )

        assertEquals("we're keeping her", HardCueDisplay.cueAt(input, 30_000L)?.en)
        assertEquals(32_000L, HardCueDisplay.asCues(input)[0].endMs)
    }

    @Test
    fun `long silent gap keeps blank bubble instead of stale subtitle`() {
        val input = listOf(
            HardCue("h1", "m1", 0, 1_000, "first", 0f, 0f, 1f, 1f),
            HardCue("h2", "m1", 30_000, 31_000, "second", 0f, 0f, 1f, 1f),
        )

        assertEquals(null, HardCueDisplay.cueAt(input, 10_000L))
    }

    @Test
    fun `garbage ocr lines and same-start variants never reach bubble or list`() {
        val input = listOf(
            HardCue("h1", "m1", 32_000, 32_001, "/ 时Men 那好吧", 0f, 0f, 1f, 1f),
            HardCue("h2", "m1", 32_050, 33_000, "all right then 那好吧", 0f, 0f, 1f, 1f),
            HardCue("h3", "m1", 40_000, 41_000, "tYou can have a toast with us", 0f, 0f, 1f, 1f),
        )

        val cues = HardCueDisplay.asCues(input)
        assertEquals(2, cues.size)
        assertEquals("all right then 那好吧", cues[0].en + " " + cues[0].zh)
        assertEquals("You can have a toast with us", cues[1].en)
        assertEquals(33_050L, cues[0].endMs)
        assertEquals(null, HardCueDisplay.cueAt(input, 32_000L))
    }

    @Test
    fun `alignment offset applies to hard subtitle cues too`() {
        val input = listOf(
            HardCue("h1", "m1", 10_000, 14_000, "first line 第一行", 0f, 0f, 1f, 1f),
            HardCue("h2", "m1", 20_000, 24_000, "second line 第二行", 0f, 0f, 1f, 1f),
        )
        // 用户在媒体 22s 听到第二句、点对齐：偏移 = 22s - 20s = 2s。
        val offset = CueAlignmentPolicy.offsetFor(22_000L, 20_000L)
        val effective = CueAlignmentPolicy.effectiveMs(22_000L, offset)
        assertEquals("second line", HardCueDisplay.cueAt(input, effective)!!.en)
        // 未偏移前 22s 同样是第二句；把播放推进到 26s，偏移后仍能命中第二句而非落空。
        assertEquals("second line", HardCueDisplay.cueAt(input, CueAlignmentPolicy.effectiveMs(26_000L, offset))!!.en)
        assertEquals(0L, CueAlignmentPolicy.offsetFor(20_000L, 20_000L))
    }
}
