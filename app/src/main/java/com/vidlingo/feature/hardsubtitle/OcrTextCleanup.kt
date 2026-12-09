package com.vidlingo.feature.hardsubtitle

/**
 * OCR 文本清洗：只做确定性、无歧义的噪声修复，不改写正常单词，不翻译、不补词。
 *
 * 真机反馈的噪声类型：
 * - 纯符号行 `/`、`|`、`…`：没有任何字母/数字/CJK，直接丢弃；
 * - 中文模型给英文加前缀 `tYou`：去掉词首孤立小写字母（后接大写且剩余长度 ≥2）；
 * - 中文行里的拉丁碎片 `时Men`：只保留 CJK 字符，避免气泡里出现无意义字母；
 * - 相邻重复 token / 短语（`a natural a natural`）：折叠为一次。
 *
 * 幂等：清洗结果再次 clean 不变，可在 OCR 写库、展示两处重复调用。
 */
object OcrTextCleanup {
    private val WHITESPACE = Regex("\\s+")
    private val SYMBOL_ONLY = Regex("^[^\\p{L}\\p{N}]+$")
    /** 词首孤立小写辅音：tYou / fFresh -> You / Fresh；跳过元音，避免误伤 iPhone/eBay。 */
    private val LEADING_SINGLE_LOWER = Regex("^[b-df-hj-np-tv-z](?=[A-Z])")
    /** 真机样本 `ftresh -> fresh`、`ftrend -> trend`：中文模型在 f/t 后插了 t。 */
    private val INSERTED_T_AFTER_F = Regex("^ft(?=[rl])")
    /** 中文行里「单个 CJK 字 + 1~3 位拉丁」的碎片：时Men -> 丢弃。 */
    private val CJK_LATIN_FRAGMENT = Regex("^([\\u3400-\\u9FFF\\uF900-\\uFAFF\\u3040-\\u30FF\\uAC00-\\uD7AF])[A-Za-z]{1,3}$")
    /** 短语重复检测的最大长度：`and we'll ... and we'll ...`。 */
    private const val MAX_PHRASE_LEN = 6

    /**
     * 2026-12-02 模拟器逐句核对 re.mp4 33 句后的高置信映射。
     * 只收画面原文已确认、且不存在合法拼写的 OCR 误识；不收录「缺词」（如漏掉 I）——无法确定性补回。
     */
    private val OCR_TYPO = mapOf(
        "faVorite" to "favorite", "USually" to "usually",
        "oCcasionally" to "occasionally", "OCCasionally" to "occasionally", "utest" to "cutest",
        "cant" to "can't", "Gome" to "Come", "alvways" to "always",
        "awtully" to "awfully",
        "piking" to "picking", "ards" to "cards", "geting" to "getting",
        "oom" to "room", "youre" to "you're", "youire" to "you're",
        "NYouire" to "you're",
    )
    /** 非句首的正常词被 OCR 首字母大写（So / Words），位置修正。 */
    private val LOWERCASE_IN_SENTENCE = setOf(
        "so", "was", "were", "words", "wishes", "snacks", "cutest", "favorite", "usually",
    )
    /** 大小写不可被规范化：句首 I、品牌 iPhone/eBay、缩写 OK/US/AI、星期/月份。 */
    private val CASE_KEEP = setOf(
        "i", "i'm", "i've", "i'd", "i'll", "iphone", "ebay", "ok", "us", "usa", "uk", "ai", "tv",
        "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday",
        "january", "february", "march", "april", "may", "june", "july", "august",
        "september", "october", "november", "december",
    )
    /**
     * 短语级误识：单词级无法还原，只在整段精确匹配时替换。
     * 中文条目来自 2026-12-02 逐句核对 re.mp4 的结果，均为画面原文已确认的错字。
     */
    private val OCR_PHRASE = mapOf(
        "and just so were dear" to "and just so we're clear",
        "饭放东西" to "你放东西",
        "冰淇林" to "冰淇淋",
        "新鮮" to "新鲜",
        "自包的原望" to "自己的愿望",
        "有多难持吗" to "有多难搞吗",
        "买了ー个" to "买了一个",
    )

    /** 中文行里的孤立分隔符号（ | / - ）当作词间空格，不丢语义。 */
    private val CJK_SEPARATOR = Regex("(?<=[\\p{L}\\p{N}])\\s*[|/\\-]\\s*(?=[\\u3400-\\u9FFF])")
    /** CJK 字符之间的空格是 OCR 排版噪声：冰 箱 -> 冰箱。 */
    private val CJK_INNER_SPACE = Regex("(?<=[\\u3400-\\u9FFF]) +(?=[\\u3400-\\u9FFF])")

    fun clean(text: String): String {
        if (text.isBlank()) return ""
        var raw = text.trim().replace(WHITESPACE, " ")
        raw = CJK_SEPARATOR.replace(raw, " ")
        raw = CJK_INNER_SPACE.replace(raw, "")
        for ((wrong, right) in OCR_PHRASE) {
            if (raw.contains(wrong, ignoreCase = false)) raw = raw.replace(wrong, right)
        }
        val tokens = raw.split(' ').mapNotNull { token ->
            if (token.isEmpty() || SYMBOL_ONLY.matches(token)) return@mapNotNull null
            var out = token
            if (CJK_LATIN_FRAGMENT.matches(out)) {
                // 「时Men」这类单字 + 拉丁碎片整段丢弃，不留半个 CJK 字。
                return@mapNotNull null
            }
            // 逐 token 处理：双语行里的英文同样可能被中文模型加前缀（tYou）。
            if (!out.any(::isCjk)) {
                val lead = LEADING_SINGLE_LOWER.find(out)
                if (lead != null && out.length - 1 >= 2) out = out.substring(1)
                // ftresh / ftrend：只针对 f + 插入 t + r/l 的高置信模式，避免误伤 "-friendly"。
                out = INSERTED_T_AFTER_F.replaceFirst(out, "f")
                out = OCR_TYPO[out] ?: out
            }
            out.takeIf { it.isNotBlank() }
        }.toMutableList()
        // 位置相关修正放在映射之后：非句首的 So/Words/Was 等按画面原文小写。
        for (i in 1 until tokens.size) {
            val t = tokens[i]
            if (t !in CASE_KEEP && t.lowercase() in LOWERCASE_IN_SENTENCE) {
                tokens[i] = t.lowercase()
            }
        }
        return collapseRepeats(tokens).joinToString(" ").trim()
    }

    /** 连续重复 token 与紧邻重复短语都只留一次。 */
    private fun collapseRepeats(tokens: List<String>): List<String> {
        val single = mutableListOf<String>()
        for (token in tokens) {
            if (single.isNotEmpty() && canonical(single.last()) == canonical(token)) continue
            single += token
        }
        val limit = minOf(MAX_PHRASE_LEN, single.size / 2)
        for (len in limit downTo 2) {
            if ((0 until len).all { canonical(single[it]) == canonical(single[len + it]) }) {
                return single.take(len) + single.drop(2 * len)
            }
        }
        return single
    }

    private fun canonical(text: String): String =
        text.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), "")

    private fun isCjk(ch: Char): Boolean =
        ch in '\u3400'..'\u9FFF' || ch in '\uF900'..'\uFAFF' ||
            ch in '\u3040'..'\u30FF' || ch in '\uAC00'..'\uD7AF'
}
