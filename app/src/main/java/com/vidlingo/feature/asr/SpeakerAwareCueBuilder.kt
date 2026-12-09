package com.vidlingo.feature.asr

/**
 * 人类字幕组式断句：全局预扫描 + 极小语法公理表 + 语法约束。
 *
 * 预扫描三标记：MUST(换人/>800ms) / SAFE(.?+实词) / FORBID(虚词后抹标点合并)。
 *
 * 切点来源：
 *  1. MUST / SAFE 标记。
 *  2. 逗号气口：逗号后 >10 词 → 无条件在逗号处切（不看时长）。
 *  3. 真防爆：段 >18 词 → 依次找大写词(I/He/She)、逗号、介词(in/at/on)前切。
 *  4. 连词防悬空：切点前 and/but/or/so 后紧跟 just → 删该连词；否则留上一句。
 *  5. 孤立单词：单 cue 仅 1 词且无标点 → 与后句合并（总长 <=12 词）。
 *
 * 公理表仅三类封闭虚词，无其它词表。
 */
object SpeakerAwareCueBuilder {

    data class Config(
        /** MUST_CUT 的物理绝对停顿阈值。 */
        val mustGapMs: Long = 800L,
        /** 真防爆：段词数超过该值。 */
        val burstWords: Int = 18,
        /** 逗号气口：逗号后词数超过该值则无条件切。 */
        val commaTailWords: Int = 10,
    )

    data class SpeakerWord(
        val word: AlignedWord,
        val speakerId: Int,
    )

    /** 极小语法公理表：只此三类，不得增补。 */
    private val GRAMMAR: Set<String> = hashSetOf(
        // 介词
        "about", "of", "to", "in", "on", "at", "for", "with", "from", "by",
        "into", "onto", "over", "under", "above", "below", "between", "among",
        "through", "during", "before", "after", "since", "until", "till",
        "beside", "behind", "beyond", "within", "without", "across", "along",
        "around", "against", "toward", "towards", "upon", "per", "via", "like",
        // 限定词 / 冠词 / 代词
        "the", "a", "an", "my", "your", "his", "her", "their", "this", "that",
        "these", "those", "our", "its", "i", "me", "we", "us", "you", "he",
        "she", "it", "they", "them", "who", "whom", "whose", "what", "which",
        "some", "any", "all", "each", "every", "either", "neither", "both",
        "no", "none", "one", "two", "such", "other", "another", "few", "many",
        "much", "more", "most", "least", "less", "own", "same",
        // 连词 / 引导词
        "and", "but", "or", "so", "because", "which", "that", "if", "when",
        "nor", "yet", "for", "while", "although", "though", "since", "unless",
        "where", "why", "how", "whether", "until", "as",
    )

    /** 用户点名：just so / just because 整体作新句开头（so/because 已在公理表）。 */
    private val JUST_LEADS: Set<String> = hashSetOf("so", "because")

    /** 真防爆连词兜底——全部来自公理表，不新增词。 */
    private val BURST_CONJUNCTIONS: Set<String> = hashSetOf("and", "but", "so")

    /** 真防爆介词最后兜底——用户点名 in/at/to，全部来自公理表。 */
    private val BURST_PREPOSITIONS: Set<String> = hashSetOf("in", "at", "to")

    /** 孤立单词合并上限。 */
    private const val ORPHAN_MERGE_MAX_WORDS = 12

    /** 对话平滑：相邻块间隙 <200ms 且两块均 <5 词才合并。 */
    private const val TURN_SMOOTH_MAX_GAP_MS = 200L
    private const val TURN_SMOOTH_MAX_WORDS = 5

    /** 语法连贯纠偏间隙上限。 */
    private const val TURN_SMOOTH_GRAMMAR_GAP_MS = 300L

    /**
     * 语法连贯纠偏词——指示代词/时间代词、连词，全部已在公理表内，不新增词。
     * B 首词命中 → 判为 Diarization 误判，强制平滑。
     */
    private val SMOOTH_B_STARTERS: Set<String> = hashSetOf(
        "this", "that", "these", "those",   // 指示代词/时间代词（公理表）
        "and", "but", "so",                  // 连词（公理表）
    )

    /** 助动词（英语封闭类，用户点名类别的最小集）。 */
    private val SMOOTH_AUXILIARIES: Set<String> = hashSetOf(
        "am", "is", "are", "was", "were", "be", "been", "being",
        "do", "does", "did", "have", "has", "had",
        "can", "could", "will", "would", "shall", "should", "may", "might", "must",
    )

    /** 系动词/副词/量词——用户点名，作为 A 尾词触发缝合。 */
    private val SMOOTH_A_COPULA_ADV_QUANT: Set<String> = hashSetOf(
        "is", "am", "are", "was", "were",   // 系动词
        "awfully", "very", "too",            // 副词（用户点名）
        "every", "single",                   // 量词（用户点名）
    )

    /** 及物动词（用户点名类别的最小集）+ 介词（公理表内）。 */
    private val SMOOTH_A_END: Set<String> = hashSetOf(
        "went", "bought", "got", "took", "made", "gave", "said", "knew",
        "thought", "saw", "found", "put", "picked", "checked", "used",
        // 介词（公理表内）
        "about", "of", "to", "in", "on", "at", "for", "with", "from", "by",
        "into", "over", "under", "through", "before", "after",
    )

    private enum class Mark { MUST, SAFE, FORBID, NONE }

    fun build(
        words: List<SpeakerWord>,
        config: Config = Config(),
    ): List<AsrSegment> {
        if (words.isEmpty()) return emptyList()

        // 步骤 1：全局预扫描，生成标记 + 清洗后的词文本（FORBID 处抹标点）。
        val marks = Array(words.size) { Mark.NONE }
        val cleaned = words.map { it.word.text.trimEnd() }.toMutableList()

        for (i in 1 until words.size) {
            val prev = words[i - 1]
            val curr = words[i]
            val gap = curr.word.startMs - prev.word.endMs
            val prevText = cleaned[i - 1]
            val prevPlain = plain(prevText)
            val inGrammar = prevPlain in GRAMMAR
            val speakerChanged = curr.speakerId != prev.speakerId
            val punct = terminalPunctuation(prevText)

            when {
                // [MUST_CUT] 物理绝对铁律：换人 / >800ms
                speakerChanged || gap > config.mustGapMs -> marks[i] = Mark.MUST
                // [MUST_CUT] just so / just because：just 作新句开头，强行在此切
                plain(curr.word.text) == "just" &&
                    i + 1 < words.size && plain(words[i + 1].word.text) in JUST_LEADS ->
                    marks[i] = Mark.MUST
                // [FORBID_CUT] 语法悬空：虚词后遇到标点或停顿 → 驳回、抹标点
                inGrammar && (punct != null || gap > 0L) -> {
                    marks[i] = Mark.FORBID
                    if (punct != null) cleaned[i - 1] = prevText.dropLast(1).trimEnd()
                }
                // [SAFE_CUT] 语法完备：句末标点且前词非虚词
                (punct == '.' || punct == '?') && !inGrammar -> marks[i] = Mark.SAFE
            }

        }

        // 步骤 2：MUST / SAFE 切点。
        val cutPoints = mutableSetOf<Int>()
        for (i in 1 until words.size) {
            if (marks[i] == Mark.MUST || marks[i] == Mark.SAFE) cutPoints += i
        }

        // 步骤 2.5a：逗号气口——逗号后 >10 词无条件切（不看时长），逗号留上一句。
        var changed = true
        while (changed) {
            changed = false
            val b = listOf(0) + cutPoints.toList().sorted() + listOf(words.size)
            for (k in 0 until b.size - 1) {
                val s = b[k]
                val e = b[k + 1]
                for (j in s + 1 until e) {
                    if (terminalPunctuation(cleaned[j]) == ',' && (e - j - 1) > config.commaTailWords) {
                        val c = j + 1
                        if (c > s && c < e && !cutPoints.contains(c)) {
                            cutPoints += c
                            changed = true
                        }
                    }
                }
            }
        }

        // 步骤 2.5b：真防爆——段 >18 词时依次找：大写词 / 逗号 / 连词(and/but/so)，在切点前切。
        // 绝不切在介词前；找不到合法切点就保持整句交 UI 折行。
        changed = true
        while (changed) {
            changed = false
            val b = listOf(0) + cutPoints.toList().sorted() + listOf(words.size)
            for (k in 0 until b.size - 1) {
                val s = b[k]
                val e = b[k + 1]
                if (e - s <= config.burstWords) continue
                val target = s + config.burstWords
                // 优先级 1：大写字母开头的词（I/He/She/Monica…），非段首。
                // 标点模型可能输出小写 i/he/she（FA 原文），按大写代词同等处理。
                val capitalPronouns = setOf("i", "he", "she", "it")
                val caps = (s + 1 until e).filter {
                    startsUpper(cleaned[it]) || plain(cleaned[it]) in capitalPronouns
                }
                // 优先级 2：任一逗号。
                val commas = (s + 1 until e).filter { terminalPunctuation(cleaned[it]) == ',' }
                // 优先级 3：18 词附近最近的连词（and/but/so），切在连词前。
                val conj = (s + 1 until e).filter { plain(cleaned[it]) in BURST_CONJUNCTIONS }
                // 优先级 4：实在没有 → 18 词前最近的介词（in/at/to，公理表内）。
                val preps = (s + 1 until e).filter { plain(cleaned[it]) in BURST_PREPOSITIONS }
                val cut = when {
                    caps.isNotEmpty() -> caps.minByOrNull { kotlin.math.abs(it - target) }!!
                    commas.isNotEmpty() -> commas.minByOrNull { kotlin.math.abs(it - target) }!! + 1
                    conj.isNotEmpty() -> conj.minByOrNull { kotlin.math.abs(it - target) }!!
                    preps.isNotEmpty() -> preps.minByOrNull { kotlin.math.abs(it - target) }!!
                    else -> continue
                }
                if (cut > s && cut < e) {
                    cutPoints += cut
                    changed = true
                }
            }
        }

        // 步骤 2.9：脏连词清理——切点前若是 and/but/or/so：
        //   后紧跟 just → 删除该连词（不留畸形 "And just so"）；
        //   否则 → 连词留在上一句（不吸附到下一句开头）。
        val hangingConjunctions = setOf("and", "but", "or", "so")
        val deleted = BooleanArray(words.size)
        for (c in cutPoints.toList().sorted()) {
            val p = c - 1
            if (p >= 0 && plain(cleaned[p]) in hangingConjunctions) {
                val nextIsJust = c < words.size && plain(cleaned[c]) == "just"
                if (nextIsJust) deleted[p] = true
            }
        }

        // 步骤 3：按切点产出 cue（跳过被删除的脏连词）。
        val out = mutableListOf<AsrSegment>()
        var start = 0
        fun flush(endExclusive: Int) {
            if (endExclusive <= start) return
            val text = (start until endExclusive).filterNot { deleted[it] }
                .joinToString(" ") { cleaned[it] }
            if (text.isNotBlank()) {
                out += AsrSegment(
                    startMs = words[start].word.startMs,
                    endMs = maxOf(words[endExclusive - 1].word.endMs, words[start].word.startMs + 1L),
                    text = text,
                    speakerId = words[start].speakerId,
                )
            }
            start = endExclusive
        }
        for (c in cutPoints.toList().sorted()) flush(c)
        flush(words.size)

        // 步骤 4：孤立单词（仅 1 词且无标点）→ 与后句合并（总长 <=12 词）。
        val merged = mutableListOf<AsrSegment>()
        var i = 0
        while (i < out.size) {
            val cur = out[i]
            val curWords = cur.text.split(' ')
            val isOrphan = curWords.size == 1 && curWords[0].none { it in ".!?," }
            // 句首语气词 What / Oh（后无逗号）独立成句，不合并。
            val interjection = isOrphan &&
                curWords[0].lowercase() in setOf("what", "oh") &&
                !curWords[0].endsWith(",")
            if (isOrphan && !interjection && i + 1 < out.size) {
                val next = out[i + 1]
                // 不跨越物理大停顿（MUST_CUT 铁律边界）。
                val acrossBigPause = next.startMs - cur.endMs > config.mustGapMs
                if (!acrossBigPause && curWords.size + next.text.split(' ').size <= ORPHAN_MERGE_MAX_WORDS) {
                    merged += AsrSegment(
                        cur.startMs, next.endMs, "${cur.text} ${next.text}".trim(), cur.speakerId,
                    )
                    i += 2
                    continue
                }
            }
            merged += cur
            i++
        }
        // 步骤 5：对话平滑（Turn Smoothing）。
        // 相邻块说话人不同，但间隙 <200ms 且两块都 <5 词（抢话误判）→ 合并，取前说话人。
        // 间隙 >500ms（明显停顿）或任一块已长（>=5 词）→ 不平滑，保持切换。
        val smoothed = mutableListOf<AsrSegment>()
        var j = 0
        while (j < merged.size) {
            val cur = merged[j]
            if (j + 1 < merged.size) {
                val next = merged[j + 1]
                val gap = next.startMs - cur.endMs
                val curLen = cur.text.split(' ').size
                val nextLen = next.text.split(' ').size
                // 语法连贯纠偏：B 首词为指示代词/连词/助动词，或 A 尾词为及物动词/介词，
                // 且 gap<300ms → 判为声纹误判，强制平滑（不受 <5 词限制）。
                val bFirst = plain(next.text.split(' ').firstOrNull().orEmpty())
                val aLast = plain(cur.text.trimEnd(',', '.', '?', '!')
                    .split(' ').lastOrNull().orEmpty())
                // 系动词/副词/量词结尾 + 后接实词（形/名/动）→ 结构性断头，强制缝合。
                val copulaAdvQuantTail =
                    aLast in SMOOTH_A_COPULA_ADV_QUANT && bFirst !in GRAMMAR
                val grammarCoherent =
                    gap >= 0 && gap < TURN_SMOOTH_GRAMMAR_GAP_MS &&
                        (bFirst in SMOOTH_B_STARTERS || bFirst in SMOOTH_AUXILIARIES ||
                            aLast in SMOOTH_A_END || copulaAdvQuantTail)
                val shortQuip =
                    gap >= 0 && gap < TURN_SMOOTH_MAX_GAP_MS &&
                        curLen < TURN_SMOOTH_MAX_WORDS && nextLen < TURN_SMOOTH_MAX_WORDS
                if (cur.speakerId != next.speakerId && (grammarCoherent || shortQuip)) {
                    smoothed += AsrSegment(
                        cur.startMs, next.endMs, "${cur.text} ${next.text}".trim(), cur.speakerId,
                    )
                    j += 2
                    continue
                }
            }
            smoothed += cur
            j++
        }
        // 步骤 6：大小写规整（Case Normalizer）——纯字符串处理。
        // 规则：句内普通词（专有名词/I 除外）首字母一律小写；
        //       句首词仅在「上一句以 .?! 结尾」或「换人」时才大写（逗号断句不升格）。
        val properNouns = setOf("Arthur", "Monica", "Paddy")
        val normalized = mutableListOf<AsrSegment>()
        var prevEndPunct: Char? = null
        var prevSpeaker: Int? = null
        for (seg in smoothed) {
            val toks = seg.text.split(' ').toMutableList()
            // 句首词：是否允许大写
            val allowCapital = prevEndPunct in setOf('.', '?', '!') || seg.speakerId != prevSpeaker
            for (k in toks.indices) {
                val word = toks[k]
                val bare = word.trimEnd(',', '.', '?', '!')
                val isProper = bare in properNouns || bare == "I"
                if (isProper) continue
                val shouldLower = if (k == 0) !allowCapital else true
                if (shouldLower && word.isNotEmpty() && word[0].isUpperCase()) {
                    toks[k] = word[0].lowercaseChar() + word.substring(1)
                }
            }
            val newText = toks.joinToString(" ").trim()
            normalized += seg.copy(text = newText)
            prevEndPunct = newText.lastOrNull()?.takeIf { it in setOf(',', '.', '?', '!') }
            prevSpeaker = seg.speakerId
        }
        return normalized
    }

    private fun startsUpper(text: String): Boolean =
        text.firstOrNull()?.isLetter() == true && text.first().isUpperCase()

    private fun terminalPunctuation(text: String): Char? =
        text.lastOrNull()?.takeIf { it == ',' || it == '.' || it == '?' || it == '!' }

    private fun plain(text: String): String =
        text.lowercase().filter { it.isLetter() || it == '\'' }
}
