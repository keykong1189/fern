package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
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
            SpeakerAwareCueBuilder.SpeakerWord(word(0, 100, 900, "a"), 0),
            SpeakerAwareCueBuilder.SpeakerWord(word(1, 1500, 2000, "b"), 0),
        )
        assertEquals(2, SpeakerAwareCueBuilder.build(words).size)
    }

    @Test
    fun `long run cuts near preposition`() {
        val words = (0 until 10).map { i ->
            SpeakerAwareCueBuilder.SpeakerWord(
                word(i, i * 500L, i * 500L + 400L, if (i == 6) "with" else "w$i"),
                0,
            )
        }
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals(2, cues.size)
        assertEquals(6, cues[0].text.split(' ').size)
        assertEquals("with", cues[1].text.split(' ').first())
    }
}
