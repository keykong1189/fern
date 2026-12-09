package com.vidlingo.feature.asr

/**
 * 纯字面规整：只做大小写与标点形状整理，不删词、不查词表、不做断句决策。
 *
 * 假句号/假问号的删除已在 SpeakerAwareCueBuilder 切句前按物理停顿判定完成；
 * 这里只处理显示层：
 *   1. 句号后紧跟单字母词（I / a）→ 降级为逗号
 *   2. 回应词后的句号 → 逗号
 *   3. 全小写后重做句首 / pronoun I 大写；? ! 保留
 *   4. 句尾逗号删除
 */
object PunctuationNormalizer {

    private val WORD = Regex("[A-Za-z][A-Za-z']*")

    fun clean(text: String): String {
        if (text.isBlank()) return text
        var s = text.trim()

        // 1) 句号后紧跟单字母词 → 逗号（stuff. I → stuff, I）
        s = s.replace(Regex("""([.!?])\s+([A-Za-z])\b""")) { m ->
            val punct = m.groupValues[1]
            val word = m.groupValues[2]
            if (punct == "." && word.length == 1) ", $word" else "$punct $word"
        }

        // 2) 回应词后的句号 → 逗号（All right. Birthday → All right, birthday）
        s = s.replace(Regex("""(?i)\b(all right|okay|well|yes|no|right|what|sure)\.\s+""")) { m ->
            "${m.groupValues[1]}, "
        }

        // 3) 全小写，再重做句首 / pronoun I 大写
        s = s.lowercase()
        s = WORD.replace(s) { m ->
            val w = m.value
            var p = m.range.first - 1
            while (p >= 0 && s[p] == ' ') p--
            val prev = s.getOrNull(p)
            val boundary = p < 0 || prev == '.' || prev == '!' || prev == '?'
            when {
                w == "i" -> "I"
                boundary -> w.replaceFirstChar { it.uppercase() }
                else -> w
            }
        }

        // 4) 句尾逗号删除
        s = s.replace(Regex(""",\s*$"""), "")
        return s
    }
}
