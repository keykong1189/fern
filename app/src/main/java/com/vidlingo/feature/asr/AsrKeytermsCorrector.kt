package com.vidlingo.feature.asr

/**
 * 专名本地校正：Moonshine 0.1.6 的 native keyterms/context 接口在 base-en 上返回错误，
 * 改在识别文本上做保守校正。纯本地、无网络、无新依赖。
 *
 * 只做四类安全替换：忽略大小写完全一致、前缀扩展（morrison→Morris）、
 * 仅 t/d、s/z 互换（patty→Paddy）、短词（3~4 字母）严格单字母清浊互换（hit→hid）。
 * 带撇号的词（所有格）不碰，避免误伤正常词汇。
 */
object AsrKeytermsCorrector {
    private val Word = Regex("""\b[A-Za-z']+\b""")

    fun apply(text: String, keyterms: List<String>): String {
        if (text.isEmpty() || keyterms.isEmpty()) return text
        var result = text
        keyterms.filter { it.length >= 3 }.forEach { term ->
            result = Word.replace(result) { match ->
                val word = match.value
                if (!word.contains('\'') && isMatch(word, term)) term else word
            }
        }
        return result
    }

    private fun isMatch(word: String, term: String): Boolean {
        val w = word.lowercase()
        val t = term.lowercase()
        if (w == t) return true
        if (w.length < 3) return false
        // 短词（3~4 字母，如 hid/hit）：只允许严格「单字母清浊互换」，
        // 多字母差异一律不碰，避免 sit/bit/his/hits/hide 等常见词被误伤。
        if (t.length in 3..4) {
            if (w.length != t.length) return false
            val diffs = (0 until w.length).filter { w[it] != t[it] }
            return diffs.size == 1 && interchangeable(w[diffs[0]], t[diffs[0]])
        }
        if (t.length < 5) return false
        // 前缀扩展：识别多出尾音（morrison → morris）。
        if (w.startsWith(t) && w.length - t.length <= 2) return true
        // 同长度、仅清浊/齿音互换：patty → paddy。
        if (w.length == t.length) {
            return (0 until w.length).all { i -> w[i] == t[i] || interchangeable(w[i], t[i]) }
        }
        return false
    }

    private fun interchangeable(a: Char, b: Char): Boolean =
        (a == 't' && b == 'd') || (a == 'd' && b == 't') ||
            (a == 's' && b == 'z') || (a == 'z' && b == 's')
}
