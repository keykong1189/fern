package com.vidlingo.feature.hardsubtitle

/**
 * 合并拉丁/中文 OCR 两套结果。
 *
 * 借鉴小影「按行/语种分区域」的约束：先按 bbox 纵向重叠把结果聚成「行」，
 * 每行只保留一条最可信文本。此前按文本去重会让同一行的 "bought" / "Ubought"
 * 同时保留，被 [HardSubtitleWorker] 拼成重复或乱码字幕。
 */
object OcrLinePolicy {
    /** 两行纵向重叠达到该比例即视为同一行。 */
    const val ROW_OVERLAP_RATIO = 0.55f

    private val REPEATED_RUN = Regex("(.)\\1{2,}")
    /** 夹在字母之间的标点（如 b?u?ght）是 OCR 噪声；句末问号不算。 */
    private val EMBEDDED_PUNCTUATION = Regex("(?<=\\p{L})[^\\p{L}\\p{N}\\s](?=\\p{L})")
    private val ALLOWED_PUNCTUATION = ".,!?;:'\"()-—…·"

    fun combine(results: List<List<OcrLine>>): List<OcrLine> {
        val all = results.flatten().filter { it.text.isNotBlank() }
        if (all.isEmpty()) return emptyList()
        return clusterRows(all)
            .mapNotNull(::pickRepresentative)
            .map { line ->
                val cleaned = OcrTextCleanup.clean(line.text)
                if (cleaned == line.text) line else line.copy(text = cleaned)
            }
            .filter { it.text.isNotBlank() }
            .sortedWith(compareBy({ it.top }, { it.left }))
    }

    /** 按纵向位置聚类，避免把相邻字幕行当成同一行的两个模型结果。 */
    private fun clusterRows(lines: List<OcrLine>): List<List<OcrLine>> {
        val rows = mutableListOf<MutableList<OcrLine>>()
        lines.sortedBy { it.top }.forEach { line ->
            val row = rows.lastOrNull()
            if (row != null && isSameRow(row, line)) {
                row += line
            } else {
                rows += mutableListOf(line)
            }
        }
        return rows
    }

    private fun isSameRow(row: List<OcrLine>, line: OcrLine): Boolean {
        val top = row.minOf { it.top }
        val bottom = row.maxOf { it.bottom }
        val overlap = minOf(bottom, line.bottom) - maxOf(top, line.top)
        if (overlap <= 0f) return false
        val base = minOf(bottom - top, line.bottom - line.top)
        return base > 0f && overlap / base >= ROW_OVERLAP_RATIO
    }

    /** 同一行择优：语种构成匹配优先，其次模型先验，最后文本整洁度。 */
    private fun pickRepresentative(row: List<OcrLine>): OcrLine? {
        if (row.isEmpty()) return null
        if (row.size == 1) return row.first()
        val hasCjk = row.any { containsCjk(it.text) }
        return row.maxByOrNull { score(it, hasCjk) }
    }

    private fun score(line: OcrLine, hasCjk: Boolean): Float {
        var value = 0f
        val cjk = containsCjk(line.text)
        if (hasCjk == cjk) value += 10f
        if (hasCjk && line.source == OcrRecognizer.CHINESE) value += 5f
        if (!hasCjk && line.source == OcrRecognizer.LATIN) value += 5f
        val trimmed = line.text.trim()
        if (trimmed.length < 2) value -= 3f
        value -= trimmed.count(::isSuspicious) * 2f
        value -= EMBEDDED_PUNCTUATION.findAll(trimmed).count() * 2f
        REPEATED_RUN.find(trimmed)?.let { value -= it.value.length / 2f }
        return value
    }

    private fun containsCjk(text: String): Boolean = text.any(::isCjk)

    private fun isCjk(ch: Char): Boolean =
        ch in '\u3400'..'\u9FFF' || ch in '\uF900'..'\uFAFF' ||
            ch in '\u3040'..'\u30FF' || ch in '\uAC00'..'\uD7AF'

    private fun isSuspicious(ch: Char): Boolean =
        !ch.isLetterOrDigit() && !ch.isWhitespace() && ch !in ALLOWED_PUNCTUATION
}
