package com.vidlingo.core.subtitle

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/** v3.8.5：把用户微调后的字幕导出为标准 SRT（含说话人前缀与中文行）。 */
object SrtExporter {

    fun format(cues: List<Cue>): String = buildString {
        cues.forEachIndexed { index, cue ->
            append(index + 1).append('\n')
            append(stamp(cue.startMs)).append(" --> ").append(stamp(cue.endMs)).append('\n')
            val speaker = cue.speakerId?.let { "[S${it + 1}] " }.orEmpty()
            val primary = cue.en.ifBlank { cue.raw }.trim()
            append(speaker).append(primary).append('\n')
            if (cue.zh.isNotBlank() && cue.zh.trim() != primary) append(cue.zh.trim()).append('\n')
            append('\n')
        }
    }

    /** 导出结果文案：明确告诉用户文件去了哪里，失败也给出可行动提示。 */
    fun resultMessage(savedFileName: String?, cueCount: Int): String =
        if (savedFileName != null) {
            "已导出到「下载」目录：$savedFileName（$cueCount 句）"
        } else {
            "导出失败：请检查存储权限后重试"
        }

    /** 返回保存后的显示名；失败返回 null。 */
    fun save(context: Context, fileName: String, content: String): String? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/x-subrip")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
                ?: return null
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            fileName
        } else {
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val file = File(dir, fileName)
            FileOutputStream(file).use { it.write(content.toByteArray(Charsets.UTF_8)) }
            fileName
        }
    } catch (_: Exception) {
        null
    }

    private fun stamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        return String.format(
            Locale.US, "%02d:%02d:%02d,%03d",
            safe / 3_600_000L,
            (safe % 3_600_000L) / 60_000L,
            (safe % 60_000L) / 1_000L,
            safe % 1_000L,
        )
    }
}
