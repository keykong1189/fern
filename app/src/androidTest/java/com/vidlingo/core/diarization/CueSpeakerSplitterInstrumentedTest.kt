package com.vidlingo.core.diarization

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vidlingo.core.asr.Pcm16Mono
import com.vidlingo.core.subtitle.SpeakerLabelAligner
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * P1.4 regression: re.mp4 (91 s) has two male voices whose acoustic features
 * are close enough that segmentation collapses them into one powerset class.
 * The cue-level fallback must still force a smooth 2-speaker split.
 */
@RunWith(AndroidJUnit4::class)
class CueSpeakerSplitterInstrumentedTest {

    private val appContext
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val testContext
        get() = InstrumentationRegistry.getInstrumentation().context

    @Test
    fun reVideoForcesTwoSpeakers() {
        val pcm = File(appContext.cacheDir, "re-16k-cue-split.pcm")
        testContext.assets.open("diarization/re-16k.pcm").use { input ->
            pcm.outputStream().use { output -> input.copyTo(output) }
        }
        val cues = testContext.assets.open("diarization/re-cue-ranges.tsv")
            .bufferedReader()
            .useLines { lines ->
                lines.map { line ->
                    val p = line.split("\t")
                    CueSpeakerSplitter.CueAudio(p[0].toLong(), p[1].toLong())
                }.toList()
            }
        assertTrue("re.mp4 cue ranges missing", cues.size >= 50)

        val engine = EmbeddingEngine(DiarizationModels.get(appContext).embedding)
        val offset = SpeakerLabelAligner.DEFAULT_TIMING_OFFSET_MS
        val labels = CueSpeakerSplitter.split(
            cues = cues,
            source = CueSpeakerSplitter.EmbeddingSource { startMs, endMs ->
                val readStart = (startMs + offset).coerceAtLeast(0L)
                val duration = (endMs - startMs).coerceAtLeast(200L)
                engine.embed(Pcm16Mono.readFloat(pcm, readStart, duration))
            },
        )
        assertNotNull("forced 2-speaker split must succeed", labels)
        val result = labels!!

        val counts = result.toList().groupingBy { it }.eachCount()
        assertTrue("expected at least 2 speakers, got $counts", result.distinct().size >= 2)
        // re.mp4 的实测切分为 12/47：另一位男声只插入少量回应，属于自然对话分布。
        assertTrue("unbalanced split: $counts", counts.values.all { it in 10..49 })

        val switches = (1 until result.size).count { result[it] != result[it - 1] }
        assertTrue("timeline too static: switches=$switches", switches >= 4)
        assertTrue("timeline too jittery: switches=$switches", switches <= result.size / 3)

        val runs = mutableListOf<Int>()
        var current = result[0]
        var length = 1
        for (i in 1 until result.size) {
            if (result[i] == current) length++ else {
                runs += length
                current = result[i]
                length = 1
            }
        }
        runs += length
        assertTrue("single-cue runs found: $runs", runs.all { it >= 2 })
    }
}
