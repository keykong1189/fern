package com.vidlingo.feature.asr

/**
 * 端侧标点模型输出规整（K70 re.mp4 真机瑕疵修复）。
 *
 * 问题：
 *   - `keep your stuff. I` —— 句号后被截断的小写词被模型误大写，应降级为逗号
 *   - `All right. Birthday girl` —— 回应词后的句号应为逗号
 *   - `What I didn't say Anything wrong` —— 句中实词被误大写
 *
 * 策略：
 *   1. 句号后紧跟单字母词（I / a）→ 降级为逗号
 *   2. 回应词（all right / okay / well / yes / no / what / right）后的句号 → 降级为逗号
 *   3. 非句首单词强制小写，再用正则重做句首/ pronoun I 大写
 *   4. `?` `!` 保留，其后仍视为句首
 */
object PunctuationNormalizer {

    private val RESPONSE_PHRASES = listOf(
        "all right", "okay", "well", "yes", "no", "right", "what", "sure",
    )

    private val WORD = Regex("[A-Za-z][A-Za-z']*")

    fun clean(text: String): String {
        if (text.isBlank()) return text
        var s = text.trim()

        // 1) 句号后紧跟单字母词 → 逗号（例：stuff. I → stuff, I）
        s = s.replace(Regex("""([.!?])\s+([A-Za-z])\b""")) { m ->
            val punct = m.groupValues[1]
            val word = m.groupValues[2]
            if (punct == "." && word.length == 1) ", $word" else "$punct $word"
        }

        // 2) 回应词后的句号 → 逗号（例：All right. Birthday → All right, birthday）
        s = s.replace(Regex("""(?i)\b(all right|okay|well|yes|no|right|what|sure)\.\s+""")) { m ->
            val phrase = m.groupValues[1]
            "$phrase, "
        }

        // 2b) 脆弱词后的标点直接删掉（To, the heart → To the heart；Are I. → Are I）。
        //     标点模型在虚词后乱加标点会制造视觉断层，这些词本就不能作句尾。
        s = dropPunctuationAfterFragileWords(s)

        // 2c) 逗号后紧跟介词/冠词 → 删逗号（Welcome to, ask → Welcome to ask）
        s = s.replace(Regex("""(?i),\s+(the|a|an|to|of|in|on|at|for|with)\b""")) { m ->
            " " + m.groupValues[1]
        }

        // 2d) 语法级清洗：标点切在虚词（介词/冠词/助动词）前 → 删标点。
        //     use? I → use I；to your? Question → to your Question。
        s = dropPunctuationBeforeFunctionWords(s)
        // 2e) 助动词缩写/let's 后的逗号 → 删（I don't, know → I don't know）
        s = s.replace(Regex("""(?i)(\b\w+n't|\blet's|\bcan't|\bwon't),\s+""")) { it.groupValues[1] + " " }
        // 2f) 句尾逗号 / 句尾介词 → 删
        s = s.replace(Regex(""",\s*$"""), "")
        s = dropTrailingPreposition(s)

        // 3) 全部小写，然后重做句首大写 + pronoun I 大写
        s = s.lowercase()
        // 句首：字符串开头 或 句末标点（. ! ?）后
        s = WORD.replace(s) { m ->
            val w = m.value
            val start = m.range.first
            // 回看跳过空格：". birthday" 也应视为句首
            var p = start - 1
            while (p >= 0 && s[p] == ' ') p--
            val prev = s.getOrNull(p)
            val boundary = p < 0 || prev == '.' || prev == '!' || prev == '?'
            when {
                w == "i" -> "I"                       // pronoun 恒大写
                boundary -> w.replaceFirstChar { it.uppercase() }
                else -> w
            }
        }
        return s
    }

    /**
     * 脆弱词（介词/冠词/助动词/代词）后的 `,` `.` `?` 一律删除。
     * 逐个 token 处理：词 + 紧跟的标点；若词不可作句尾则去掉标点。
     */
    /** 标点后紧跟虚词（介词/冠词/助动词）→ 删标点，保留词。 */
    private fun dropPunctuationBeforeFunctionWords(text: String): String {
        val token = Regex("""([.,!?])\s+([A-Za-z][A-Za-z']*)""")
        return token.replace(text) { m ->
            val punct = m.groupValues[1]
            val word = m.groupValues[2]
            if (FragileBoundaryDetector.isFunctionWord(word)) " $word" else m.value
        }
    }

    /** 句尾介词（... come for / ... switch off）→ 删掉介词。 */
    private fun dropTrailingPreposition(text: String): String {
        val m = Regex("""(.*\s)([A-Za-z]+)([.,!?]*)\s*$""").find(text) ?: return text
        val word = m.groupValues[2]
        val ending = m.groupValues[3]
        // ? / ! 结尾是合法疑问句（you like?），保留；只删逗号/句号结尾的悬置介词
        if (ending.contains('?') || ending.contains('!')) return text
        return if (FragileBoundaryDetector.isDroppableAtEnd(word)) {
            m.groupValues[1].trimEnd() + ending.replace(",", "")
        } else {
            text
        }
    }

    private fun dropPunctuationAfterFragileWords(text: String): String {
        val token = Regex("""([A-Za-z][A-Za-z']*)([.,?])(?=\s|$)""")
        return token.replace(text) { m ->
            val word = m.groupValues[1]
            val punct = m.groupValues[2]
            // 虚词后的逗号/句号/问号都删（your? Question → your question）；
            // 但句末问号（you like?）是合法疑问语气，保留。
            val atEnd = m.range.endInclusive == text.lastIndex
            if (!FragileBoundaryDetector.canEndCue(word) && !(atEnd && punct == "?")) {
                word
            } else {
                m.value
            }
        }
    }
}
