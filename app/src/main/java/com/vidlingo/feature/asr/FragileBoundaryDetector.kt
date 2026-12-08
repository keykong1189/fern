package com.vidlingo.feature.asr

/**
 * 通用「脆弱边界探测」——不针对任何具体视频/具体词对，基于英语封闭词类。
 *
 * 原理：英语的虚词（function words，冠词/介词/助动词/代词/连词/限定词/数词）
 * 是**封闭类**（closed class），总数约 200，不随新文本增长。这些词在语法上
 * 不能独立作句尾——若字幕行以它们结尾，读者会产生「悬置感」（two | tubs、
 * a | beautiful、very | good、in | the）。
 *
 * 因此防线不是穷举「two|tubs」这类搭配，而是判断：
 *   切点左侧的词是否「不可作句尾」。命中即脆弱，无条件推迟切分。
 *
 * 词形规则补充数词/序数（twenty-first 等），避免列举全部数词。
 */
object FragileBoundaryDetector {

    /** 不可作句尾的封闭虚词库：覆盖任意英语文本的功能词，与具体影片无关。 */
    private val NON_FINAL_WORDS: Set<String> = buildSet {
        // 冠词 / 指示词 / 物主限定词
        addAll("a an the this that these those my your his her its our their".split(' '))
        // 人称代词 / 反身代词 / 疑问代词
        addAll("i you he she it we they me him us them".split(' '))
        addAll("myself yourself himself herself itself ourselves themselves yourselves".split(' '))
        addAll("what which who whom whose when where why how".split(' '))
        // be 动词 / 助动词 / 情态动词
        addAll("be am is are was were been being".split(' '))
        addAll("have has had having do does did done".split(' '))
        addAll("can could may might must shall should will would".split(' '))
        // 介词（封闭类，含常见复合介词）
        addAll(
            "aboard about above across after against along alongside amid among around as at".split(' ') +
                "before behind below beneath beside besides between beyond by concerning despite".split(' ') +
                "down during except excluding following for from in inside into like near".split(' ') +
                "of off on onto opposite outside over past regarding round since than".split(' ') +
                "through throughout till to toward towards under underneath unlike until".split(' ') +
                "up upon versus via with within without".split(' '),
        )
        // 连词
        addAll("and but or nor yet so although though while whereas because if unless whether".split(' '))
        // 数量词 / 广义限定词 / 修饰语（single 在这里，不在数词词形规则里）
        addAll(
            "all any both each either neither every few fewer fewest less least many much".split(' ') +
                "more most no none several some such other another single".split(' '),
        )
        // 不可作句尾的程度副词 / 连接副词（very good / just went / only one）
        addAll("very just only really quite so too also still even almost already".split(' '))
        addAll("never always often sometimes usually again once well".split(' '))
        // 使役/短语引导词：part of / let the / kind of / sort of 等高频组合的
        // 第一个词绝不能作句尾（Don't let | The bed、Part | Of the whole day）。
        addAll("part let kind sort half couple lot lots plenty back front instead".split(' '))
        // 数词词根（配合词形规则覆盖 twenty-one / first 等派生形式）
        addAll(
            "one two three four five six seven eight nine ten eleven twelve thirteen".split(' ') +
                "fourteen fifteen sixteen seventeen eighteen nineteen twenty thirty forty".split(' ') +
                "fifty sixty seventy eighty ninety hundred thousand million billion".split(' '),
        )
    }

    /** 序数词后缀：first / second / twenty-first … */
    private val ORDINAL_SUFFIXES = listOf("st", "nd", "rd", "th")

    /**
     * 词形判定：是否为数词/序数（覆盖词表里没列的派生词，如 twenty-first、12th）。
     */
    private fun isNumeralForm(w: String): Boolean {
        if (w.isEmpty()) return false
        if (w.all { it.isDigit() }) return true
        // 数字+序数后缀：21st / 12th / 3rd
        val digits = w.dropLast(2)
        if (w.length >= 3 && digits.all { it.isDigit() } &&
            ORDINAL_SUFFIXES.any { w.endsWith(it) }) return true
        // 文字序数：third / ninth / twelfth / fortieth 等以 th 结尾
        if (w.length >= 4 && w.endsWith("th")) return true
        // 连字符数词：twenty-one / thirty-second
        if ('-' in w && w.split('-').all { it in NON_FINAL_WORDS || isNumeralForm(it) }) return true
        return false
    }

    /** 规范化：去标点、小写、去所有格。 */
    private fun plain(text: String): String =
        text.lowercase().filter { it.isLetter() || it == '\'' || it.isDigit() || it == '-' }
            .trimEnd('\'')

    /** 该词能否独立作句尾。false = 脆弱，切断后会产生悬置感。 */
    fun canEndCue(text: String): Boolean {
        val w = plain(text).split(' ').lastOrNull().orEmpty()
        if (w.isEmpty()) return true
        if (w in NON_FINAL_WORDS) return false
        if (isNumeralForm(w)) return false
        return true
    }

    /**
     * 切点是否脆弱：左侧词不可作句尾，且右侧是实词（字母/数字开头）。
     * 右侧若为标点或空，不构成「虚词+实词」的悬置，不算脆弱。
     */
    fun isFragile(leftText: String, rightText: String): Boolean {
        if (!canEndCue(leftText)) {
            val r = plain(rightText)
            return r.isNotEmpty() && r.first().isLetterOrDigit()
        }
        return false
    }

    /** 是否为封闭虚词（介词/冠词/助动词/代词等）。供标点清洗复用同一词库。 */
    fun isFunctionWord(text: String): Boolean = !canEndCue(text)

    /** 句尾可删的词类：介词 / 冠词 / 助动词（不含代词，代词作句尾如 "me" 是合法的）。 */
    private val DROPPABLE_AT_END = setOf(
        "a", "an", "the", "to", "of", "for", "in", "on", "at", "with", "by", "from",
        "about", "into", "over", "under", "before", "after", "between", "during",
        "through", "without", "within", "upon", "near", "as",
        "am", "is", "are", "was", "were", "be", "been", "being", "have", "has", "had",
        "do", "does", "did", "can", "could", "will", "would", "shall", "should",
        "may", "might", "must",
    )

    /** 句尾是否为可删的介词/冠词/助动词（用于标点清洗）。 */
    fun isDroppableAtEnd(text: String): Boolean {
        val w = plain(text).split(' ').lastOrNull().orEmpty()
        return w in DROPPABLE_AT_END
    }
}
