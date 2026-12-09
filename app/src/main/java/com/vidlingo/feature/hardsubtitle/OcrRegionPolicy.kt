package com.vidlingo.feature.hardsubtitle

import com.vidlingo.core.model.NormalizedBox

/**
 * OCR 区域约束（小影「框选上下范围、不要框到相邻行或无关文字」的端侧实现）。
 *
 * 闭环三条规则：
 * 1. 过滤只在扩框后的取样区内做，取样区仍按 [OcrCropPolicy.expand] 扩宽，不裁掉文字；
 * 2. 只保留行中心落在「信任带」内的行——信任带 = 用户原框 + 扩展余量的 [TRUST_RATIO]，
 *    紧邻的翻译行保留，扩框外缘的相邻字幕句/水印/UI 文字剔除；
 * 3. 信任带内一行都没有时不过滤（返回全部行），避免框偏时把字幕整段丢掉。
 *
 * 只按纵向过滤：字幕横向上可能左右移动，横向不参与判断。
 */
object OcrRegionPolicy {
    /** 允许使用扩展余量的比例；0 等于严格用原框，1 等于不过滤。 */
    const val TRUST_RATIO = 0.35f

    fun filter(
        lines: List<OcrLine>,
        userBox: NormalizedBox,
        sampleBox: NormalizedBox,
    ): List<OcrLine> {
        if (lines.isEmpty()) return emptyList()
        val userBottom = userBox.y + userBox.h
        val sampleBottom = sampleBox.y + sampleBox.h
        val extTop = (userBox.y - sampleBox.y).coerceAtLeast(0f)
        val extBottom = (sampleBottom - userBottom).coerceAtLeast(0f)
        val trustedTop = userBox.y - extTop * TRUST_RATIO
        val trustedBottom = userBottom + extBottom * TRUST_RATIO

        val kept = lines.filter { line ->
            val centerY = sampleBox.y + ((line.top + line.bottom) / 2f) * sampleBox.h
            centerY >= trustedTop && centerY <= trustedBottom
        }
        return kept.ifEmpty { lines }
    }
}
