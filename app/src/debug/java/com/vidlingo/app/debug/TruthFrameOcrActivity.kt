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
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.vidlingo.core.media.BatchFrameExtractor
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/**
 * 真值采集：500ms 间隔顺序抽帧 → 原分辨率不缩放 → 只用拉丁 OCR（英文行）→ TSV。
 * 输出 index/timestampMs/text；不做 downscale、不跑中文模型。
 */
@AndroidEntryPoint
class TruthFrameOcrActivity : ComponentActivity() {
    @Inject lateinit var batchExtractor: BatchFrameExtractor

    private val status = mutableStateOf("准备中")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Column(Modifier.padding(16.dp)) {
                    Text("Truth Frame OCR", style = MaterialTheme.typography.titleLarge)
                    Text(status.value, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        val uri = intent.getStringExtra("uri") ?: run {
            status.value = "缺少 uri extra"; return
        }
        // 兼容 //sdcard 路径（Git Bash 会转换单斜杠），转成 file:///sdcard/...
        val fixedUri = when {
            uri.startsWith("//") -> "file://" + uri  // //sdcard/x -> file://sdcard/x 再由下面修正
            else -> uri
        }.let {
            if (it.startsWith("file://sdcard/")) it.replace("file://sdcard/", "file:///sdcard/") else it
        }
        android.util.Log.i("TruthFrameOcr", "uri=$uri fixed=$fixedUri")
        val durationMs = intent.getLongExtra("duration_ms", 5_860_600L)
        val stepMs = intent.getLongExtra("step_ms", 500L)

        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                val times = (0L until durationMs step stepMs).toList()
                android.util.Log.i("TruthFrameOcr", "start extract frames=${times.size} uri=$fixedUri")
                val out = File(getExternalFilesDir(null), "truth-frames.tsv")
                out.parentFile?.mkdirs()
                var processed = 0
                out.printWriter(Charsets.UTF_8).use { w ->
                    w.println("index\ttimestampMs\ttext")
                    batchExtractor.extractFrames(fixedUri, times) { time, bitmap ->
                        // 原分辨率，不 downscale；只跑拉丁 OCR
                        val image = InputImage.fromBitmap(bitmap, 0)
                        val result = runCatching { Tasks.await(recognizer.process(image)) }.getOrNull()
                        val lines = result?.textBlocks?.flatMap { it.lines }
                            ?.mapNotNull { it.text.trim().takeIf { t -> t.isNotBlank() } }
                            ?: emptyList()
                        // 只保留英文行：至少含一个 ASCII 字母
                        val english = lines.filter { TruthFramePolicy.isEnglishLine(it) }
                        if (english.isNotEmpty()) {
                            w.println("${processed + 1}\t$time\t${TruthFramePolicy.tsvSafe(english.joinToString(" "))}")
                            processed++
                        }
                        if (processed % 200 == 0) {
                            withContext(Dispatchers.Main) {
                                status.value = "已处理 ${processed} 行 / ${times.size} 帧"
                            }
                        }
                        bitmap.recycle()
                    }
                }
                recognizer.close()
                withContext(Dispatchers.Main) {
                    status.value = "完成：${processed} 行 / ${times.size} 帧 → ${out.absolutePath}"
                }
            }.onFailure { e ->
                android.util.Log.e("TruthFrameOcr", "failed", e)
                withContext(Dispatchers.Main) { status.value = "失败：${e.message}" }
            }
        }
    }
}
