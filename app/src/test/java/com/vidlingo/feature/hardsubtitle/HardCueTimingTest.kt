package com.vidlingo.feature.hardsubtitle

import com.vidlingo.core.model.NormalizedBox
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class HardCueTimingTest {
    private val box = NormalizedBox(0f, 0f, 1f, 1f)

    @Test
    fun `blank to text transition is narrowed by midpoint probes`() = runBlocking {
        val coarse = listOf(
            OcrSample(0L, "", box),
            OcrSample(1_000L, "hello", box),
        )
        val probed = mutableListOf<Long>()
        val refined = HardCueTiming.refine(coarse, 1_000L, { time ->
            probed += time
            OcrSample(time, if (time >= 750L) "hello" else "", box)
        })

        assertEquals(listOf(500L, 750L), probed)
        assertEquals(listOf(0L, 500L, 750L, 1_000L), refined.map { it.timeMs })
        assertEquals(listOf("", "", "hello", "hello"), refined.map { it.text })
    }

    @Test
    fun `different subtitle lines are narrowed to quarter second resolution`() = runBlocking {
        val coarse = listOf(
            OcrSample(0L, "first line", box),
            OcrSample(1_000L, "second line", box),
        )
        val refined = HardCueTiming.refine(coarse, 1_000L, { time ->
            OcrSample(time, if (time >= 750L) "second line" else "first line", box)
        })

        assertEquals(listOf(0L, 500L, 750L, 1_000L), refined.map { it.timeMs })
        assertEquals(listOf("first line", "first line", "second line", "second line"), refined.map { it.text })
    }

    @Test
    fun `same subtitle is not probed`() = runBlocking {
        val coarse = listOf(
            OcrSample(0L, "same", box),
            OcrSample(1_000L, "SAME", box),
        )
        var probes = 0
        val refined = HardCueTiming.refine(coarse, 1_000L, { time ->
            probes++
            OcrSample(time, "same", box)
        })

        assertEquals(0, probes)
        assertEquals(2, refined.size)
    }

    @Test
    fun `candidate probes cover every possible refine midpoint`() {
        val coarse = listOf(
            OcrSample(0L, "", box),
            OcrSample(1_000L, "hello", box),
            OcrSample(2_000L, "hello", box),
        )
        assertEquals(
            listOf(250L, 500L, 750L),
            HardCueTiming.candidateProbeTimes(coarse, 1_000L),
        )
    }

    @Test
    fun `candidate probes skip same-text intervals`() {
        val coarse = listOf(
            OcrSample(0L, "hello", box),
            OcrSample(1_000L, "HELLO", box),
        )
        assertEquals(emptyList<Long>(), HardCueTiming.candidateProbeTimes(coarse, 1_000L))
    }

    @Test
    fun `probe depth is bounded for long sampling steps`() = runBlocking {
        val coarse = listOf(
            OcrSample(0L, "", box),
            OcrSample(4_000L, "hello", box),
        )
        val probed = mutableListOf<Long>()
        HardCueTiming.refine(
            coarse,
            4_000L,
            { time ->
                probed += time
                OcrSample(time, if (time >= 2_000L) "hello" else "", box)
            },
            maxDepth = 1,
        )

        assertEquals(listOf(2_000L), probed)
    }
}
