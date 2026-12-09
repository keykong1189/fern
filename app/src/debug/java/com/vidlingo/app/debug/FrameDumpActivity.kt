package com.vidlingo.app.debug

import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.vidlingo.core.media.BatchFrameExtractor
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

/** 仅 debug：按给定时间点顺序抽帧，裁剪画面下方字幕带后落盘，供逐帧读图对照。 */
@AndroidEntryPoint
class FrameDumpActivity : ComponentActivity() {
    @Inject lateinit var batchExtractor: BatchFrameExtractor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent.getStringExtra("uri") ?: return
        val timesPath = intent.getStringExtra("times") ?: return
        val dir = File(getExternalFilesDir(null) ?: filesDir, "frame-dump").apply { mkdirs() }
        val times = File(timesPath).readText().trim().split(",")
            .filter { it.isNotBlank() }.map { it.toLong() }
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                val cropTop = intent.getFloatExtra("crop_top", 0.55f)
                val cropHeight = intent.getFloatExtra("crop_height", 0.40f)
                val outWidth = intent.getIntExtra("out_width", 0) // 0 = 原分辨率，不缩放
                val jpegQuality = intent.getIntExtra("quality", 95)
                val count = batchExtractor.extractFrames(uri, times) { time, bitmap ->
                    val y = (bitmap.height * cropTop).toInt()
                    val h = (bitmap.height * cropHeight).toInt().coerceAtMost(bitmap.height - y)
                    val crop = Bitmap.createBitmap(bitmap, 0, y, bitmap.width, h)
                    val out = if (outWidth > 0 && outWidth < crop.width) {
                        val scale = outWidth.toFloat() / crop.width
                        Bitmap.createScaledBitmap(crop, outWidth, (crop.height * scale).toInt(), true)
                    } else crop
                    File(dir, "f_${time}.png").outputStream().use {
                        out.compress(Bitmap.CompressFormat.PNG, jpegQuality, it)
                    }
                    if (out !== crop) out.recycle()
                    crop.recycle()
                }
                File(dir, "done.txt").writeText("$count/${times.size}")
            }.onFailure { File(dir, "error.txt").writeText(it.message ?: "unknown") }
        }
    }
}
