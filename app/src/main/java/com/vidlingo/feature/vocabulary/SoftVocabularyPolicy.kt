package com.vidlingo.feature.vocabulary

/** v3.9 生词本纯策略，供 JVM 单测。 */
object SoftVocabularyPolicy {
    fun summaryLine(words: Int, blind: Int): String = "$words 词 · 盲区 $blind"

    fun occurrenceLine(count: Int, total: Int): String = "出现 $count 集 · 共 $total 次"

    fun reviewLine(hasCard: Boolean, reps: Int, dueText: String): String =
        if (hasCard) "复习 $reps 次 · 下次：$dueText" else "未加入复习"

    fun meaningLine(ipa: String, meaning: String): String =
        listOf(ipa, meaning).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "点击查看详情获取释义" }
}
