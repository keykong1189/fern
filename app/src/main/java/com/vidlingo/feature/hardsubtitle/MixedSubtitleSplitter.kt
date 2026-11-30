package com.vidlingo.feature.hardsubtitle

data class SplitSubtitle(val en: String, val zh: String)

/**
 * 硬字幕 OCR 常把中英双语行拼成一个字符串塞进 en。
 * 按首个 CJK 字符切分，让字幕气泡分行显示，也让「隐藏/模糊中文」有对象可操作。
 */
object MixedSubtitleSplitter {
    fun split(text: String): SplitSubtitle {
        val normalized = text.trim().replace(Regex("\\s+"), " ")
        if (normalized.isEmpty()) return SplitSubtitle("", "")
        val firstCjk = normalized.indexOfFirst(::isCjk)
        val firstLatin = normalized.indexOfFirst(::isLatin)
        if (firstCjk < 0) return SplitSubtitle(normalized, "")
        if (firstLatin < 0) return SplitSubtitle("", normalized)
        return if (firstLatin < firstCjk) {
            SplitSubtitle(
                en = normalized.substring(0, firstCjk).trim(),
                zh = normalized.substring(firstCjk).trim(),
            )
        } else {
            SplitSubtitle(
                en = normalized.substring(firstLatin).trim(),
                zh = normalized.substring(0, firstLatin).trim(),
            )
        }
    }

    private fun isCjk(ch: Char): Boolean =
        ch in '\u3400'..'\u9FFF' || ch in '\uF900'..'\uFAFF'

    private fun isLatin(ch: Char): Boolean =
        ch in 'A'..'Z' || ch in 'a'..'z'
}
