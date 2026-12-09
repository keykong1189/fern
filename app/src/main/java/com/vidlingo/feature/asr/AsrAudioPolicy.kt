package com.vidlingo.feature.asr

import kotlin.math.log10
import kotlin.math.sqrt

data class AudioLevel(val rmsDbfs: Float, val peakDbfs: Float)

/** 发声跨度：[startByte, endByte)，已含两侧 padding 并夹在 [0, pcm.size)。 */
data class SpeechRange(val startByte: Int, val endByte: Int)

/** 全局时间轴上的静音区间 [startMs, endMs)，供 segment 边界吸附使用。 */
data class SilenceSpan(val startMs: Long, val endMs: Long)

/**
 * 静音分块直接跳过识别，避免把算力花在无人声的片段上。
 * 阈值刻意保守：只有整体 RMS 与峰值都极低才跳过，低声说话不会被吞掉。
 *
 * v3.5.7-hotfix：整块判定改为 1s 子窗判定——低声对话+背景音的 30s 块
 * 整块 RMS/峰值可能低于阈值，旧逻辑会把整块（含其中的人声）跳过，造成
 * 字幕大段空白。只有全部子窗都静音才跳过。
 *
 * v3.5.7-hotfix 3（提速）：`speechRange` 找出首个/末个发声窗并向外扩 1s，
 * Worker 只把这个跨度送识别引擎——块内首尾长静音不再消耗推理算力，
 * 前奏音乐/片头片尾空白块的耗时从 30s 级降到秒级。
 */
object AsrAudioPolicy {
    const val RMS_DBFS_THRESHOLD = -50f
    const val PEAK_DBFS_THRESHOLD = -38f
    const val WINDOW_MS = 1_000L
    private const val MAX_AMPLITUDE = 32768f

    fun level(pcm: ByteArray): AudioLevel = level(pcm, 0, pcm.size)

    private fun level(pcm: ByteArray, from: Int, to: Int): AudioLevel {
        if (to - from < 2) return AudioLevel(-Float.MAX_VALUE, -Float.MAX_VALUE)
        var sum = 0.0
        var peak = 0.0
        var count = 0
        var i = from
        while (i + 1 < to) {
            val sample = ((pcm[i + 1].toInt() shl 8) or (pcm[i].toInt() and 0xFF)).toShort().toInt()
            val amplitude = kotlin.math.abs(sample).toDouble()
            sum += amplitude * amplitude
            if (amplitude > peak) peak = amplitude
            count++
            i += 2
        }
        if (count == 0) return AudioLevel(-Float.MAX_VALUE, -Float.MAX_VALUE)
        val rms = sqrt(sum / count)
        return AudioLevel(
            rmsDbfs = toDbfs(rms),
            peakDbfs = toDbfs(peak),
        )
    }

    /**
     * 只有每个 [windowMs] 子窗都静音才返回 true；任一子窗有声音都必须送识别引擎。
     * 等价于 `speechRange(...) == null`，保留给已有调用方与测试。
     */
    fun shouldSkip(
        pcm: ByteArray,
        sampleRateHz: Int = 16_000,
        windowMs: Long = WINDOW_MS,
    ): Boolean = speechRange(pcm, sampleRateHz, windowMs) == null

    /**
     * 找出 PCM 中的发声跨度：按 [windowMs] 窗扫描，取首个/末个发声窗，
     * 向两侧扩 [padMs] 后夹到边界。全静音返回 null；块内部中间的停顿
     * 不裁（只裁首尾），保证跨界句子安全。
     */
    fun speechRange(
        pcm: ByteArray,
        sampleRateHz: Int = 16_000,
        windowMs: Long = WINDOW_MS,
        padMs: Long = 1_000L,
    ): SpeechRange? {
        if (pcm.size < 2) return null
        val bytesPerMs = sampleRateHz * 2L / 1_000L
        val windowBytes = (windowMs * bytesPerMs).toInt().coerceAtLeast(2)
        val padBytes = (padMs * bytesPerMs).toInt()
        var first = -1
        var last = -1
        var start = 0
        while (start < pcm.size) {
            val end = minOf(start + windowBytes, pcm.size)
            val audio = level(pcm, start, end)
            if (audio.rmsDbfs >= RMS_DBFS_THRESHOLD || audio.peakDbfs >= PEAK_DBFS_THRESHOLD) {
                if (first < 0) first = start
                last = end
            }
            start = end
        }
        if (first < 0) return null
        return SpeechRange(
            startByte = (first - padBytes).coerceAtLeast(0),
            endByte = (last + padBytes).coerceAtMost(pcm.size),
        )
    }

    /**
     * 按细粒度窗扫描整段 PCM，合并连续静音窗为全局时间轴上的 [SilenceSpan]。
     * 与 [speechRange] 不同：这里不裁首尾、不扩 padding，返回全部静音停顿，
     * 让识别 segment 边界能吸附到句间真实间隙。背景音一直存在的视频可能
     * 检测不到静音窗，此时返回空列表，调用方原样保留句子边界。
     */
    fun silenceSpans(
        pcm: ByteArray,
        sampleRateHz: Int = 16_000,
        windowMs: Long = 200L,
    ): List<SilenceSpan> {
        if (pcm.size < 2 || sampleRateHz <= 0 || windowMs <= 0) return emptyList()
        val scanner = SilenceScanner(sampleRateHz, windowMs)
        scanner.accept(pcm)
        return scanner.finish()
    }

    /**
     * 流式静音检测：Worker 按 5s 窗口从文件 PCM 读取并喂入，无需把整段音频驻留堆内。
     * 跨窗口的不足一个 windowMs 的尾巴会暂存，finish 时并入最后一段。
     */
    class SilenceScanner(
        private val sampleRateHz: Int = 16_000,
        private val windowMs: Long = 200L,
    ) {
        private val bytesPerMs = sampleRateHz * 2L / 1_000L
        private val windowBytes = (windowMs * bytesPerMs).toInt().coerceAtLeast(2)
        private var carry = ByteArray(0)
        private var windowStartMs = 0L
        private var silenceStart: Long? = null
        private val spans = mutableListOf<SilenceSpan>()

        fun accept(bytes: ByteArray) {
            if (bytesPerMs <= 0L || bytes.isEmpty()) return
            val data = if (carry.isEmpty()) bytes else carry + bytes
            var offset = 0
            while (offset + windowBytes <= data.size) {
                record(level(data, offset, offset + windowBytes), windowStartMs)
                offset += windowBytes
                windowStartMs += windowMs
            }
            carry = if (offset < data.size) data.copyOfRange(offset, data.size) else ByteArray(0)
        }

        fun finish(): List<SilenceSpan> {
            if (carry.size >= 2) record(level(carry, 0, carry.size), windowStartMs)
            silenceStart?.let { spans += SilenceSpan(it, windowStartMs) }
            silenceStart = null
            carry = ByteArray(0)
            return spans
        }

        private fun record(audio: AudioLevel, startMs: Long) {
            val silent = audio.rmsDbfs < RMS_DBFS_THRESHOLD && audio.peakDbfs < PEAK_DBFS_THRESHOLD
            if (silent && silenceStart == null) silenceStart = startMs
            if (!silent && silenceStart != null) {
                spans += SilenceSpan(silenceStart!!, startMs)
                silenceStart = null
            }
        }
    }

    private fun toDbfs(amplitude: Double): Float =
        if (amplitude <= 0.0) -Float.MAX_VALUE
        else (20.0 * log10(amplitude / MAX_AMPLITUDE)).toFloat()
}
