package com.vidlingo.core.text

/** 自研轻量英文分词；规则变更时递增 TOKENIZER_VERSION 触发重算。 */
object EnglishTokenizer {
    const val TOKENIZER_VERSION = 2
    private val TOKEN = Regex("[A-Za-z]+(?:'[A-Za-z]+)?")
    private val VOWELS = setOf('a', 'e', 'i', 'o', 'u')

    /** 缩写展开：还原到词典收录的词根。 */
    private val CONTRACTIONS = mapOf(
        "can't" to "can", "cannot" to "can", "won't" to "will",
        "don't" to "do", "doesn't" to "do", "didn't" to "do",
        "isn't" to "be", "aren't" to "be", "wasn't" to "be", "weren't" to "be",
        "haven't" to "have", "hasn't" to "have", "hadn't" to "have",
        "couldn't" to "can", "wouldn't" to "will", "shouldn't" to "should",
        "mustn't" to "must", "needn't" to "need",
        "i'm" to "i", "i've" to "i", "i'd" to "i", "i'll" to "i",
        "you're" to "you", "you've" to "you", "you'd" to "you", "you'll" to "you",
        "we're" to "we", "we've" to "we", "we'd" to "we", "we'll" to "we",
        "they're" to "they", "they've" to "they", "they'd" to "they", "they'll" to "they",
        "he's" to "he", "she's" to "she", "it's" to "it",
        "that's" to "that", "there's" to "there", "here's" to "here",
        "what's" to "what", "who's" to "who", "let's" to "let",
    )

    /**
     * 不规则变形 + 常见派生词，统一归一化入口。
     * 原 CefrLexicon 的私有 irregular 表迁到这里，避免两套规则各自漂移。
     */
    private val IRREGULAR = mapOf(
        "went" to "go", "gone" to "go", "was" to "be", "were" to "be", "been" to "be",
        "had" to "have", "did" to "do", "said" to "say", "took" to "take", "made" to "make",
        "came" to "come", "got" to "get", "left" to "leave", "felt" to "feel", "kept" to "keep",
        "bought" to "buy", "brought" to "bring", "men" to "man", "women" to "woman",
        "children" to "child", "feet" to "foot", "teeth" to "tooth", "better" to "good",
        "best" to "good", "worse" to "bad", "their" to "they", "them" to "they",
        "hid" to "hide", "spent" to "spend", "saw" to "see", "seen" to "see",
        "ate" to "eat", "eaten" to "eat", "drank" to "drink", "drunk" to "drink",
        "flew" to "fly", "flown" to "fly", "wrote" to "write", "written" to "write",
        "taught" to "teach", "sold" to "sell", "found" to "find", "told" to "tell",
        "thought" to "think", "caught" to "catch", "began" to "begin", "begun" to "begin",
        "cutest" to "cute", "prettiest" to "pretty", "awfully" to "awful", "fewer" to "few",
        "observed" to "observe", "distant" to "distance", "preserved" to "preserve",
        "debated" to "debate", "reluctantly" to "reluctant", "abandoned" to "abandon",
        "mysterious" to "mystery", "memorized" to "memorize", "flourished" to "flourish",
        "neglected" to "neglect", "examined" to "examine", "cultivated" to "cultivate",
        "unfamiliar" to "familiar", "crops" to "crop", "farmers" to "farmer",
        "wildflowers" to "wildflower", "pathway" to "path",
    )

    fun tokenize(text: String): List<String> =
        TOKEN.findAll(text.lowercase()).map { it.value }.toList()

    /** 词形归一：返回单一最佳词根，供词频聚合使用。 */
    fun normalize(word: String): String {
        val w = word.lowercase().trim().trim('\'', '"')
        CONTRACTIONS[w]?.let { return it }
        IRREGULAR[w]?.let { return it }
        return when {
            w.endsWith("ies") && w.length > 4 -> w.dropLast(3) + "y"
            w.endsWith("es") && w.length > 3 -> w.dropLast(2)
            w.endsWith("s") && !w.endsWith("ss") && w.length > 2 -> w.dropLast(1)
            w.endsWith("ed") && w.length > 3 -> singleEdStem(w)
            w.endsWith("ing") && w.length > 4 -> singleIngStem(w)
            else -> w
        }
    }

    /**
     * 查词候选：原词 + 所有可能词根，按优先级排列。
     * 词典/CEFR 逐级查表，任一命中即可，避免单一规则还原失败就判"查不到"。
     */
    fun candidates(word: String): List<String> {
        val w = word.lowercase().trim().trim('\'', '"')
        val out = linkedSetOf<String>()
        out += w
        CONTRACTIONS[w]?.let { out += it }
        IRREGULAR[w]?.let { out += it }
        if (w.endsWith("ies") && w.length > 4) out += w.dropLast(3) + "y"
        if (w.endsWith("es") && w.length > 3) out += w.dropLast(2)
        if (w.endsWith("s") && !w.endsWith("ss") && w.length > 2) out += w.dropLast(1)
        if (w.endsWith("ed") && w.length > 3) out += edStems(w)
        if (w.endsWith("ing") && w.length > 4) out += ingStems(w)
        if (w.endsWith("ly") && w.length > 3) out += w.dropLast(2)
        return out.toList()
    }

    private fun singleEdStem(w: String): String {
        val st = w.dropLast(2)
        if (st.length > 2 && st.last() == st[st.length - 2] && st.last() !in VOWELS) {
            return st.dropLast(1)
        }
        return if (st.endsWith("v")) st + "e" else st
    }

    private fun singleIngStem(w: String): String {
        val st = w.dropLast(3)
        if (st.length > 2 && st.last() == st[st.length - 2] && st.last() !in VOWELS) {
            return st.dropLast(1)
        }
        return st
    }

    private fun edStems(w: String): List<String> {
        val st = w.dropLast(2)
        val out = mutableListOf<String>()
        if (st.length > 2 && st.last() == st[st.length - 2] && st.last() !in VOWELS) {
            out += st.dropLast(1)
        }
        out += st
        out += st + "e"
        return out.distinct()
    }

    private fun ingStems(w: String): List<String> {
        val st = w.dropLast(3)
        val out = mutableListOf<String>()
        if (st.length > 2 && st.last() == st[st.length - 2] && st.last() !in VOWELS) {
            out += st.dropLast(1)
        }
        out += st
        out += st + "e"
        return out.distinct()
    }
}
