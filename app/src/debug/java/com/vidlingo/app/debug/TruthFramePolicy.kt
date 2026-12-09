package com.vidlingo.app.debug

/** 真值采集的纯逻辑：英文行过滤 + TSV 安全化。 */
object TruthFramePolicy {
    fun isEnglishLine(line: String): Boolean = line.any { it in 'a'..'z' || it in 'A'..'Z' }
    fun tsvSafe(text: String): String = text.replace('\t', ' ').replace('\n', ' ').trim()
}
