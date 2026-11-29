package com.vidlingo.feature.analysis

import com.vidlingo.core.mastery.CefrLexicon

/**
 * v2.5 离线基础模式：不联网、不编造中文释义，只按本地 CEFR 词表给出词级标注。
 * 词表未收录的词不输出，避免误导。完整释义/翻译仍需联网或缓存。
 */
object LocalAnalysisFallback {
    private val WORD = Regex("[A-Za-z][A-Za-z'’\\-]{1,}")

    fun analyze(sentence: String, lexicon: CefrLexicon, maxWords: Int = 4): AnalysisResult {
        val seen = LinkedHashSet<String>()
        val words = WORD.findAll(sentence)
            .map { it.value.lowercase().trim('\'', '’') }
            .filter { it.length >= 3 && seen.add(it) }
            .mapNotNull { word ->
                lexicon.levelOf(word)?.let { level ->
                    WordInfo(
                        word = word,
                        pos = "",
                        meaning = "CEFR ${level.name} 等级词（离线基础模式，中文释义需联网）",
                        example = "",
                        ipa = "",
                    )
                }
            }
            .sortedByDescending { it.word.length }
            .take(maxWords)
            .toList()
        val level = words.firstOrNull()?.meaning?.substringAfter("CEFR ")?.substringBefore(" ")
            ?: "未知"
        return AnalysisResult(
            translation = "（离线基础模式：无网络，未提供中文翻译）",
            level = level,
            words = words,
            phrases = emptyList(),
            grammar = emptyList(),
            pron = Pronunciation("", ""),
            note = "离线基础模式：仅显示本地 CEFR 词表等级，联网后可获取完整释义。",
        )
    }
}
