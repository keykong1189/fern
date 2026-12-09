package com.vidlingo.feature.asr

/**
 * v3.8.4-ultimate = v3.8.4 语法底座 + v3.8.8 逗号长句防爆 + v3.8.14 对话平滑/大小写规整。
 *
 * 1. 全局预扫描：MUST(换人/>800ms) / SAFE(.? 且前词非虚词) / FORBID(虚词后标点或停顿 → 抹标点合并)。
 * 2. v3.8.4 底座防爆：块 >18 词 → 在最近的大写词/逗号前切，虚词后绝不切（介词防悬空）。
 * 3. v3.8.8 逗号长句防爆：块内逗号后 >10 词 → 在逗号后切（逗号留上一句）。
 * 4. v3.8.14 对话平滑：换人但 gap<300ms，短句对或语法连贯触发词 → 合并取前说话人。
 * 5. v3.8.14 大小写规整：逗号断句不升格；.?! 或换人才升格；句内普通大写词降级，专有名词/I 保留。
 *
 * 公理表仅三类封闭虚词，无其它词表。
 */
object SpeakerAwareCueBuilder {

    data class Config(
        /** MUST_CUT 的物理绝对停顿阈值。 */
        val mustGapMs: Long = 800L,
        /** v3.8.4 底座防爆：段词数超过该值才找语法切点。 */
        val burstWords: Int = 18,
        /** 逗号气口：逗号后词数超过该值则切。 */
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

    /** 对话平滑触发词：用户点名 + 公理表内，不新增词。 */
    private val SMOOTH_B_STARTERS: Set<String> = hashSetOf("this", "that", "and", "but", "so")
    private val SMOOTH_A_TAILS: Set<String> = hashSetOf("is", "are", "to", "in")
    private const val TURN_SMOOTH_MAX_GAP_MS = 300L
    /** 抢话碎片合并：两句话数总和上限，不区分各自长短。 */
    private const val TURN_SMOOTH_MAX_TOTAL_WORDS = 10

    /** 大小写规整保留词：用户点名，不新增词。 */
    private val PROPER_NOUNS: Set<String> = hashSetOf("Arthur", "Monica", "Paddy")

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
            val inGrammar = plain(prevText) in GRAMMAR
            val speakerChanged = curr.speakerId != prev.speakerId
            val punct = terminalPunctuation(prevText)

            when {
                // [MUST_CUT] 物理绝对铁律：换人 / >800ms
                speakerChanged || gap > config.mustGapMs -> marks[i] = Mark.MUST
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

        // 步骤 2.5（v3.8.8 逗号长句防爆）：块内逗号后 >10 词 → 在逗号后切，逗号留上一句。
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

        // 步骤 2.6（v3.8.4 底座防爆）：块 >18 词 → 最近大写词/逗号前切；虚词后绝不切。
        changed = true
        while (changed) {
            changed = false
            val b = listOf(0) + cutPoints.toList().sorted() + listOf(words.size)
            for (k in 0 until b.size - 1) {
                val s = b[k]
                val e = b[k + 1]
                if (e - s <= config.burstWords) continue
                val target = s + config.burstWords
                // 大写词及公理表内的小写代词 i/he/she/it（标点模型常输出小写）。
                val caps = (s + 1 until e).filter {
                    (startsUpper(cleaned[it]) || plain(cleaned[it]) in setOf("i", "he", "she", "it")) &&
                        plain(cleaned[it - 1]) !in GRAMMAR
                }
                val commas = (s + 1 until e).filter {
                    terminalPunctuation(cleaned[it]) == ',' && plain(cleaned[it]) !in GRAMMAR
                }
                // 兜底连词复用用户点名的 SMOOTH_B_STARTERS，全部已在公理表，不新增词。
                val conj = (s + 1 until e).filter { plain(cleaned[it]) in SMOOTH_B_STARTERS }
                val cut = when {
                    caps.isNotEmpty() -> caps.minByOrNull { kotlin.math.abs(it - target) }!!
                    commas.isNotEmpty() -> commas.minByOrNull { kotlin.math.abs(it - target) }!! + 1
                    conj.isNotEmpty() -> conj.minByOrNull { kotlin.math.abs(it - target) }!!
                    else -> continue
                }
                if (cut > s && cut < e) {
                    cutPoints += cut
                    changed = true
                }
            }
        }

        // 步骤 3：按切点产出 cue。
        val out = mutableListOf<AsrSegment>()
        var start = 0
        fun flush(endExclusive: Int) {
            if (endExclusive <= start) return
            val text = (start until endExclusive).joinToString(" ") { cleaned[it] }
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

        // 步骤 4（v3.8.14 Turn Smoothing 宽限期）：
        //   换人 + gap<300ms + A 未以 .?! 结束，且满足下列任一 → 合并 B 到 A，取 A 的 speakerId：
        //   ① 两句话数总和 <=10 且 B 首词不是公理表内的连词/新主语开头；
        //   ② B 首词是点名触发词，或 A 尾词是系动词/介词。
        val smoothed = mutableListOf<AsrSegment>()
        var j = 0
        while (j < out.size) {
            val cur = out[j]
            if (j + 1 < out.size) {
                val next = out[j + 1]
                val gap = next.startMs - cur.endMs
                val curWords = cur.text.split(' ').size
                val nextWords = next.text.split(' ').size
                val bFirst = plain(next.text.split(' ').firstOrNull().orEmpty())
                val aLast = plain(cur.text.trimEnd(',', '.', '?', '!')
                    .split(' ').lastOrNull().orEmpty())
                val shortQuip = curWords + nextWords <= TURN_SMOOTH_MAX_TOTAL_WORDS &&
                    bFirst !in GRAMMAR
                val grammatical = bFirst in SMOOTH_B_STARTERS || aLast in SMOOTH_A_TAILS
                val aEndsSentence = terminalPunctuation(cur.text) in setOf('.', '?', '!')
                if (cur.speakerId != next.speakerId && gap < TURN_SMOOTH_MAX_GAP_MS &&
                    !aEndsSentence && (shortQuip || grammatical)
                ) {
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

        // 步骤 5（v3.8.14 Case Normalizer）：纯字符串处理。
        // 逗号断句不升格；.?! 结尾或换人才升格；句内普通大写词降级，专有名词/I 保留。
        val normalized = mutableListOf<AsrSegment>()
        var prevEndPunct: Char? = null
        var prevSpeaker: Int? = null
        for (seg in smoothed) {
            val toks = seg.text.split(' ').toMutableList()
            val allowCapital = prevEndPunct in setOf('.', '?', '!') || seg.speakerId != prevSpeaker
            for (k in toks.indices) {
                val word = toks[k]
                val bare = word.trimEnd(',', '.', '?', '!')
                if (bare in PROPER_NOUNS || bare == "I") continue
                if ((k > 0 || !allowCapital) && word.isNotEmpty() && word[0].isUpperCase()) {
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
