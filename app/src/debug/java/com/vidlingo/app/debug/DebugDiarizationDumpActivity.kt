package com.vidlingo.app.debug

import android.app.Activity
import android.os.Bundle
import android.util.Log
import com.vidlingo.core.diarization.DiarizationModels
import com.vidlingo.core.diarization.DiarizationPipeline
import com.vidlingo.core.diarization.EmbeddingEngine
import com.vidlingo.core.diarization.SegmentationEngine
import com.vidlingo.core.diarization.SpeakerClusterer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.BufferedWriter
import java.io.DataOutputStream
import java.io.File

/**
 * Debug-only: export per-5s embeddings + frame classes + cluster ids for
 * offline clustering/coverage sweeps. Runs in a foreground Activity because
 * MIUI kills long background BroadcastReceivers as ANR.
 */
class DebugDiarizationDumpActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val pcmName = intent.getStringExtra("pcm_name")
                    ?: "vidlingo_asr_pcm/d7e81e27c3cc56bf0c1ef1a55fd317e9.raw"
                val pcm = File(cacheDir, pcmName)
                val startMs = intent.getLongExtra("start_ms", 0L)
                val durationMs = intent.getLongExtra("duration_ms", 5_860_586L)
                val models = DiarizationModels.get(this@DebugDiarizationDumpActivity)
                val outRoot = File(getExternalFilesDir(null), "diar-dump")
                outRoot.mkdirs()
                val pipe = DiarizationPipeline(
                    segmentation = SegmentationEngine(models.segmentation),
                    embedding = EmbeddingEngine(models.embedding),
                    clusterer = SpeakerClusterer(),
                    onArtifacts = { a ->
                        BufferedWriter(File(outRoot, "units.tsv").writer()).use { w ->
                            a.units.forEachIndexed { i, u ->
                                w.write("${i}\t${u.startMs}\t${u.endMs}\t${a.globalIds[i]}\t${a.unitLocal[i]}\t")
                                w.write(u.embedding.joinToString(","))
                                w.newLine()
                            }
                        }
                        DataOutputStream(File(outRoot, "frames.bin").outputStream()).use { w ->
                            a.frameClasses.forEach { w.writeInt(it) }
                        }
                        DataOutputStream(File(outRoot, "frame-block.bin").outputStream()).use { w ->
                            a.frameBlock.forEach { w.writeInt(it) }
                        }
                        File(outRoot, "meta.txt").writeText(
                            "durationMs=${a.durationMs}\nstartMs=$startMs\n" +
                                "frameMs=${a.frameMs}\nframes=${a.frameClasses.size}\n" +
                                "units=${a.units.size}\nspeakers=${(a.globalIds.maxOrNull() ?: -1) + 1}\n",
                        )
                        Log.i(TAG, "dump ready units=${a.units.size} frames=${a.frameClasses.size}")
                    },
                )
                val result = pipe.runFromFile(pcm, startMs, durationMs)
                File(outRoot, "timeline.tsv").bufferedWriter().use { w ->
                    result.timeline.forEach { t ->
                        w.write("${t.startMs}\t${t.endMs}\t${t.speakerId + 1}")
                        w.newLine()
                    }
                }
                File(outRoot, "perf.txt").writeText(result.timings.toString())
                Log.i(TAG, "DONE timeline=${result.timeline.size}")
            } catch (t: Throwable) {
                Log.e(TAG, "dump failed", t)
            } finally {
                runOnUiThread { finish() }
            }
        }
    }

    companion object {
        private const val TAG = "DiarizationDump"
    }
}
