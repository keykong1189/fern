package com.vidlingo.feature.asr

/** 按视频填写的专名列表：解析与上限策略。纯逻辑，便于单测。 */
object AsrKeytermsPolicy {
    const val MAX_TERMS = 12
    const val MAX_TERM_CHARS = 40

    /** 逗号/换行/空白分隔，去空去重，保留原始大小写与拼写。 */
    fun parse(input: String): List<String> =
        input.split(Regex("[,\\n\\r;]+"))
            .map { it.trim().take(MAX_TERM_CHARS) }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .take(MAX_TERMS)
}
