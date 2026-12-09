package com.vidlingo.feature.asr

/**
 * 把标点模型输出对齐回 FA 词序列。
 *
 * 模型会在词后附 , . ! ? ;，并恢复首字母大小写。这里只做轻量对齐：
 * 词序一一匹配，标点归到前一个词；句末标点记为强制断句点。
 */
object PunctuationCueSplitter {

    data class Result(
        val words: List<AlignedWord>,
        /** 词下标（含）：该词后必须断句。 */
        val breaks: Set<Int>,
    )

    private val TOKEN = Regex("[A-Za-z']+|[.,!?;:]")
    private val SENTENCE_END = setOf('.', '!', '?', ';')

    fun apply(words: List<AlignedWord>, punctuated: String): Result {
        if (words.isEmpty() || punctuated.isBlank()) return Result(words, emptySet())
        val tokens = TOKEN.findAll(punctuated).map { it.value }.toList()
        val wordTokens = tokens.mapIndexedNotNull { i, t ->
            if (t.firstOrNull()?.isLetter() == true) i to t else null
        }
        val out = ArrayList<AlignedWord>(words.size)
        val breaks = HashSet<Int>()
        var cursor = 0
        for (i in words.indices) {
            val source = normalize(words[i].text)
            var match = -1
            while (cursor < wordTokens.size) {
                val (idx, token) = wordTokens[cursor]
                if (normalize(token) == source) {
                    match = cursor
                    break
                }
                cursor++
            }
            if (match < 0) {
                out += words[i]
                continue
            }
            val (tokenIndex, token) = wordTokens[match]
            val end = if (match + 1 < wordTokens.size) wordTokens[match + 1].first else tokens.size
            val trailing = tokens.subList(tokenIndex + 1, end).joinToString("")
            out += words[i].copy(text = token + trailing)
            if (trailing.any { it in SENTENCE_END }) breaks += i
            cursor = match + 1
        }
        return Result(out, breaks)
    }

    private fun normalize(s: String): String =
        s.lowercase().filter { it.isLetter() || it == '\'' }
}
