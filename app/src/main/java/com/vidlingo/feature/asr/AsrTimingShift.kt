package com.vidlingo.feature.asr

/**
 * 字幕时间轴整体平移：Moonshine 分段起点系统性偏早（真机实测 32 句 median −210ms），
 * 统一把 ASR cue 起点/终点向后移动固定量，使字幕与语音对齐。
 *
 * 约束：
 * - 起点、终点同步平移，保持 cue 时长不变；
 * - 不越过媒体时长，不早于 0；
 * - 平移后不制造相邻 cue 重叠（后句起点 ≥ 前句终点）；
 * - 纯逻辑、无 Android 依赖，便于单测。
 */
object AsrTimingShift {
    data class Config(
        /** 整体后移量；+250ms 令 median 归零但推晚 8 句本来准的句子，扫描显示 +100ms 综合最优。 */
        val shiftMs: Long = 100L,
        /** 媒体时长，用于钳制终点不越界；Long.MAX_VALUE 表示未知。 */
        val mediaDurationMs: Long = Long.MAX_VALUE,
    )

    fun apply(segments: List<AsrSegment>, config: Config = Config()): List<AsrSegment> {
        if (segments.isEmpty() || config.shiftMs == 0L) return segments
        val ordered = segments.sortedBy { it.startMs }
        var prevEnd = 0L
        return ordered.map { seg ->
            val start = (seg.startMs + config.shiftMs)
                .coerceAtLeast(0L)
                .coerceAtMost(config.mediaDurationMs)
                .coerceAtLeast(prevEnd)
            val end = (seg.endMs + config.shiftMs)
                .coerceAtLeast(start + 1L)
                .coerceAtMost(config.mediaDurationMs)
            prevEnd = end
            seg.copy(startMs = start, endMs = end)
        }
    }
}
