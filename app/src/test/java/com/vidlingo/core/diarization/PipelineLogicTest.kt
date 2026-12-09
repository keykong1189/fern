package com.vidlingo.core.diarization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PipelineLogicTest {

    @Test
    fun `clusterer merges identical embeddings into one speaker`() {
        val clusterer = SpeakerClusterer()
        val v = FloatArray(256) { if (it % 2 == 0) 0.05f else -0.05f }
        val units = (0 until 6).map { SpeakerClusterer.Unit(it * 1000, it * 1000 + 500, v.copyOf()) }
        val ids = clusterer.cluster(units)
        assertEquals(1, ids.distinct().size)
    }

    @Test
    fun `clusterer separates far-apart embeddings`() {
        val clusterer = SpeakerClusterer()
        val a = FloatArray(256) { if (it < 128) 1f else 0f }
        val b = FloatArray(256) { if (it >= 128) 1f else 0f }
        val units = listOf(
            SpeakerClusterer.Unit(0, 500, a.copyOf()),
            SpeakerClusterer.Unit(500, 1000, a.copyOf()),
            SpeakerClusterer.Unit(1000, 1500, b.copyOf()),
            SpeakerClusterer.Unit(1500, 2000, b.copyOf()),
        )
        val ids = clusterer.cluster(units)
        assertEquals(2, ids.distinct().size)
        assertEquals(ids[0], ids[1])
        assertEquals(ids[2], ids[3])
    }

    @Test
    fun `stitcher merges consecutive same speaker frames and drops silence`() {
        val classes: Array<Int> = Array(100) { 1 } // all s1 solo
        val globals = IntArray(100) { 0 }
        for (i in 40..59) globals[i] = 1 // speaker switch for 20 frames
        for (i in 80..84) classes[i] = 0 // brief silence
        val turns = TimelineStitcher.stitch(classes, globals, frameMs = 20f, minTurnMs = 0)
        assertTrue(turns.size >= 3)
        assertTrue(turns.any { it.speakerId == 0 && it.endMs - it.startMs >= 600 })
        assertTrue(turns.any { it.speakerId == 1 })
    }

    @Test
    fun `length stats computes mean median min max`() {
        val turns = listOf(
            TimelineStitcher.Turn(0, 1000, 0),
            TimelineStitcher.Turn(1000, 2000, 1),
            TimelineStitcher.Turn(2000, 5000, 0),
            TimelineStitcher.Turn(5000, 5200, 1),
        )
        val s = TimelineStitcher.lengthStats(turns)
        assertEquals(4, s.count)
        assertEquals(1300.0, s.meanMs, 1e-6)
        assertEquals(1000.0, s.medianMs, 1e-6)
        assertEquals(200, s.minMs)
        assertEquals(3000, s.maxMs)
        assertEquals(1, s.under500ms)
        assertEquals(1, s.under1000ms)
        assertEquals(3, s.under2000ms)
        assertEquals(0, s.over5000ms)
    }

    @Test
    fun `powerset class 4 maps to two local speakers`() {
        assertEquals(setOf(0, 1), SegmentationEngine.POWERSET[4])
        assertEquals(setOf(1, 2), SegmentationEngine.POWERSET[6])
        assertEquals(emptySet<Int>(), SegmentationEngine.POWERSET[0])
    }
}
