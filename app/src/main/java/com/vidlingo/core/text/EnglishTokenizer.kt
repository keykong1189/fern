package com.vidlingo.core.text

/** 自研轻量英文分词；规则变更时递增 TOKENIZER_VERSION 触发重算。 */
object EnglishTokenizer {
    const val TOKENIZER_VERSION = 1
    private val TOKEN = Regex("[A-Za-z]+(?:'[A-Za-z]+)?")

    fun tokenize(text: String): List<String> =
        TOKEN.findAll(text.lowercase()).map { it.value }.toList()

    /** 词形归一：复数/过去式/进行时/常见不规则，供跨集词频聚合使用。 */
    fun normalize(word: String): String {
        val w = word.lowercase().trim().trim('\'')
        return when {
            w == "went" || w == "gone" -> "go"
            w == "was" || w == "were" || w == "been" -> "be"
            w == "had" -> "have"
            w == "did" -> "do"
            w == "said" -> "say"
            w == "took" -> "take"
            w == "made" -> "make"
            w == "came" -> "come"
            w == "got" -> "get"
            w == "men" -> "man"
            w == "women" -> "woman"
            w == "children" -> "child"
            w == "their" || w == "them" -> "they"
            w.endsWith("ies") && w.length > 4 -> w.dropLast(3) + "y"
            w.endsWith("es") && w.length > 3 -> w.dropLast(2)
            w.endsWith("s") && !w.endsWith("ss") && w.length > 2 -> w.dropLast(1)
            w.endsWith("ed") && w.length > 3 -> w.dropLast(2).let { if (it.endsWith("v")) it + "e" else it }
            w.endsWith("ing") && w.length > 4 -> w.dropLast(3)
            else -> w
        }
    }
}
