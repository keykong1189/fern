package com.vidlingo.core.mastery

const val CLIP_MARGIN_MS = 200L
const val CLIP_MIN_DURATION_MS = 600L

data class ClipRange(val startMs: Long, val endMs: Long)

/**
 * 词级片段边界 = 字符偏移比例估算 + 前后 200ms 余量 + clamp 到 cue。
 * 不足 600ms 时居中扩展，再 clamp 到 cue；句子卡不使用该方法。
 */
object ClipBoundary {
    fun forWord(
        cueStartMs: Long,
        cueEndMs: Long,
        sentence: String,
        wordStartIndex: Int,
        wordEndIndex: Int,
    ): ClipRange {
        if (cueEndMs <= cueStartMs || sentence.isEmpty()) return ClipRange(cueStartMs, cueEndMs)
        val length = sentence.length
        val ratioStart = (wordStartIndex.coerceIn(0, length).toFloat() / length).coerceIn(0f, 1f)
        val ratioEnd = (wordEndIndex.coerceIn(0, length).toFloat() / length).coerceIn(0f, 1f)
        val duration = cueEndMs - cueStartMs
        var start = cueStartMs + (duration * ratioStart).toLong() - CLIP_MARGIN_MS
        var end = cueStartMs + (duration * ratioEnd).toLong() + CLIP_MARGIN_MS
        if (end - start < CLIP_MIN_DURATION_MS) {
            val center = (start + end) / 2
            start = center - CLIP_MIN_DURATION_MS / 2
            end = center + CLIP_MIN_DURATION_MS / 2
        }
        return ClipRange(
            startMs = start.coerceIn(cueStartMs, cueEndMs),
            endMs = end.coerceIn(cueStartMs, cueEndMs),
        )
    }
}
