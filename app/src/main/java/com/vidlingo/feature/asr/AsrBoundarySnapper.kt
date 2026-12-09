package com.vidlingo.feature.asr

import kotlin.math.abs

/**
 * 无感同步层：把 ASR segment 的起止边界吸附到附近真实静音停顿。
 *
 * 识别引擎给出的词边界常有几百毫秒误差，用户看到的是「字幕比声音早/晚一点」。
 * 与其让用户在播放器里反复按 ±，不如在生成字幕时用同一段 PCM 找出句间停顿，
 * 把边界对齐过去：用户全程零操作。
 *
 * 约束：
 * - 只在 [Config.maxShiftMs] 范围内移动，不会把短句拉成整段发言；
 * - 边界吸附到静音的「外侧」（起点取静音结束、终点取静音开始），不吞掉停顿；
 * - 找不到合格静音就原样保留，背景音贯穿全片的视频不会被动到；
 * - 纯逻辑、无 Android 依赖，便于单测。
 */
object AsrBoundarySnapper {
    data class Config(
        /** 边界最大移动距离；识别边界误差通常在此量级内。 */
        val maxShiftMs: Long = 400L,
        /** 短于此长度的静音不认为句间停顿，避免把词内气音当成边界。 */
        val minSilenceMs: Long = 200L,
        /** 句子终点上限，传媒体时长可避免吸附越过片尾。 */
        val mediaDurationMs: Long = Long.MAX_VALUE,
    )

    fun snap(
        segments: List<AsrSegment>,
        silences: List<SilenceSpan>,
        config: Config = Config(),
    ): List<AsrSegment> {
        if (segments.isEmpty()) return segments
        val ordered = segments.sortedBy { it.startMs }
        val pauses = silences.filter { it.endMs - it.startMs >= config.minSilenceMs }
        if (pauses.isEmpty()) return ordered

        val snapped = ordered.map { segment ->
            val start = snapStart(segment.startMs, pauses, config.maxShiftMs)
                .coerceAtMost((segment.endMs - 1L).coerceAtLeast(0L))
                .coerceAtLeast(0L)
            val end = snapEnd(segment.endMs, pauses, config.maxShiftMs)
                .coerceAtMost(config.mediaDurationMs)
                .coerceAtLeast(start + 1L)
            segment.copy(startMs = start, endMs = end)
        }
        // 吸附后不得制造重叠，否则播放器又会取到上一句。
        return snapped.mapIndexed { index, segment ->
            val nextStart = snapped.getOrNull(index + 1)?.startMs
            if (nextStart != null && segment.endMs > nextStart && nextStart > segment.startMs) {
                segment.copy(endMs = nextStart)
            } else {
                segment
            }
        }
    }

    /** 起点吸附到最近静音段的结束点：句子从停顿之后开始。 */
    private fun snapStart(
        boundaryMs: Long,
        pauses: List<SilenceSpan>,
        maxShiftMs: Long,
    ): Long = pauses
        .filter { it.endMs in (boundaryMs - maxShiftMs)..(boundaryMs + maxShiftMs) }
        .minByOrNull { abs(it.endMs - boundaryMs) }
        ?.endMs
        ?: boundaryMs

    /** 终点吸附到最近静音段的开始点：句子在停顿之前结束。 */
    private fun snapEnd(
        boundaryMs: Long,
        pauses: List<SilenceSpan>,
        maxShiftMs: Long,
    ): Long = pauses
        .filter { it.startMs in (boundaryMs - maxShiftMs)..(boundaryMs + maxShiftMs) }
        .minByOrNull { abs(it.startMs - boundaryMs) }
        ?.startMs
        ?: boundaryMs
}
