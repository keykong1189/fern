package com.vidlingo.feature.asr

import com.vidlingo.core.diarization.SpeakerTimeline
import com.vidlingo.core.diarization.TimelineStitcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class WordSpeakerAssignerTest {

    private fun emb(kind: Int): FloatArray {
        val v = FloatArray(8) { i -> if (kind == 0) 1f else -1f }
        v[kind] = 2f
        return v
    }

    private fun words(count: Int): List<AlignedWord> =
        (0 until count).map { AlignedWord(it * 1000L, it * 1000L + 900L, "w$it") }

    @Test
    fun `word with different embedding flips despite prior timeline region`() {
        val ws = words(6)
        val embeddings = listOf(emb(0), emb(0), emb(0), emb(0), emb(0), emb(1))
        // 大区时间线只有一个 speaker 0，覆盖整段；"what" 虽落在大区内但声纹不同。
        val timeline = SpeakerTimeline(
            turns = listOf(TimelineStitcher.Turn(0, 7000, 0)),
            speakerCount = 1,
            frameCount = 0,
            activeFrameRatio = 1.0,
            elapsedMs = 0,
            stats = TimelineStitcher.lengthStats(emptyList()),
            switchCount = 0,
            unitCount = 0,
        )
        val labels = WordSpeakerAssigner.assign(ws, timeline, embeddings)
        assertNotNull(labels)
        assertEquals(1, labels!![5])
        assertEquals(0, labels[4])
    }

    @Test
    fun `no timeline and no embeddings is rejected`() {
        assertEquals(null, WordSpeakerAssigner.assign(words(4), null, null))
    }
}
