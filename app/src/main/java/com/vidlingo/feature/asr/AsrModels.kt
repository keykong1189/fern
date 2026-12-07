package com.vidlingo.feature.asr

data class AsrSegment(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    /** 词级说话人分配结果；null 表示未分配，继续走旧 Aligner。 */
    val speakerId: Int? = null,
)

data class PcmChunk(
    /** 该块在整段音频中的真实起点；segment 全局时间 = offsetMs + segment.startMs。 */
    val offsetMs: Long,
    val bytes: ByteArray,
    /** 块开头与上一块重叠的时长；落在 [0, overlapMs) 的 segment 可能与上一块重复。 */
    val overlapMs: Long = 0L,
)

/** 分块计划：只描述时间范围，不持有 PCM，供文件来源按需读取。 */
data class PcmChunkSpec(
    val offsetMs: Long,
    val durationMs: Long,
    val overlapMs: Long = 0L,
)

object AsrChunker {
    /**
     * 固定步长切块计划，相邻块带 [overlapMs] 重叠，避免 30s 边界处把一句话切成两半。
     * 只返回时间范围：调用方可从 ByteArray 或文件 PCM 按需读取，不复制整段音频。
     */
    fun plan(totalMs: Long, chunkMs: Long, overlapMs: Long = 0L): List<PcmChunkSpec> {
        if (totalMs <= 0L || chunkMs <= 0L) return emptyList()
        val ov = overlapMs.coerceIn(0L, chunkMs / 2)
        val stepMs = chunkMs - ov
        val result = mutableListOf<PcmChunkSpec>()
        var cursorMs = 0L
        while (cursorMs < totalMs) {
            val durationMs = minOf(chunkMs, totalMs - cursorMs)
            result += PcmChunkSpec(
                offsetMs = cursorMs,
                durationMs = durationMs,
                overlapMs = if (cursorMs == 0L) 0L else ov,
            )
            if (cursorMs + chunkMs >= totalMs) break
            cursorMs += stepMs
        }
        return result
    }

    /** 兼容已有调用与单测：按计划从 ByteArray 复制出每块。 */
    fun chunk(
        pcm: ByteArray,
        sampleRateHz: Int,
        chunkMs: Long,
        overlapMs: Long = 0L,
    ): List<PcmChunk> {
        if (pcm.isEmpty() || sampleRateHz <= 0 || chunkMs <= 0) return emptyList()
        val bytesPerMs = sampleRateHz * 2L / 1_000L
        val totalMs = pcm.size / bytesPerMs
        return plan(totalMs, chunkMs, overlapMs).map { spec ->
            val startByte = (spec.offsetMs * bytesPerMs).toInt().coerceAtMost(pcm.size)
            val endByte = ((spec.offsetMs + spec.durationMs) * bytesPerMs).toInt().coerceAtMost(pcm.size)
            PcmChunk(spec.offsetMs, pcm.copyOfRange(startByte, endByte), spec.overlapMs)
        }
    }
}
