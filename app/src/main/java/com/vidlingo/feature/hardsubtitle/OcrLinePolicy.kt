package com.vidlingo.feature.hardsubtitle

/** 合并拉丁/中文 OCR 两套结果：去重后按阅读顺序拼回完整字幕。 */
object OcrLinePolicy {
    private fun normalize(text: String): String =
        text.trim().lowercase().replace(Regex("\\s+"), " ")

    fun combine(results: List<List<OcrLine>>): List<OcrLine> = results
        .flatten()
        .filter { it.text.isNotBlank() }
        .distinctBy { normalize(it.text) }
        .sortedWith(compareBy({ it.top }, { it.left }))
}
