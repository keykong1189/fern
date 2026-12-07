package com.vidlingo.feature.asr

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vidlingo.core.asr.Pcm16Mono
import com.vidlingo.core.diarization.CueSpeakerSplitter
import com.vidlingo.core.diarization.DiarizationModels
import com.vidlingo.core.diarization.EmbeddingEngine
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** P1.5 acceptance: re.mp4 interjection "what" must become its own cue. */
@RunWith(AndroidJUnit4::class)
class WordSpeakerPipelineInstrumentedTest {

    private val appContext
        get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val testContext
        get() = InstrumentationRegistry.getInstrumentation().context

    @Test
    fun reVideoSplitsInterjectionIntoOwnCue() {
        val pcm = File(appContext.cacheDir, "re-16k-word-pipeline.pcm")
        testContext.assets.open("diarization/re-16k.pcm").use { input ->
            pcm.outputStream().use { input.copyTo(it) }
        }
        val segments = testContext.assets.open("diarization/re-cue-ranges.tsv")
            .bufferedReader().useLines { lines ->
                lines.map { line ->
                    val p = line.split("\t")
                    AsrSegment(p[0].toLong(), p[1].toLong(), p[2])
                }.toList()
            }

        val aligner = MoonshineWordAligner(appContext)
        aligner.load()
        val fa = aligner.align(segments, pcm.absolutePath, shouldContinue = { true })
        aligner.close()
        assertTrue("FA words missing", fa.words.size > 100)

        val engine = EmbeddingEngine(DiarizationModels.get(appContext).embedding)
        fun embed(s: Long, e: Long): FloatArray {
            val start = (s - 100L).coerceAtLeast(0L)
            val duration = (e - s + 200L).coerceAtLeast(200L)
            return engine.embed(Pcm16Mono.readFloat(pcm, start, duration))
        }
        val cueVectors = fa.segments.map { embed(it.startMs, it.endMs) }
        var idx = 0
        val cueLabels = CueSpeakerSplitter.split(
            cues = fa.segments.map { CueSpeakerSplitter.CueAudio(it.startMs, it.endMs) },
            source = CueSpeakerSplitter.EmbeddingSource { _, _ -> cueVectors[idx++] },
        )
        assertNotNull("cue split failed", cueLabels)
        val labels = cueLabels!!
        val centroids = (0 until 2).map { j ->
            val members = cueVectors.filterIndexed { i, _ -> labels[i] == j }
            val sum = FloatArray(members[0].size) { v -> members.sumOf { it[v].toDouble() }.toFloat() }
            val norm = kotlin.math.sqrt(sum.sumOf { (it * it).toDouble() }).toFloat()
            if (norm > 1e-8f) sum.map { it / norm }.toFloatArray() else sum
        }
        val wordEmbeddings = fa.words.map { embed(it.startMs, it.endMs) }
        val wordLabels = WordSpeakerAssigner.assign(
            words = fa.words,
            timeline = null,
            embeddings = wordEmbeddings,
            centroids = centroids,
        )
        assertNotNull("word speaker assignment failed", wordLabels)
        val built = SpeakerAwareCueBuilder.build(
            fa.words.mapIndexed { i, w -> SpeakerAwareCueBuilder.SpeakerWord(w, wordLabels!![i]) },
        )
        assertTrue("too few cues: ${built.size}", built.size >= 35)
        val interjection = built.any { it.text.equals("what", ignoreCase = true) && it.startMs in 55_000L..60_000L }
        assertTrue("late 'what' interjection was not split into its own cue", interjection)
        assertTrue("all cues must carry speaker id", built.all { it.speakerId != null })
    }
}
