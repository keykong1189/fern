package com.vidlingo.core.diarization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakerClustererTest {

    private fun unit(startMs: Int, vararg values: Float): SpeakerClusterer.Unit {
        val v = floatArrayOf(*values)
        val n = kotlin.math.sqrt(v.sumOf { (it * it).toDouble() }).toFloat()
        for (i in v.indices) v[i] /= n
        return SpeakerClusterer.Unit(startMs, startMs + 5_000, v)
    }

    @Test
    fun `local windows keep the same speaker id across window boundaries`() {
        val clusters = listOf(
            floatArrayOf(1f, 0f, 0f),
            floatArrayOf(0f, 1f, 0f),
        )
        val units = (0 until 3).flatMap { w ->
            clusters.flatMap { c ->
                (0 until 20).map { i ->
                    unit(
                        (w * 900_000 + i * 5_000),
                        c[0] + (i % 3) * 0.01f,
                        c[1] + (i % 2) * 0.01f,
                        c[2],
                    )
                }
            }
        }
        val labels = SpeakerClusterer().clusterLocal(
            units,
            windowMs = 900_000L,
            maxPerWindow = 3,
            mapThreshold = 0.60f,
        )
        assertEquals(2, labels.distinct().size)
        assertTrue("no unmapped unit allowed", labels.all { it >= 0 })
        // Each window's first unit is speaker A, second is speaker B.
        for (w in 0 until 3) {
            val a = labels[w * 40]
            val b = labels[w * 40 + 20]
            assertTrue(a != b)
            assertEquals(a, labels[40])
            assertEquals(b, labels[60])
        }
    }

    @Test
    fun `local window caps minor speakers`() {
        val basis = arrayOf(
            floatArrayOf(1f, 0f, 0f, 0f),
            floatArrayOf(0f, 1f, 0f, 0f),
            floatArrayOf(0f, 0f, 1f, 0f),
            floatArrayOf(0f, 0f, 0f, 1f),
        )
        val units = (0 until 4).flatMap { c ->
            (0 until 12).map { i -> unit(i * 5_000, *basis[c]) }
        }
        val labels = SpeakerClusterer().clusterLocal(units, windowMs = 900_000L, maxPerWindow = 3)
        assertTrue("at most 3 speakers per window", labels.distinct().size <= 3)
        assertTrue(labels.all { it >= 0 })
    }

    @Test
    fun `short clip still uses global clustering`() {
        val units = listOf(
            unit(0, 1f, 0f),
            unit(5_000, 1f, 0f),
            unit(10_000, 0f, 1f),
        )
        val labels = SpeakerClusterer().cluster(units)
        assertEquals(2, labels.distinct().size)
        assertEquals(0, labels[0])
        assertEquals(0, labels[1])
        assertEquals(1, labels[2])
    }
}
