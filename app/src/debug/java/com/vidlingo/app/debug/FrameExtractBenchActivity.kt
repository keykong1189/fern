package com.vidlingo.app.debug

import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.vidlingo.core.media.BatchFrameExtractor
import com.vidlingo.core.media.FrameExtractor
import com.vidlingo.feature.hardsubtitle.FrameSignaturePolicy
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import javax.inject.Inject

/** 仅 debug：顺序解码 vs MMR OPTION_CLOSEST 抽帧对照。 */
@AndroidEntryPoint
class FrameExtractBenchActivity : ComponentActivity() {
    @Inject lateinit var batchExtractor: BatchFrameExtractor
    @Inject lateinit var frameExtractor: FrameExtractor

    private val status = mutableStateOf("准备中")

    private fun status(text: String) {
        status.value = text
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Column(Modifier.padding(16.dp)) {
                    Text("Frame Extract Bench", style = MaterialTheme.typography.titleLarge)
                    Text(status.value, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        val uri = intent.getStringExtra("uri") ?: return
        val durationMs = intent.getLongExtra("duration_ms", 0L)
        val stepMs = intent.getLongExtra("step_ms", 500L)
        val saveEvery = intent.getIntExtra("save_every", 0)

        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                val times = (0L until durationMs step stepMs).toList()
                status("顺序解码 ${times.size} 帧…")
                val seqSigs = mutableMapOf<Long, Long>()
                val seqStart = System.currentTimeMillis()
                val seqCount = batchExtractor.extractFrames(uri, times) { time, bitmap ->
                    seqSigs[time] = signature(bitmap)
                    if (saveEvery > 0 && time % (saveEvery * stepMs) == 0L) save(bitmap, "seq-$time.png")
                }
                val seqMs = System.currentTimeMillis() - seqStart

                status("MMR 抽帧 ${times.size} 帧…")
                val mmrSigs = mutableMapOf<Long, Long>()
                val mmrStart = System.currentTimeMillis()
                times.forEach { time ->
                    val bitmap = frameExtractor.extractFrame(uri, time) ?: return@forEach
                    try {
                        mmrSigs[time] = signature(bitmap)
                        if (saveEvery > 0 && time % (saveEvery * stepMs) == 0L) save(bitmap, "mmr-$time.png")
                    } finally {
                        bitmap.recycle()
                    }
                }
                val mmrMs = System.currentTimeMillis() - mmrStart

                val common = times.filter { seqSigs.containsKey(it) && mmrSigs.containsKey(it) }
                val diff = common.filter { seqSigs[it] != mmrSigs[it] }
                val json = JSONObject().apply {
                    put("uri", uri)
                    put("frames", times.size)
                    put("seqCount", seqCount)
                    put("seqMs", seqMs)
                    put("mmrCount", mmrSigs.size)
                    put("mmrMs", mmrMs)
                    put("common", common.size)
                    put("signatureDiff", diff.size)
                    put("diffTimes", JSONArray().apply { diff.take(40).forEach { put(it) } })
                }
                write(json.toString(2))
                status("完成 seq=${seqMs}ms mmr=${mmrMs}ms diff=${diff.size}/${common.size}")
            }.onFailure { e ->
                status("失败：${e.message}")
                write(JSONObject().put("error", e.message ?: "unknown").toString(2))
            }
        }
    }

    private fun signature(bitmap: Bitmap): Long = FrameSignaturePolicy.signature(
        bitmap.width,
        bitmap.height,
    ) { x, y -> bitmap.getPixel(x, y) }

    private fun save(bitmap: Bitmap, name: String) {
        val dir = File(getExternalFilesDir(null) ?: filesDir, "frame-bench")
        dir.mkdirs()
        File(dir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun write(text: String) {
        File(getExternalFilesDir(null) ?: filesDir, "frame-bench.json").writeText(text)
    }

    companion object {
        private const val TAG = "VidLingoFrameBench"
    }
}
