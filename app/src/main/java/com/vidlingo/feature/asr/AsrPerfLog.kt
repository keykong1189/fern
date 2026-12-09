package com.vidlingo.feature.asr

import android.content.Context
import android.os.SystemClock
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ASR 全片性能日志：与 diag-asr.txt 分开的单文件，只记阶段耗时与关键统计。
 *
 * 为什么独立：diag 日志每个 30s chunk 一行，1h37m 有 208 行 + 进度行，接近 64KB
 * 滚动上限，早期 startTime 可能被截掉，导致算不出总耗时。性能日志只写十几行，
 * 保证完整；设置页「导出日志」会一并带出（文件名 perf-asr.txt）。
 *
 * 时间统一用 elapsedRealtime 单调时钟，避免中途改系统时间导致负数；
 * wall clock 仅作人读的时间戳。纯本地，不上传。
 */
object AsrPerfLog {
    const val FILE_NAME = "perf-asr.txt"
    private const val MAX_BYTES = 16 * 1024

    private fun dir(context: Context): File =
        File(context.filesDir, "crash-logs").apply { mkdirs() }

    /** 每次任务开始调用：清空旧内容，写入本次任务头。 */
    fun start(context: Context, mediaId: String, durationMs: Long, model: String) {
        val now = SystemClock.elapsedRealtime()
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        write(
            dir(context),
            buildString {
                append("===== ASR PERF =====\n")
                append("start wall=$stamp t0=$now\n")
                append("mediaId=$mediaId videoDurationMs=$durationMs model=$model\n")
            },
            append = false,
        )
    }

    /** 阶段打点：extra 为可选统计（如 chunks=208）。 */
    fun stage(context: Context, t0: Long, name: String, extra: String = "") {
        stageAt(dir(context), t0, SystemClock.elapsedRealtime(), name, extra)
    }

    /** 任务结束：写一行汇总，便于直接读取对比。 */
    fun finish(context: Context, t0: Long, cueCount: Int, failedChunks: Int, segments: Int) {
        finishAt(dir(context), t0, SystemClock.elapsedRealtime(), cueCount, failedChunks, segments)
    }

    /** 失败/取消也留痕，避免只看到半截时间线。 */
    fun abort(context: Context, t0: Long, reason: String) {
        val total = SystemClock.elapsedRealtime() - t0
        write(dir(context), "ABORT totalMs=$total reason=$reason\n", append = true)
    }

    /**
     * 全链路汇总：把解码/加载/识别/后处理/翻译/写库各阶段耗时与 RTF 写成一行，
     * 便于换视频后直接对比速度瓶颈。与 stage 行并存，不影响旧日志解析。
     */
    fun summary(
        context: Context,
        audioMs: Long,
        totalMs: Long,
        decodeMs: Long,
        loadMs: Long,
        recognizeMs: Long,
        postMs: Long,
        translateMs: Long,
        writeMs: Long,
        moonshineTranscribeMs: Long,
        cueCount: Int,
        alignMs: Long = 0L,
        faSegments: Int = 0,
        faAligned: Int = 0,
    ) {
        summaryAt(
            dir(context), audioMs, totalMs, decodeMs, loadMs, recognizeMs,
            postMs, alignMs, translateMs, writeMs, moonshineTranscribeMs, cueCount,
            faSegments, faAligned,
        )
    }

    // ---- 以下为可单测的纯逻辑（不依赖 Android runtime） ----

    internal fun stageAt(dir: File, t0: Long, now: Long, name: String, extra: String = "") {
        val line = buildString {
            append("stage $name t+${now - t0}ms")
            if (extra.isNotEmpty()) append(" $extra")
            append('\n')
        }
        write(dir, line, append = true)
    }

    internal fun finishAt(
        dir: File,
        t0: Long,
        now: Long,
        cueCount: Int,
        failedChunks: Int,
        segments: Int,
    ) {
        write(
            dir,
            "FINISH totalMs=${now - t0} cues=$cueCount segments=$segments failedChunks=$failedChunks\n",
            append = true,
        )
    }

    internal fun summaryAt(
        dir: File,
        audioMs: Long,
        totalMs: Long,
        decodeMs: Long,
        loadMs: Long,
        recognizeMs: Long,
        postMs: Long,
        alignMs: Long,
        translateMs: Long,
        writeMs: Long,
        moonshineTranscribeMs: Long,
        cueCount: Int,
        faSegments: Int,
        faAligned: Int,
    ) {
        val safeAudio = audioMs.coerceAtLeast(1L)
        val rtfTotal = totalMs.toDouble() / safeAudio
        val rtfModel = moonshineTranscribeMs.toDouble() / safeAudio
        val speedX = safeAudio.toDouble() / totalMs.coerceAtLeast(1L)
        write(
            dir,
            buildString {
                append("SUMMARY audioMs=$audioMs totalMs=$totalMs ")
                append("decodeMs=$decodeMs loadMs=$loadMs recognizeMs=$recognizeMs ")
                append("postMs=$postMs alignMs=$alignMs ")
                append("translateMs=$translateMs writeMs=$writeMs ")
                append("rtfTotal=${"%.4f".format(Locale.US, rtfTotal)} ")
                append("rtfMoonshine=${"%.4f".format(Locale.US, rtfModel)} ")
                append("speedX=${"%.2f".format(Locale.US, speedX)} cues=$cueCount ")
                append("faSegments=$faSegments faAligned=$faAligned\n")
            },
            append = true,
        )
    }

    private fun write(dir: File, text: String, append: Boolean) {
        runCatching {
            val f = File(dir, FILE_NAME)
            val previous = if (append && f.exists()) f.readText() else ""
            f.writeText((previous + text).takeLast(MAX_BYTES))
        }
    }
}
