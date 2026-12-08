package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 词级断句后处理：吸收 1~2 词碎片，避免整条词级路径被兜底规则拒绝。
 * 先于实现编写，覆盖碎片场景与不变量。
 */
class CueFragmentMergerTest {

    private fun cue(start: Long, end: Long, text: String, spk: Int = 0) =
        AsrSegment(start, end, text, spk)

    @Test
    fun `single word fragment merges into same-speaker neighbor`() {
        val cues = listOf(
            cue(0, 900, "i bought your favorite snacks", 0),
            cue(1000, 1400, "happy", 0),
            cue(1500, 3000, "birthday i hope you stay healthy", 0),
        )
        val out = CueFragmentMerger.merge(cues)
        assertEquals(2, out.size)
        // happy 是形容词修饰语，按新规则向右并入 birthday（用户要求）。
        assertTrue(out.any { it.text == "i bought your favorite snacks" })
        assertTrue(out.any { it.text == "happy birthday i hope you stay healthy" })
        assertEquals(0L, out.first().startMs)
        assertEquals(3000L, out.last().endMs)
    }

    @Test
    fun `fragment at start merges into next cue`() {
        val cues = listOf(
            cue(0, 500, "stuff", 1),
            cue(600, 2500, "i knew those two tubs of ice cream", 1),
        )
        val out = CueFragmentMerger.merge(cues)
        assertEquals(1, out.size)
        assertEquals("stuff i knew those two tubs of ice cream", out[0].text)
        assertEquals(1, out[0].speakerId)
    }

    @Test
    fun `fragment at end merges into previous cue`() {
        val cues = listOf(
            cue(0, 2500, "i went to the store this afternoon", 0),
            cue(2600, 3000, "like", 0),
        )
        val out = CueFragmentMerger.merge(cues)
        assertEquals(1, out.size)
        assertEquals("i went to the store this afternoon like", out[0].text)
    }

    @Test
    fun `response word cues are kept as legitimate short lines`() {
        val cues = listOf(
            cue(0, 2000, "birthday girl can't have a few privileges", 0),
            cue(2100, 2400, "what", 1),
            cue(2500, 4200, "i didn't say anything wrong", 1),
            cue(4300, 4600, "all right", 0),
            cue(4700, 6000, "birthday girl gets her way", 0),
        )
        val out = CueFragmentMerger.merge(cues)
        assertEquals(5, out.size)
        assertTrue(out.any { it.text == "what" })
        assertTrue(out.any { it.text == "all right" })
    }

    @Test
    fun `two word content fragment is absorbed`() {
        val cues = listOf(
            cue(0, 2000, "and always have something worth smiling about", 0),
            cue(2100, 2600, "every", 0),
            cue(2700, 3200, "single day", 0),
            cue(3300, 5000, "and here's hoping you love me", 1),
        )
        val out = CueFragmentMerger.merge(cues)
        assertEquals(2, out.size)
        assertEquals("and always have something worth smiling about every single day", out[0].text)
    }

    @Test
    fun `two response cues are never merged`() {
        val cues = listOf(
            cue(0, 500, "what", 0),
            cue(600, 1100, "okay", 1),
        )
        assertEquals(2, CueFragmentMerger.merge(cues).size)
    }

    @Test
    fun `two cues with one fragment still merge to avoid gate rejection`() {
        val cues = listOf(
            cue(0, 2000, "a long complete line here", 0),
            cue(2100, 2500, "stuff", 0),
        )
        val out = CueFragmentMerger.merge(cues)
        assertEquals(1, out.size)
        assertEquals("a long complete line here stuff", out[0].text)
    }

    @Test
    fun `merged output keeps monotonic non-overlapping timing`() {
        // 复刻真实 pipeline 的碎片序列（offline 35 条中的 3 处碎片）
        val cues = listOf(
            cue(0, 4000, "to our baby", 1),
            cue(4200, 4400, "happy", 1),
            cue(4500, 8000, "birthday i hope you stay healthy you're safe", 1),
            cue(8100, 11000, "and always have something worth smiling about", 1),
            cue(11100, 11300, "every", 1),
            cue(11400, 11900, "single day", 1),
            cue(12000, 15000, "and here's hoping you love me a little more this year", 0),
        )
        val out = CueFragmentMerger.merge(cues)
        assertEquals(4, out.size)
        assertTrue(out.zipWithNext().all { (a, b) -> a.endMs <= b.startMs && a.endMs > a.startMs })
        assertEquals(cues.first().startMs, out.first().startMs)
        assertEquals(cues.last().endMs, out.last().endMs)
    }

    @Test
    fun `full text content preserved after merging`() {
        val cues = listOf(
            cue(0, 2000, "hit everything in the freezer", 0),
            cue(2100, 2500, "to", 0),
            cue(2600, 3000, "our baby", 0),
            cue(3100, 6000, "happy birthday", 0),
        )
        val out = CueFragmentMerger.merge(cues)
        val joined = out.joinToString(" ") { it.text }
            .lowercase().replace(Regex("[^a-z0-9]"), "")
        val original = cues.joinToString(" ") { it.text }
            .lowercase().replace(Regex("[^a-z0-9]"), "")
        assertEquals(original, joined)
    }

    @Test
    fun `fragment merges left when left neighbour ends with dangling modifier`() {
        // "...keep your" | "stuff ..." → "your stuff" 必须同行
        val cues = listOf(
            cue(0, 4000, "hit everything in the freezer under that drawer where you usually keep your", 1),
            cue(4100, 4500, "stuff", 1),
            cue(4600, 7000, "i knew those two tubs of ice cream", 1),
        )
        val out = CueFragmentMerger.merge(cues)
        assertEquals(2, out.size)
        assertTrue(out[0].text.endsWith("keep your stuff"))
        assertEquals("i knew those two tubs of ice cream", out[1].text)
    }

    @Test
    fun `adjective fragment merges right when left neighbour is a complete phrase`() {
        // "to our baby" | "happy" | "birthday ..." → "happy birthday" 同行
        val cues = listOf(
            cue(0, 2000, "to our baby", 0),
            cue(2100, 2400, "happy", 0),
            cue(2500, 5000, "birthday i hope you stay healthy", 0),
        )
        val out = CueFragmentMerger.merge(cues)
        assertEquals(2, out.size)
        assertEquals("to our baby", out[0].text)
        assertEquals("happy birthday i hope you stay healthy", out[1].text)
    }

    @Test
    fun `determiner fragment after preposition merges left to keep prepositional phrase`() {
        // "...smiling about" | "every" | "single day" → "...about every single day"
        val cues = listOf(
            cue(0, 3000, "and always have something worth smiling about", 1),
            cue(3100, 3400, "every", 1),
            cue(3500, 4000, "single day", 1),
            cue(4100, 6000, "and here's hoping you love me", 0),
        )
        val out = CueFragmentMerger.merge(cues)
        assertEquals(2, out.size)
        assertEquals("and always have something worth smiling about every single day", out[0].text)
    }

    @Test
    fun `empty and single cue returned unchanged`() {
        assertTrue(CueFragmentMerger.merge(emptyList()).isEmpty())
        val one = listOf(cue(0, 500, "what", 0))
        assertEquals(one, CueFragmentMerger.merge(one))
    }
}
