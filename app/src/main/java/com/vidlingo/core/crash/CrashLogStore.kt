package com.vidlingo.core.crash

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** v2.5：本地崩溃日志留存，最多 5 份、单份 64KB；纯本地，不上云。 */
object CrashLogStore {
    private const val MAX_FILES = 5
    private const val MAX_BYTES = 64 * 1024

    private fun dir(context: Context): File = File(context.filesDir, "crash-logs").apply { mkdirs() }

    fun append(context: Context, thread: Thread, throwable: Throwable) {
        runCatching {
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.getDefault()).format(Date())
            val file = File(dir(context), "crash-$stamp.txt")
            val text = buildString {
                append("时间: $stamp\n")
                append("线程: ${thread.name}\n")
                append("异常: ${throwable.javaClass.name}: ${throwable.message}\n\n")
                append(throwable.stackTraceToString().take(MAX_BYTES))
            }
            file.writeText(text)
            prune(context)
        }
    }

    fun list(context: Context): List<File> =
        dir(context).listFiles { f -> f.name.startsWith("crash-") && f.name.endsWith(".txt") }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()

    fun readAll(context: Context): String = buildString {
        val logs = list(context)
        if (logs.isEmpty()) {
            append("（暂无崩溃日志）\n")
            return@buildString
        }
        logs.forEach { file ->
            append("===== ${file.name} =====\n")
            append(file.readText().take(MAX_BYTES))
            append("\n\n")
        }
    }

    fun clear(context: Context) = list(context).forEach { it.delete() }

    private fun prune(context: Context) {
        val files = list(context)
        if (files.size > MAX_FILES) files.drop(MAX_FILES).forEach { it.delete() }
    }
}
