package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakerAwareCueBuilderTest {

    private fun word(i: Int, start: Long, end: Long, text: String = "w$i") =
        AlignedWord(start, end, text)

    @Test
    fun `speaker change forces a one-word cue`() {
        val words = listOf(
            SpeakerAwareCueBuilder.SpeakerWord(word(0, 100, 900, "ice"), 0),
            SpeakerAwareCueBuilder.SpeakerWord(word(1, 900, 1500, "cream"), 0),
            SpeakerAwareCueBuilder.SpeakerWord(word(2, 1500, 1600, "what"), 1),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals(2, cues.size)
        assertEquals("ice cream", cues[0].text)
        assertEquals(0, cues[0].speakerId)
        assertEquals("what", cues[1].text)
        assertEquals(1, cues[1].speakerId)
        assertEquals(1500L, cues[1].startMs)
        assertEquals(1600L, cues[1].endMs)
    }

    @Test
    fun `pause longer than threshold cuts cue`() {
        val words = listOf(
            SpeakerAwareCueBuilder.SpeakerWord(word(0, 100, 900, "apple"), 0),
            SpeakerAwareCueBuilder.SpeakerWord(word(1, 1500, 2000, "banana"), 0),
        )
        assertEquals(2, SpeakerAwareCueBuilder.build(words).size)
    }

    @Test
    fun `long run cuts near preposition after twelve words`() {
        val words = (0 until 14).map { i ->
            SpeakerAwareCueBuilder.SpeakerWord(
                word(i, i * 500L, i * 500L + 400L, if (i == 9) "with" else "w$i"),
                0,
            )
        }
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals(2, cues.size)
        assertEquals(9, cues[0].text.split(' ').size)
        assertEquals("with", cues[1].text.split(' ').first())
    }

    @Test
    fun `cut shifts past dangling determiner instead of leaving it at line end`() {
        // 14 个词，第 12 词是限定词 your：硬切点不能停在 your，须后移到词组结尾。
        val words = (0 until 16).map { i ->
            SpeakerAwareCueBuilder.SpeakerWord(
                word(i, i * 500L, i * 500L + 400L, if (i == 12) "your" else if (i == 13) "stuff" else "w$i"),
                0,
            )
        }
        val cues = SpeakerAwareCueBuilder.build(words)
        assertTrue(
            "first cue must not end with dangling determiner: ${cues.firstOrNull()?.text}",
            cues.firstOrNull()?.text?.split(' ')?.last() != "your",
        )
        val joined = cues.joinToString(" ") { it.text }
        assertTrue("your stuff must stay adjacent", joined.contains("your stuff"))
    }

    @Test
    fun `cut shifts past dangling preposition phrase`() {
        val words = (0 until 16).map { i ->
            SpeakerAwareCueBuilder.SpeakerWord(
                word(i, i * 500L, i * 500L + 400L, when (i) { 12 -> "to"; 13 -> "our"; 14 -> "baby"; else -> "w$i" }),
                0,
            )
        }
        val cues = SpeakerAwareCueBuilder.build(words)
        val joined = cues.joinToString(" ") { it.text }
        assertTrue("prepositional phrase must stay together", joined.contains("to our baby"))
        assertTrue(
            "first cue must not end with dangling preposition",
            cues.firstOrNull()?.text?.split(' ')?.last() != "to",
        )
    }

    @Test
    fun `speaker change after pronoun does not cut between I and knew`() {
        // 真机瑕疵：S1 "...stuff. I" | S2 "knew those two" — I|knew 禁止切
        val words = listOf(
            SpeakerAwareCueBuilder.SpeakerWord(word(0, 0, 400, "everything"), 0),
            SpeakerAwareCueBuilder.SpeakerWord(word(1, 450, 850, "I"), 0),
            SpeakerAwareCueBuilder.SpeakerWord(word(2, 900, 1300, "knew"), 1),
            SpeakerAwareCueBuilder.SpeakerWord(word(3, 1350, 1750, "those"), 1),
            SpeakerAwareCueBuilder.SpeakerWord(word(4, 1800, 2200, "two"), 1),
            SpeakerAwareCueBuilder.SpeakerWord(word(5, 2250, 2650, "tubs"), 1),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertTrue("I knew must stay in one cue: ${cues.map { it.text }}",
            cues.any { it.text.contains("I knew") })
    }

    @Test
    fun `speaker change after preposition does not cut at preposition`() {
        // 真机瑕疵：S1 "good at" | S2 "sneaking your own"
        val words = listOf(
            SpeakerAwareCueBuilder.SpeakerWord(word(0, 0, 400, "good"), 0),
            SpeakerAwareCueBuilder.SpeakerWord(word(1, 450, 850, "at"), 0),
            SpeakerAwareCueBuilder.SpeakerWord(word(2, 900, 1300, "sneaking"), 1),
            SpeakerAwareCueBuilder.SpeakerWord(word(3, 1350, 1750, "your"), 1),
            SpeakerAwareCueBuilder.SpeakerWord(word(4, 1800, 2200, "own"), 1),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertTrue("at sneaking must stay: ${cues.map { it.text }}",
            cues.any { it.text.contains("at sneaking") })
    }

    @Test
    fun `lookback moves cut before pronoun when speaker run is long`() {
        // 长说话人段：切点从 I|knew 回溯到 I 之前，保住 I knew 短语
        val words = mutableListOf<SpeakerAwareCueBuilder.SpeakerWord>()
        words += SpeakerAwareCueBuilder.SpeakerWord(word(0, 0, 400, "yesterday"), 0)
        words += SpeakerAwareCueBuilder.SpeakerWord(word(1, 450, 850, "I"), 0)
        repeat(6) { i ->
            words += SpeakerAwareCueBuilder.SpeakerWord(
                word(2 + i, 900L + i * 450L, 1300L + i * 450L, "knew$i"), 1,
            )
        }
        val cues = SpeakerAwareCueBuilder.build(words)
        val first = cues.firstOrNull()?.text.orEmpty()
        assertTrue("cut must be before I, not after: $first", !first.endsWith(" I"))
    }

    @Test
    fun `quantifier does not get cut from its noun`() {
        // 真机瑕疵 "Could draw fewer" | "Hearts and write a"
        val words = listOf(
            SpeakerAwareCueBuilder.SpeakerWord(word(0, 0, 400, "you"), 1),
            SpeakerAwareCueBuilder.SpeakerWord(word(1, 450, 850, "could"), 1),
            SpeakerAwareCueBuilder.SpeakerWord(word(2, 900, 1300, "draw"), 1),
            SpeakerAwareCueBuilder.SpeakerWord(word(3, 1350, 1750, "fewer"), 1),
            SpeakerAwareCueBuilder.SpeakerWord(word(4, 1800, 2200, "hearts"), 1),
            SpeakerAwareCueBuilder.SpeakerWord(word(5, 2250, 2650, "and"), 1),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertTrue("fewer hearts must stay: ${cues.map { it.text }}",
            cues.any { it.text.contains("fewer hearts") })
    }

    @Test
    fun `pause cut does not split numeral from noun`() {
        // 真机残留瑕疵：I knew those two | Tubs of ice cream（pause 切点）
        val words = listOf(
            SpeakerAwareCueBuilder.SpeakerWord(word(0, 0, 400, "i"), 0),
            SpeakerAwareCueBuilder.SpeakerWord(word(1, 450, 850, "knew"), 0),
            SpeakerAwareCueBuilder.SpeakerWord(word(2, 900, 1300, "those"), 0),
            SpeakerAwareCueBuilder.SpeakerWord(word(3, 1350, 1750, "two"), 0),
            // 300ms 静音停顿 → pause 切点
            SpeakerAwareCueBuilder.SpeakerWord(word(4, 2050, 2450, "tubs"), 0),
            SpeakerAwareCueBuilder.SpeakerWord(word(5, 2500, 2900, "of"), 0),
            SpeakerAwareCueBuilder.SpeakerWord(word(6, 2950, 3350, "ice"), 0),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertTrue("two tubs must stay: ${cues.map { it.text }}",
            cues.any { it.text.contains("two tubs") })
    }

    @Test
    fun `moonshine boundary does not split numeral from noun`() {
        val words = listOf(
            SpeakerAwareCueBuilder.SpeakerWord(word(0, 0, 400, "those"), 0),
            SpeakerAwareCueBuilder.SpeakerWord(word(1, 450, 850, "two"), 0),
            // Moonshine segment 边界落在 two 和 tubs 之间 + 80ms gap
            SpeakerAwareCueBuilder.SpeakerWord(word(2, 930, 1330, "tubs"), 0),
        )
        val cues = SpeakerAwareCueBuilder.build(words, segmentBoundaries = listOf(900L))
        assertTrue("two tubs must survive Moonshine boundary: ${cues.map { it.text }}",
            cues.any { it.text.contains("two tubs") })
    }

    @Test
    fun `speaker change does not split numeral from noun`() {
        val words = listOf(
            SpeakerAwareCueBuilder.SpeakerWord(word(0, 0, 400, "two"), 0),
            SpeakerAwareCueBuilder.SpeakerWord(word(1, 450, 850, "tubs"), 1),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertTrue("two tubs must survive speaker change: ${cues.map { it.text }}",
            cues.any { it.text.contains("two tubs") })
    }

    @Test
    fun `phrase protection never exceeds fourteen words`() {
        // 连续 20 个词全是 opener+名词链接，不能超过 14 词不切
        val words = (0 until 20).map { i ->
            SpeakerAwareCueBuilder.SpeakerWord(
                word(i, i * 100L, i * 100L + 80L, if (i % 2 == 0) "two" else "tubs$i"),
                0,
            )
        }
        val cues = SpeakerAwareCueBuilder.build(words)
        assertTrue("no cue may exceed 14 words: ${cues.map { it.text.split(' ').size }}",
            cues.all { it.text.split(' ').size <= 14 })
    }

    @Test
    fun `all right response cuts before all`() {
        val words = listOf(
            SpeakerAwareCueBuilder.SpeakerWord(word(0, 100, 900, "privileges"), 0),
            SpeakerAwareCueBuilder.SpeakerWord(word(1, 1400, 1700, "all"), 1),
            SpeakerAwareCueBuilder.SpeakerWord(word(2, 1700, 1900, "right"), 1),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals(2, cues.size)
        assertEquals("privileges", cues[0].text)
        assertEquals("all right", cues[1].text)
    }
}
