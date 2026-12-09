package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v3.8.4-ultimate：语法底座 + 逗号防爆 + Turn Smoothing + Case Normalizer。 */
class SpeakerAwareCueBuilderTest {

    private fun sw(i: Int, start: Long, end: Long, text: String, spk: Int = 0) =
        SpeakerAwareCueBuilder.SpeakerWord(AlignedWord(start, end, text), spk)

    private fun runOn(words: List<String>, step: Long = 450L) = words.mapIndexed { i, w ->
        sw(i, i * step, i * step + 400L, w)
    }

    @Test
    fun `MUST_CUT speaker change regardless of grammar`() {
        val words = listOf(
            sw(0, 0, 400, "open"),
            sw(1, 450, 850, "the", 0),
            sw(2, 900, 1300, "box", 0),
            sw(3, 2000, 2400, "what", 1),   // gap=700ms 且换人
            sw(4, 2450, 2850, "a", 1),
            sw(5, 2900, 3300, "big", 1),
            sw(6, 3350, 3750, "red", 1),
            sw(7, 3800, 4200, "box", 1),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals(2, cues.size)
        assertTrue(cues[1].text.startsWith("what a big red box"))
    }

    @Test
    fun `MUST_CUT gap over 800ms`() {
        val words = listOf(
            sw(0, 0, 400, "first"),
            sw(1, 1250, 1650, "second"), // gap=850ms
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals(2, cues.size)
        assertEquals("first", cues[0].text)
    }

    @Test
    fun `gap 500ms after function word is merged not cut`() {
        val words = listOf(
            sw(0, 0, 400, "about"),
            sw(1, 900, 1300, "every"), // gap=500ms，左侧 about 是虚词 → FORBID
        )
        assertEquals(1, SpeakerAwareCueBuilder.build(words).size)
    }

    @Test
    fun `SAFE_CUT period with content word before`() {
        val words = listOf(
            sw(0, 0, 400, "learn."),
            sw(1, 450, 850, "next"), // gap=50ms
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals(2, cues.size)
        assertEquals("learn.", cues[0].text)
        assertEquals("next", cues[1].text)
    }

    @Test
    fun `FORBID_CUT erases punctuation after function word`() {
        val words = listOf(
            sw(0, 0, 400, "about"),
            sw(1, 450, 850, "a?"),
            sw(2, 900, 1300, "situation"),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals(1, cues.size)
        assertFalse(cues[0].text.contains("?"))
        assertEquals("about a situation", cues[0].text)
    }

    @Test
    fun `FORBID_CUT erases comma after about`() {
        val words = listOf(
            sw(0, 0, 400, "smiling"),
            sw(1, 450, 850, "about,"),
            sw(2, 900, 1300, "every"),
            sw(3, 1350, 1750, "single"),
            sw(4, 1800, 2200, "day."),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals(1, cues.size)
        assertFalse(cues[0].text.contains("about,"))
        assertTrue(cues[0].text.contains("about every single day"))
    }

    @Test
    fun `All right then is not truncated`() {
        val words = listOf(
            sw(0, 0, 400, "all"),
            sw(1, 450, 850, "right,"),
            sw(2, 900, 1300, "then"),
            sw(3, 1350, 1750, "to"),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals(1, cues.size)
        assertEquals("all right, then to", cues[0].text)
    }

    @Test
    fun `no hard word cut - 25 words without punctuation stay whole`() {
        val cues = SpeakerAwareCueBuilder.build(runOn((0 until 25).map { "w$it" }))
        assertEquals("no hard word cut: ${cues.map { it.text }}", 1, cues.size)
        assertEquals(25, cues[0].text.split(' ').size)
    }

    @Test
    fun `v384 burst splits long lowercase wall without hard word cut`() {
        val text = ("We spent almost 40 minutes in the store just picking birthday cards i thought " +
            "the one with the puppy was cute but he insisted on getting one with more room to write " +
            "so we ended up buying one each which means you're getting two love letters later and " +
            "just so we're clear you're not allowed to play favorites just because his has more " +
            "words you could draw fewer hearts").split(' ')
        val cues = SpeakerAwareCueBuilder.build(runOn(text))
        assertTrue("burst required: ${cues.map { it.text }}", cues.size >= 4)
        assertTrue("no word wall: ${cues.map { it.text.split(' ').size }}",
            cues.all { it.text.split(' ').size <= 20 })
    }

    @Test
    fun `v388 comma burst cuts after snacks and lowers next Hit`() {
        // 19 词长块，逗号后 13 词 >10 → 切在逗号后，逗号留上一句。
        val text = ("I bought your favorite snacks, Hit everything in the freezer under " +
            "that drawer where you usually keep your stuff.").split(' ')
        val cues = SpeakerAwareCueBuilder.build(runOn(text))
        assertEquals("comma cut: ${cues.map { it.text }}", 2, cues.size)
        assertEquals("I bought your favorite snacks,", cues[0].text)
        assertTrue("Hit lowered: ${cues[1].text}", cues[1].text.startsWith("hit everything"))
    }

    @Test
    fun `v3814 short quip smoothing keeps first speaker and lowercases inner word`() {
        val words = listOf(
            sw(0, 0, 400, "I"),
            sw(1, 450, 850, "hope"),
            sw(2, 900, 1300, "you", 0),
            sw(3, 1300, 1700, "Stay", 1),  // gap=0ms
            sw(4, 1750, 2150, "healthy.", 1),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals(1, cues.size)
        assertEquals("I hope you stay healthy.", cues[0].text)
        assertEquals(0, cues[0].speakerId)
    }

    @Test
    fun `grace window merges nine word fragment with one word fragment`() {
        // 9 词 + 1 词 = 10、gap=0、B 首词非公理表词 → 强制合并取 A 说话人。
        val a = ("You're always have something worth smiling about every single").split(' ')
        val words = a.mapIndexed { i, w -> sw(i, i * 450L, i * 450L + 400L, w, 0) } +
            sw(a.size, a.size * 450L, a.size * 450L + 400L, "day.", 1)
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals("must merge: ${cues.map { it.text }}", 1, cues.size)
        assertEquals(0, cues[0].speakerId)
        assertTrue(cues[0].text.endsWith("every single day."))
    }

    @Test
    fun `smoothing vetoed when A ends with terminal punctuation`() {
        val words = listOf(
            sw(0, 0, 400, "learn.", 0),
            sw(1, 450, 850, "day.", 1), // gap=50ms，但 A 已句号结束
        )
        assertEquals(2, SpeakerAwareCueBuilder.build(words).size)
    }

    @Test
    fun `smoothing vetoed when B starts with grammar word`() {
        val words = listOf(
            sw(0, 0, 400, "open", 0),
            sw(1, 450, 850, "the", 0),
            sw(2, 900, 1300, "box", 0),
            sw(3, 1350, 1750, "to", 1),
            sw(4, 1800, 2200, "the", 1),
            sw(5, 2250, 2650, "party.", 1),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals("grammar starter must stay split: ${cues.map { it.text }}", 2, cues.size)
    }

    @Test
    fun `v3814 B starter This smooths misjudged switch even with long A`() {
        val words = listOf(
            sw(0, 0, 400, "I"),
            sw(1, 450, 850, "went"),
            sw(2, 900, 1300, "to"),
            sw(3, 1350, 1750, "the"),
            sw(4, 1800, 2200, "store", 0),
            sw(5, 2230, 2630, "This", 1),  // gap=30ms
            sw(6, 2680, 3080, "afternoon", 1),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals("must merge: ${cues.map { it.text }}", 1, cues.size)
        assertEquals(0, cues[0].speakerId)
        assertTrue(cues[0].text.startsWith("I went to the store this afternoon"))
    }

    @Test
    fun `v3814 A tail preposition smooths misjudged switch`() {
        val words = listOf(
            sw(0, 0, 400, "I"),
            sw(1, 450, 850, "am"),
            sw(2, 900, 1300, "looking"),
            sw(3, 1350, 1750, "forward"),
            sw(4, 1800, 2200, "to", 0),
            sw(5, 2300, 2700, "the", 1),  // gap=100ms
            sw(6, 2750, 3150, "party.", 1),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals("must merge: ${cues.map { it.text }}", 1, cues.size)
        assertEquals(0, cues[0].speakerId)
        assertEquals("I am looking forward to the party.", cues[0].text)
    }

    @Test
    fun `smoothing skipped on pause of 700ms`() {
        val words = listOf(
            sw(0, 0, 400, "hope", 0),
            sw(1, 1000, 1400, "you", 0),
            sw(2, 2100, 2500, "Stay", 1), // gap=700ms
            sw(3, 2550, 2950, "healthy.", 1),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertTrue("no smoothing on big pause: ${cues.map { it.text }}", cues.size >= 2)
    }

    @Test
    fun `smoothing requires different speaker`() {
        val words = listOf(
            sw(0, 0, 400, "learn."),
            sw(1, 450, 850, "Stay"),
            sw(2, 900, 1300, "healthy."),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals("same speaker stays split: ${cues.map { it.text }}", 2, cues.size)
    }

    @Test
    fun `case normalizer lowers ordinary capitals but keeps proper nouns and I`() {
        val text = ("Birthday girl Gets her way today with Arthur and Monica and Paddy " +
            "and Sweetheart.").split(' ')
        val cues = SpeakerAwareCueBuilder.build(runOn(text))
        assertEquals(1, cues.size)
        assertEquals(
            "Birthday girl gets her way today with Arthur and Monica and Paddy and sweetheart.",
            cues[0].text,
        )
    }

    @Test
    fun `case normalizer capitalizes only after period or speaker change`() {
        val words = listOf(
            sw(0, 0, 400, "learn."),
            sw(1, 450, 850, "Hit"),
            sw(2, 900, 1300, "it."),
            sw(3, 1750, 2150, "Come", 1), // gap=450ms → MUST_CUT，不被短句平滑吞掉
            sw(4, 2200, 2600, "here.", 1),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals(3, cues.size)
        assertEquals("Hit it.", cues[1].text)
        assertEquals("Come here.", cues[2].text)
    }
}
