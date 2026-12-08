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
}
