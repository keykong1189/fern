package com.vidlingo.feature.asr

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.vidlingo.core.database.MediaItem
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

/**
 * P1.3 MuMu 端到端：真 Worker（Diarization → Moonshine → 翻译 → Aligner → 落库）。
 *
 * Debug-only 输入 [AsrSubtitleWorker.KEY_PCM_PATH_OVERRIDE] 让 Worker 直接吃
 * 30s bro PCM，绕开 MediaExtractor，但后续所有步骤与生产完全一致。
 */
@RunWith(AndroidJUnit4::class)
class AsrDiarizationWorkerE2eTest {

    private val appContext get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val testContext get() = InstrumentationRegistry.getInstrumentation().context

    private fun entryPoint(): AsrSubtitleWorker.AsrEntryPoint =
        EntryPointAccessors.fromApplication(appContext, AsrSubtitleWorker.AsrEntryPoint::class.java)

    private fun copyPcm(): File {
        val file = File(appContext.cacheDir, "p13-bro-30s.pcm")
        if (!file.exists()) {
            testContext.assets.open("diarization/bro-30s.pcm").use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
        }
        assertEquals(960_000L, file.length())
        return file
    }

    private suspend fun runWorker(forceDiarizationFailure: Boolean): Data {
        val file = copyPcm()
        val mediaId = "p13-e2e-${UUID.randomUUID()}"
        val ep = entryPoint()
        ep.mediaDao().upsert(
            MediaItem(
                id = mediaId,
                uri = "content://p13-e2e/test",
                displayName = "bro-30s",
                durationMs = 30_000L,
            ),
        )
        val name = "p13_e2e_${UUID.randomUUID()}"
        val request = OneTimeWorkRequestBuilder<AsrSubtitleWorker>()
            .setInputData(
                Data.Builder()
                    .putString(AsrSubtitleWorker.KEY_MEDIA_ID, mediaId)
                    .putString(AsrSubtitleWorker.KEY_PCM_PATH_OVERRIDE, file.absolutePath)
                    .putLong(AsrSubtitleWorker.KEY_PCM_DURATION_OVERRIDE_MS, 30_000L)
                    .putBoolean(
                        AsrSubtitleWorker.KEY_FORCE_DIARIZATION_FAILURE,
                        forceDiarizationFailure,
                    )
                    .build(),
            )
            .build()
        val manager = WorkManager.getInstance(appContext)
        manager.enqueueUniqueWork(name, androidx.work.ExistingWorkPolicy.KEEP, request)
        val info = awaitFinished(manager, name)
        assertEquals("Worker state", WorkInfo.State.SUCCEEDED, info.state)
        val out = info.outputData

        val cues = ep.cueDao().getForMedia(mediaId)
        Log.i(
            TAG,
            "forceFailure=$forceDiarizationFailure cues=${cues.size} " +
                "labeled=${out.getInt(AsrSubtitleWorker.KEY_LABELED_COUNT, -1)} " +
                "ranges=${cues.take(24).joinToString(" ") { "[${it.startMs},${it.endMs},S${(it.speakerId ?: -1) + 1}]" }}",
        )
        assertTrue("Worker must write cues", cues.isNotEmpty())

        ep.cueDao().deleteForMedia(mediaId)
        ep.mediaDao().delete(mediaId)
        return out
    }

    private suspend fun awaitFinished(manager: WorkManager, name: String): WorkInfo {
        repeat(1_200) { // 10 min @ 500 ms
            val info = manager.getWorkInfosForUniqueWork(name).get().firstOrNull()
            if (info?.state?.isFinished == true) return info
            delay(500L)
        }
        throw AssertionError("Worker timeout: $name")
    }

    @Test
    fun serialWorkerWritesSpeakerLabelsAndSurvivesRepeatedRuns() = runBlocking {
        val first = runWorker(forceDiarizationFailure = false)
        val second = runWorker(forceDiarizationFailure = false)
        assertTrue("first run should label cues", first.getInt(AsrSubtitleWorker.KEY_LABELED_COUNT, 0) > 0)
        assertTrue("second run should label cues", second.getInt(AsrSubtitleWorker.KEY_LABELED_COUNT, 0) > 0)
    }

    @Test
    fun diarizationFailureStillWritesUnlabeledCues() = runBlocking {
        val out = runWorker(forceDiarizationFailure = true)
        assertEquals(0, out.getInt(AsrSubtitleWorker.KEY_LABELED_COUNT, -1))
    }

    private companion object {
        const val TAG = "P13WorkerE2E"
    }
}
