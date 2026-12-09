package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Test

/** 词级 cue 合并是纯逻辑，必须可独立回归；native 对齐失败时原字幕不能被改写。 */
class MoonshineWordAlignerTest {
    @Test
    fun `tokenize keeps apostrophes and drops punctuation`(): Unit {
        assertEquals(
            listOf("I", "can't", "wait", "today"),
            ForcedCueBuilder.tokenize("I can't wait, today!"),
        )
    }

    @Test
    fun `group uses word boundaries for cue edges`(): Unit {
        val words = listOf(
            AlignedWord(1_000L, 1_200L, "I"),
            AlignedWord(1_220L, 1_500L, "can't"),
            AlignedWord(1_520L, 1_900L, "wait"),
            AlignedWord(1_920L, 2_100L, "for"),
            AlignedWord(2_120L, 2_600L, "you"),
            AlignedWord(2_620L, 3_000L, "today"),
        )
        val cues = ForcedCueBuilder.group(words, wordsPerCue = 5)
        assertEquals(2, cues.size)
        assertEquals(AsrSegment(1_000L, 2_600L, "I can't wait for you"), cues[0])
        assertEquals(AsrSegment(2_620L, 3_000L, "today"), cues[1])
    }

    @Test
    fun `group guarantees non-empty cue duration`(): Unit {
        val cues = ForcedCueBuilder.group(listOf(AlignedWord(5_000L, 5_000L, "hi")), 5)
        assertEquals(1, cues.size)
        assertEquals(5_001L, cues[0].endMs)
    }

    @Test
    fun `fallback keeps original segments without alignment`(): Unit {
        val original = listOf(
            AsrSegment(0L, 1_000L, "hello world"),
            AsrSegment(1_000L, 2_000L, "no words here"),
        )
        val result = ForcedCueBuilder.withFallback(
            original,
            mapOf(
                0 to listOf(
                    AlignedWord(100L, 300L, "hello"),
                    AlignedWord(320L, 600L, "world"),
                ),
            ),
            wordsPerCue = 5,
        )
        assertEquals(2, result.size)
        assertEquals(AsrSegment(100L, 600L, "hello world"), result[0])
        assertEquals(original[1], result[1])
    }

    @Test(expected = IllegalArgumentException::class)
    fun `invalid words per cue is rejected`(): Unit {
        ForcedCueBuilder.group(listOf(AlignedWord(0L, 1L, "a")), 0)
    }
}
