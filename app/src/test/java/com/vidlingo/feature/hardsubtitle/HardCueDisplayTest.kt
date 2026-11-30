package com.vidlingo.feature.hardsubtitle

import com.vidlingo.core.database.HardCue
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
    fun `mixed ocr text is exposed as separate english and chinese fields`() {
        val input = listOf(
            HardCue("h1", "m1", 0, 1_000, "hello 你好", 0f, 0f, 1f, 1f),
        )

        val cue = HardCueDisplay.asCues(input).single()

        assertEquals("hello", cue.en)
        assertEquals("你好", cue.zh)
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
}
