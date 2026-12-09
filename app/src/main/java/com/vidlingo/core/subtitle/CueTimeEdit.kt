package com.vidlingo.core.subtitle

import java.util.Locale

/** 字幕编辑面板的纯时间运算，便于单测与 UI 复用。 */
object CueTimeEdit {
    const val NUDGE_MS = 100L
    const val SHIFT_MS = 1_000L

    fun nudgeStart(startMs: Long, endMs: Long, deltaMs: Long): Long =
        (startMs + deltaMs).coerceIn(0L, (endMs - 1L).coerceAtLeast(0L))

    fun nudgeEnd(startMs: Long, endMs: Long, deltaMs: Long): Long =
        (endMs + deltaMs).coerceAtLeast(startMs + 1L)

    fun shift(startMs: Long, endMs: Long, deltaMs: Long): Pair<Long, Long> {
        val duration = (endMs - startMs).coerceAtLeast(1L)
        val newStart = (startMs + deltaMs).coerceAtLeast(0L)
        return newStart to newStart + duration
    }

    /** 编辑面板专用：必须显示毫秒，否则 ±0.1s 看起来像没反应。 */
    fun format(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        return String.format(
            Locale.US,
            "%02d:%02d:%02d.%03d",
            safe / 3_600_000L,
            (safe % 3_600_000L) / 60_000L,
            (safe % 60_000L) / 1_000L,
            safe % 1_000L,
        )
    }
}
