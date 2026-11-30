package com.vidlingo.feature.hardsubtitle

import com.vidlingo.core.model.BboxCodec
import com.vidlingo.core.model.NormalizedBox

/**
 * 自动字幕框：从多帧全画面 OCR 的文字行中推一个可覆盖全部字幕的区域。
 * 横向直接铺满（字幕可能在左右移动），纵向取所有底部候选文字行的并集。
 */
object AutoBboxPolicy {
    const val MIN_TOP = 0.25f
    const val MIN_LINE_WIDTH = 0.08f
    const val MAX_LINE_HEIGHT = 0.25f
    const val PADDING_Y = 0.015f

    fun fromLines(lines: List<OcrLine>): NormalizedBox? {
        val candidates = lines.filter { line ->
            val width = line.right - line.left
            val height = line.bottom - line.top
            line.top >= MIN_TOP && width >= MIN_LINE_WIDTH && height <= MAX_LINE_HEIGHT
        }
        if (candidates.isEmpty()) return null
        val top = (candidates.minOf { it.top } - PADDING_Y).coerceIn(0f, 0.95f)
        val bottom = (candidates.maxOf { it.bottom } + PADDING_Y).coerceIn(top + 0.02f, 1f)
        return BboxCodec.clamp(NormalizedBox(0.02f, top, 0.96f, bottom - top))
    }

    fun combine(boxes: List<NormalizedBox>, fallback: NormalizedBox): NormalizedBox {
        val usable = boxes.filter { it.h >= 0.02f && it.h <= 0.55f }
        if (usable.isEmpty()) return fallback
        val top = usable.minOf { it.y }
        val bottom = usable.maxOf { it.y + it.h }
        return BboxCodec.clamp(NormalizedBox(0.02f, top, 0.96f, bottom - top))
    }
}
