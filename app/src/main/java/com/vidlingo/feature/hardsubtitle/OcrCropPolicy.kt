package com.vidlingo.feature.hardsubtitle

import com.vidlingo.core.model.NormalizedBox

/**
 * OCR 取样框：硬字幕通常是一整行横条，用户框可能只圈到其中一小段。
 * 取样区强制扩成「以原框为中心的宽横条」，避免漏掉同一行剩余文字或第二行。
 */
object OcrCropPolicy {
    const val MIN_COVERAGE_W = 0.9f
    /** 至少覆盖 14% 画面高度：用户只框到一行时也能带上下方翻译行。 */
    const val MIN_COVERAGE_H = 0.14f
    const val VERTICAL_EXPAND_RATIO = 0.8f

    fun expand(region: NormalizedBox): NormalizedBox {
        val targetW = maxOf(region.w * 1.15f, MIN_COVERAGE_W).coerceAtMost(1f)
        val centerX = region.x + region.w / 2f
        val left = (centerX - targetW / 2f).coerceIn(0f, 1f - targetW)

        val targetH = maxOf(region.h * (1f + 2f * VERTICAL_EXPAND_RATIO), MIN_COVERAGE_H)
            .coerceAtMost(1f)
        val centerY = region.y + region.h / 2f
        val top = (centerY - targetH / 2f).coerceIn(0f, 1f - targetH)

        return NormalizedBox(left, top, targetW, targetH)
    }
}
