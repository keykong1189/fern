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
    private const val DIAG_FILE = "diag-asr.txt"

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

    /** 崩溃日志与 ASR 诊断日志都进同一个导出入口；其余文件不暴露。 */
    fun isLogFile(name: String): Boolean =
        (name.startsWith("crash-") || name.startsWith("diag-") || name.startsWith("perf-")) &&
            name.endsWith(".txt")

    fun list(context: Context): List<File> =
        dir(context).listFiles { f -> isLogFile(f.name) }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()

    /**
     * ASR 等后台任务的诊断日志：用户无法导出 adb logcat，但设置页的「导出崩溃日志」
     * 会调 readAll，把这里的内容一起带出去。纯本地、单文件滚动（≤64KB），不占崩溃日志的 5 份配额。
     * 注意必须单文件追加：按秒分文件会被 prune(5) 冲掉最早的 start 和最后的失败原因。
     */
    fun appendDiagnostic(context: Context, tag: String, message: String) {
        runCatching {
            val stamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
            val file = File(dir(context), DIAG_FILE)
            val previous = if (file.exists()) file.readText() else ""
            val appended = previous + "[$stamp][$tag] $message\n"
            // 超限保留末尾：最新的阶段与失败原因比开头更有诊断价值。
            file.writeText(appended.takeLast(MAX_BYTES))
        }
    }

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
        // 只裁剪崩溃日志；诊断日志是单文件滚动，不能按 5 份配额删。
        val files = list(context).filter { it.name.startsWith("crash-") }
        if (files.size > MAX_FILES) files.drop(MAX_FILES).forEach { it.delete() }
    }
}
