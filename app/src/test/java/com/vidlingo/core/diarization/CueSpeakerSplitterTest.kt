package com.vidlingo.core.diarization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class CueSpeakerSplitterTest {

    private fun embedding(kind: Int, index: Int): FloatArray {
        val angle = if (kind == 0) 0.2f else 1.4f
        return FloatArray(32) { i ->
            val wobble = 0.03f * sin((index + 1) * (i + 1) * 0.37f)
            (cos(angle) + wobble).toFloat()
        }.also { v ->
            v[1] = (sin(angle) + 0.03f * cos(index * 0.53f)).toFloat()
        }
    }

    private fun cues(count: Int): List<CueSpeakerSplitter.CueAudio> =
        (0 until count).map { CueSpeakerSplitter.CueAudio(it * 5_000L, it * 5_000L + 2_000L) }

    @Test
    fun `forced split separates two alternating speakers`() {
        val truth = (0 until 24).map { (it / 3) % 2 }
        var idx = 0
        val dynamic = CueSpeakerSplitter.EmbeddingSource { _, _ -> embedding(truth[idx++], idx - 1) }
        val labels = CueSpeakerSplitter.split(cues(24), dynamic)
        assertNotNull(labels)
        val remap = if (labels!![0] == truth[0]) listOf(0, 1) else listOf(1, 0)
        val mapped = labels.map { remap[it] }
        assertEquals(truth, mapped)
        assertEquals(2, labels.distinct().size)
    }

    @Test
    fun `short runs are merged into neighbouring speaker`() {
        val truth = (0 until 18).map { (it / 3) % 2 }.toMutableList()
        truth[9] = 1 - truth[9] // 单个 cue 的错误标签
        var idx = 0
        val source = CueSpeakerSplitter.EmbeddingSource { _, _ -> embedding(truth[idx++], idx - 1) }
        val labels = CueSpeakerSplitter.split(cues(18), source)
        assertNotNull(labels)
        val runs = mutableListOf<Int>()
        var current = labels!![0]
        var len = 1
        for (i in 1 until labels.size) {
            if (labels[i] == current) len++ else {
                runs += len
                current = labels[i]
                len = 1
            }
        }
        runs += len
        assertTrue("no single-cue run expected, got $runs", runs.all { it >= 2 })
    }

    @Test
    fun `identical embeddings do not produce a fake split`() {
        val source = CueSpeakerSplitter.EmbeddingSource { _, _ -> FloatArray(32) { 1f } }
        assertNull(CueSpeakerSplitter.split(cues(10), source))
    }

    @Test
    fun `too few cues are rejected`() {
        val source = CueSpeakerSplitter.EmbeddingSource { _, _ -> embedding(0, 0) }
        assertNull(CueSpeakerSplitter.split(cues(3), source))
    }
}
