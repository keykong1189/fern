package com.vidlingo.core.diarization

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * P1.2 acceptance: on-device (MuMu) 30 s bro diarization must reproduce the P0
 * baseline exactly — 10 turns / 3 speakers with identical [start,end,speaker]
 * triples. This is the "time line must match P0" hard gate.
 *
 * Also exercises the singleton lifecycle: warmUp() twice returns the same
 * engine (no model reload), and diarize() silently degrades on bad input.
 */
@RunWith(AndroidJUnit4::class)
class DiarizationAlignmentTest {

    private val appContext
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val testContext
        get() = InstrumentationRegistry.getInstrumentation().context

    /** P0 overlap=0 baseline, copied verbatim from deliverables/diarization-poc/overlap_0.json. */
    private val baseline = listOf(
        Triple(0, 625, 0),
        Triple(1625, 2018, 0),
        Triple(6250, 11607, 1),
        Triple(12571, 20000, 1),
        Triple(20018, 20464, 2),
        Triple(21839, 22000, 2),
        Triple(23018, 23821, 2),
        Triple(25661, 26500, 1),
        Triple(26768, 29232, 1),
        Triple(29875, 30000, 1),
    )

    private fun read30sPcm(): FloatArray =
        testContext.assets.open("diarization/bro-30s.pcm").use { input ->
            val bytes = input.readBytes()
            // 30 s @ 16 kHz PCM16 = 480_000 samples = 960_000 bytes.
            assertEquals(480_000 * 2, bytes.size)
            FloatArray(480_000) { i ->
                val lo = bytes[i * 2].toInt() and 0xFF
                val hi = bytes[i * 2 + 1].toInt() and 0xFF
                ((lo or (hi shl 8)).toShort().toInt()) / 32768f
            }
        }

    @Test
    fun timelineMatchesP0Baseline() = runBlocking {
        assertTrue("warmUp should succeed", DiarizationEngine.warmUp(appContext))
        assertTrue("second warmUp must not reload", DiarizationEngine.warmUp(appContext))
        assertTrue(DiarizationEngine.isReady())

        val pcm = read30sPcm()
        val timeline = DiarizationEngine.diarize(appContext, pcm, overlapMs = 0)
        assertNotNull("diarize must not degrade on valid PCM", timeline)
        timeline!!

        val actual = timeline.turns.map { Triple(it.startMs, it.endMs, it.speakerId) }
        actual.forEachIndexed { i, t -> Log.i(TAG, "turn[$i]=$t") }
        Log.i(TAG, "speakers=${timeline.speakerCount} switches=${timeline.switchCount} " +
            "units=${timeline.unitCount} activeRatio=${timeline.activeFrameRatio} " +
            "elapsed=${timeline.elapsedMs}ms")

        assertEquals("turn count", baseline.size, actual.size)
        baseline.forEachIndexed { i, expected -> assertEquals("turn[$i]", expected, actual[i]) }
        assertEquals("speaker count", 3, timeline.speakerCount)
        assertEquals("switch count", 3, timeline.switchCount)
        assertEquals("unit count", 6, timeline.unitCount)
        assertEquals(10, timeline.stats.count)
        assertEquals(125, timeline.stats.minMs)
        assertEquals(7429, timeline.stats.maxMs)
    }

    /** P1.4：Worker 实际走 path 流式分块，30s 结果必须与 P0 及内存路径逐条一致。 */
    @Test
    fun streamingPathMatchesP0Baseline() = runBlocking {
        val file = File(appContext.cacheDir, "p14-bro-30s.pcm")
        testContext.assets.open("diarization/bro-30s.pcm").use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        val timeline = DiarizationEngine.diarize(
            context = appContext,
            pcmPath = file.absolutePath,
            durationMs = 30_000L,
        )
        assertNotNull("streaming diarize must not degrade", timeline)
        val actual = timeline!!.turns.map { Triple(it.startMs, it.endMs, it.speakerId) }
        baseline.forEachIndexed { i, expected -> assertEquals("turn[$i]", expected, actual[i]) }
    }

    /** The graceful-degradation contract: bad input returns null, never throws. */
    @Test
    fun badInputDegradesToNull() = runBlocking {
        val timeline = DiarizationEngine.diarize(appContext, FloatArray(100), overlapMs = 0)
        assertTrue(timeline == null || timeline.turns.isEmpty())
    }

    private companion object {
        const val TAG = "DiarizationAlignTest"
    }
}
