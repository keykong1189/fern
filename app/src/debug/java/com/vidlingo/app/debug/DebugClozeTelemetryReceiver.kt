package com.vidlingo.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.vidlingo.core.crash.CrashLogStore
import com.vidlingo.core.database.CardState
import com.vidlingo.core.database.CueDao
import com.vidlingo.core.database.ReviewCardDao
import com.vidlingo.core.mastery.UserMasteryProvider
import com.vidlingo.feature.cloze.ClozeGenerator
import com.vidlingo.feature.cloze.ClozeMode
import com.vidlingo.feature.cloze.ClozeObservation
import com.vidlingo.feature.cloze.ClozeTelemetry
import com.vidlingo.feature.cloze.ClozeWeightCalibrator
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/** Debug-only: export locally collected cloze observations and calibration result. */
class DebugClozeTelemetryReceiver : BroadcastReceiver() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface DebugEntryPoint {
        fun cueDao(): CueDao
        fun reviewCardDao(): ReviewCardDao
        fun userMasteryProvider(): UserMasteryProvider
    }

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        if (intent.getBooleanExtra(EXTRA_CLEAR, false)) {
            ClozeTelemetry.clear()
            CrashLogStore.appendDiagnostic(app, TAG, "telemetry cleared")
            return
        }

        if (intent.getBooleanExtra(EXTRA_RECOMPUTE, false)) {
            val ep = EntryPointAccessors.fromApplication(app, DebugEntryPoint::class.java)
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching {
                    val file = File(File(app.filesDir, "crash-logs"), "diag-cloze.txt")
                    val labels = file.readLines().drop(1).mapNotNull { ClozeObservation.fromCsv(it) }
                    val recomputed = labels.map { observation ->
                        observation.copy(userGap = ep.userMasteryProvider().gap(observation.word))
                    }
                    export(app, recomputed, "recomputed_gap labels=${labels.size}")
                }.onFailure { t ->
                    CrashLogStore.appendDiagnostic(app, TAG, "recompute failed: ${t.javaClass.simpleName}: ${t.message}")
                }
            }
            return
        }

        val fromDb = intent.getBooleanExtra(EXTRA_FROM_DB, false)
        if (!fromDb) {
            export(app, ClozeTelemetry.snapshot(), "memory")
            return
        }

        val ep = EntryPointAccessors.fromApplication(app, DebugEntryPoint::class.java)
        val maxSentences = intent.getIntExtra(EXTRA_MAX_SENTENCES, 400)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                val cues = ep.cueDao().all().filter { it.en.isNotBlank() }.take(maxSentences)
                val cards = ep.reviewCardDao().all()
                // lapses 只由挖空揭示写入；LEARNING 也表示用户尚未掌握该词。
                val failedWords = cards
                    .filter { it.lapses > 0 || it.state == CardState.LEARNING }
                    .map { it.front.lowercase() }
                    .toSet()
                ClozeTelemetry.clear()
                cues.forEach { cue ->
                    ClozeGenerator.generate(cue.en, emptyList(), ep.userMasteryProvider(), ClozeMode.CONTENT)
                }
                val observations = ClozeTelemetry.snapshot().map { observation ->
                    observation.copy(revealed = observation.word in failedWords)
                }
                export(
                    app,
                    observations,
                    "db cues=${cues.size} cards=${cards.size} failedWords=${failedWords.size}",
                )
            }.onFailure { t ->
                CrashLogStore.appendDiagnostic(app, TAG, "db export failed: ${t.javaClass.simpleName}: ${t.message}")
            }
        }
    }

    private fun export(context: Context, observations: List<ClozeObservation>, source: String) {
        val result = ClozeWeightCalibrator.calibrate(observations)
        val dir = File(context.filesDir, "crash-logs").apply { mkdirs() }
        File(dir, "diag-cloze.txt").writeText(buildString {
            append("word,difficulty,userGap,posWeight,predictability,revealed\n")
            observations.forEach { append(it.toCsvLine()).append('\n') }
        })
        CrashLogStore.appendDiagnostic(
            context,
            TAG,
            "source=$source exported=${observations.size} positives=${observations.count { it.revealed }} " +
                "recommended=${result.weight} auc=${result.auc} defaultAuc=${result.defaultAuc} " +
                "keptDefault=${result.keptDefault}",
        )
    }

    companion object {
        const val ACTION = "com.vidlingo.app.DEBUG_CLOZE_TELEMETRY"
        const val EXTRA_CLEAR = "clear"
        const val EXTRA_FROM_DB = "from_db"
        const val EXTRA_RECOMPUTE = "recompute"
        const val EXTRA_MAX_SENTENCES = "max_sentences"
        private const val TAG = "ClozeCalib"
    }
}
