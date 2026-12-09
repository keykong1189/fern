package com.vidlingo.app.debug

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
import com.vidlingo.core.asr.MoonshineSegment
import com.vidlingo.core.asr.MoonshineTranscriber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 仅 debug：Moonshine 对照测试入口。结果写到外部 files 目录，便于 adb 拉取。 */
class MoonshineBenchActivity : ComponentActivity() {
    private val status = mutableStateOf("准备中")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Column(Modifier.padding(16.dp)) {
                    Text("Moonshine Bench", style = MaterialTheme.typography.titleLarge)
                    Text(status.value, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        val pcmPath = intent.getStringExtra("pcm")
        val startMs = intent.getLongExtra("start_ms", 0L)
        val durationMs = if (intent.hasExtra("duration_ms")) intent.getLongExtra("duration_ms", 0L) else null
        val chunkMs = if (intent.hasExtra("chunk_ms")) intent.getLongExtra("chunk_ms", 0L) else null
        val overlapMs = if (intent.hasExtra("overlap_ms")) intent.getLongExtra("overlap_ms", 0L) else null
        val mode = intent.getStringExtra("mode") ?: "load"

        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                val engine = MoonshineTranscriber(applicationContext)
                status("加载模型…")
                val loadMs = engine.load()
                android.util.Log.i(TAG, "model loaded in ${loadMs}ms")
                val keyterms = intent.getStringExtra("keyterms").orEmpty()
                if (keyterms.isNotBlank()) {
                    engine.setKeyterms(com.vidlingo.feature.asr.AsrKeytermsPolicy.parse(keyterms))
                }

                val segments = mutableListOf<MoonshineSegment>()
                var transcribeMs = 0L
                var wordDump: org.json.JSONArray? = null
                if (mode == "words") {
                    // 诊断模式：直接调用 SDK 原始 API，dump line.words 词级时间戳。
                    require(!pcmPath.isNullOrBlank()) { "missing pcm extra" }
                    status("词级时间戳探测…")
                    val modelDir = java.io.File(applicationContext.filesDir, "moonshine/base-en")
                    val raw = ai.moonshine.voice.Transcriber()
                    raw.loadFromFiles(
                        modelDir.absolutePath,
                        ai.moonshine.voice.JNI.MOONSHINE_MODEL_ARCH_BASE,
                    )
                    val lenMs = durationMs ?: 60_000L
                    val pcm = com.vidlingo.core.asr.Pcm16Mono.readFloat(
                        java.io.File(pcmPath), startMs, lenMs,
                    )
                    val started = System.nanoTime()
                    val transcript = raw.transcribeWithoutStreaming(pcm, 16_000)
                    transcribeMs = (System.nanoTime() - started) / 1_000_000L
                    val dump = org.json.JSONArray()
                    transcript.lines.forEach { line ->
                        val words = org.json.JSONArray()
                        line.words?.forEach { w ->
                            words.put(org.json.JSONObject().apply {
                                put("word", w.word)
                                put("start", w.start)
                                put("end", w.end)
                                put("confidence", w.confidence)
                            })
                        }
                        dump.put(org.json.JSONObject().apply {
                            put("text", line.text)
                            put("startTime", line.startTime)
                            put("duration", line.duration)
                            put("words", words)
                        })
                    }
                    wordDump = dump
                    segments.clear()
                    android.util.Log.i(TAG, "words dump ${dump.length()} lines in ${transcribeMs}ms")
                    raw.close()
                } else if (mode != "load") {
                    require(!pcmPath.isNullOrBlank()) { "missing pcm extra" }
                    status("识别中…")
                    val result = engine.transcribePcmFile(
                        pcmPath = pcmPath,
                        startMs = startMs,
                        durationMs = durationMs,
                        chunkMs = chunkMs?.takeIf { it > 0L } ?: MoonshineTranscriber.DEFAULT_CHUNK_MS,
                        overlapMs = overlapMs?.takeIf { it >= 0L } ?: MoonshineTranscriber.DEFAULT_OVERLAP_MS,
                        onSegment = { segments += it },
                    )
                    transcribeMs = result.transcribeMs
                    android.util.Log.i(TAG, "transcribed ${result.segments.size} segments in ${transcribeMs}ms")
                }
                val json = JSONObject().apply {
                    put("mode", mode)
                    put("loadMs", loadMs)
                    put("transcribeMs", transcribeMs)
                    if (wordDump != null) put("lines", wordDump)
                    put("segments", JSONArray().apply {
                        segments.forEach { s ->
                            put(JSONObject().apply {
                                put("startMs", s.startMs)
                                put("endMs", s.endMs)
                                put("text", s.text)
                            })
                        }
                    })
                }
                writeResult(json.toString(2))
                status("完成：load=${loadMs}ms transcribe=${transcribeMs}ms segments=${segments.size}")
                engine.close()
            }.onFailure { e ->
                android.util.Log.e(TAG, "bench failed", e)
                status("失败：${e.message}")
                writeResult("{\"error\":\"${e.message?.replace("\"", "\\\"")}\"}")
            }
        }
    }

    private suspend fun status(text: String) {
        withContext(kotlinx.coroutines.Dispatchers.Main) { status.value = text }
    }

    private fun writeResult(content: String) {
        val dir = getExternalFilesDir(null) ?: filesDir
        File(dir, "moonshine-bench.json").writeText(content)
    }

    private companion object {
        const val TAG = "MoonshineBench"
    }
}
