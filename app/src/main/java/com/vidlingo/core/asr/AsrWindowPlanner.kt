package com.vidlingo.core.asr

import kotlin.math.min

/**
 * 纯 JVM：规划 Moonshine 长音频分块识别的窗口序列。
 *
 * 历史 bug（P1.0 修复）：旧逻辑在 `remaining <= overlapMs` 时直接 break，
 * 导致短输入（total <= overlapMs）一个窗口都不跑；P0 的 A/C 对照里
 * 446ms / 803ms 的 turn 因此全空输出（transcribeMs=0, segments=[]）。
 *
 * 修法：不用 `remaining <= overlapMs` 提前退出，而是判断「当前窗口能否一次读到结尾」。
 * 当 remaining <= chunkMs 时，当前窗口就是最后一个窗口，len = remaining，
 * 读完后直接结束——它天然带着 overlapMs 的前文（起点 = 前一窗口终点 - overlapMs），
 * 由 [OverlapDeduper] 去重，既不吞尾，也不产生孤立短窗。
 */
object AsrWindowPlanner {
    data class Window(val startMs: Long, val durationMs: Long)

    /**
     * @param totalMs 本次识别的总时长（> 0）
     * @param chunkMs 单窗口最大长度
     * @param overlapMs 相邻窗口重叠
     * @return 至少 1 个窗口；每个窗口 duration > 0；最后一个窗口必定覆盖到 totalMs
     */
    fun plan(totalMs: Long, chunkMs: Long, overlapMs: Long): List<Window> {
        require(chunkMs > overlapMs && overlapMs >= 0) { "invalid chunk/overlap" }
        require(totalMs > 0) { "empty PCM range" }

        val windows = mutableListOf<Window>()
        var offset = 0L
        while (offset < totalMs) {
            val remaining = totalMs - offset
            val len = min(chunkMs, remaining)
            windows += Window(offset, len)
            // 当前窗口已覆盖到结尾：不再步进，避免制造孤立短窗或被吞的尾段。
            if (remaining <= chunkMs) break
            offset += len - overlapMs
        }
        return windows
    }
}
