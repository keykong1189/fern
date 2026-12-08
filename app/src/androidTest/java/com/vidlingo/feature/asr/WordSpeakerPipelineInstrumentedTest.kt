package com.vidlingo.feature.asr

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vidlingo.core.asr.MoonshineTranscriber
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
        // 不使用 TXT 先验：真实 Moonshine 原始 segment 作为断句候选。
        val transcriber = MoonshineTranscriber(appContext)
        transcriber.load()
        assertTrue("Moonshine model not loaded", transcriber.isLoaded())
        val moonshine = transcriber.transcribePcmFile(pcm.absolutePath)
        transcriber.close()
        val segments = moonshine.segments.map { AsrSegment(it.startMs, it.endMs, it.text) }
        assertTrue(
            "Moonshine segments missing: count=${segments.size}, text=${moonshine.text.take(120)}",
            segments.size >= 20,
        )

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
            words = fa.words.mapIndexed { i, w -> SpeakerAwareCueBuilder.SpeakerWord(w, wordLabels!![i]) },
            segmentBoundaries = segments.map { it.startMs },
        ).let { cues ->
            val vectors = cues.map { embed(it.startMs, it.endMs) }
            CueSpeakerReassigner.reassign(cues, vectors, centroids)
        }
        assertTrue("too few cues: ${built.size}", built.size >= 25)
        val interjection = built.any {
            it.text.equals("what", ignoreCase = true) && it.startMs in 55_000L..60_000L
        }
        assertTrue("late 'what' interjection was not split into its own cue", interjection)
        val response = built.any { it.text.equals("all right", ignoreCase = true) }
        assertTrue("'all right' response was not split", response)
        assertTrue("all cues must carry speaker id", built.all { it.speakerId != null })
    }
}
