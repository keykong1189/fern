package com.vidlingo.feature.asr

/**
 * P1.5 cue segmentation: a speaker change is the highest-priority boundary.
 *
 * This replaces the old "every 5 words" grouping. A one-word interjection such
 * as "what" becomes its own cue with the new speaker tag, instead of being
 * swallowed into the previous speaker's line.
 */
object SpeakerAwareCueBuilder {

    data class Config(
        /** 用户标注校准：真实换行常见 100~300ms 间隙。 */
        val pauseGapMs: Long = 150L,
        /** 短回应词只需 ~100ms 停顿即强制切。 */
        val responseGapMs: Long = 100L,
        /** 宁可长一点也不把动词和宾语拆开。 */
        val maxWords: Int = 12,
        val minWords: Int = 3,
        /** Moonshine 原始 segment 边界优先，>50ms 间隙直接切。 */
        val moonshineBoundaryGapMs: Long = 50L,
        /** 同说话人且 <8 词时允许保留一次 Moonshine 边界合并。 */
        val mergeUnderWords: Int = 8,
    )

    private val SOFT_BREAKS = setOf(
        "to", "in", "on", "at", "of", "for", "with", "and", "but", "so", "because",
    )
    private val RESPONSE_WORDS = setOf(
        "what", "oh", "well", "yes", "no", "okay", "sure", "right",
    )

    data class SpeakerWord(
        val word: AlignedWord,
        val speakerId: Int,
    )

    fun build(
        words: List<SpeakerWord>,
        config: Config = Config(),
        segmentBoundaries: List<Long> = emptyList(),
        punctuationBreaks: Set<Int> = emptySet(),
    ): List<AsrSegment> {
        if (words.isEmpty()) return emptyList()
        val out = mutableListOf<AsrSegment>()
        var start = 0
        var mergesUsed = 0

        fun flush(endExclusive: Int) {
            if (endExclusive <= start) return
            val group = words.subList(start, endExclusive)
            val text = group.joinToString(" ") { it.word.text }
            if (text.isNotBlank()) {
                out += AsrSegment(
                    startMs = group.first().word.startMs,
                    endMs = maxOf(group.last().word.endMs, group.first().word.startMs + 1L),
                    text = text,
                    speakerId = group.first().speakerId,
                )
            }
            start = endExclusive
        }

        for (i in 1..words.size) {
            if (i == words.size) {
                flush(i)
                break
            }
            val prev = words[i - 1]
            val curr = words[i]
            val punctuatedBreak = (i - 1) in punctuationBreaks
            val speakerChanged = curr.speakerId != prev.speakerId
            val gap = curr.word.startMs - prev.word.endMs
            val onMoonshineBoundary = segmentBoundaries.any { b ->
                curr.word.startMs >= b && prev.word.endMs < b
            }
            // Segment 边界最高优先级：即使 gap<50ms，只要换人或已达 12 词也硬切。
            val moonshineBoundary = onMoonshineBoundary &&
                (gap > config.moonshineBoundaryGapMs || speakerChanged || i - start >= config.maxWords)
            val canMergeSameSpeaker = !speakerChanged &&
                i - start < config.mergeUnderWords && mergesUsed == 0
            val pause = gap > config.pauseGapMs && !(moonshineBoundary && canMergeSameSpeaker)
            val currText = plain(curr.word.text)
            val prevText = plain(prev.word.text)
            val response = currText in RESPONSE_WORDS && gap >= config.responseGapMs
            val allRight = currText == "right" && i - 1 > start &&
                plain(words[i - 1].word.text) == "all" && gap >= config.responseGapMs
            val determiner = currText in setOf("your", "the", "a", "an", "my", "his", "her", "their")
            val verbBeforeObject = prevText in setOf(
                "keep", "buy", "get", "have", "make", "take", "see", "know", "pick",
            )
            val limit = config.maxWords + if (determiner) (if (verbBeforeObject) 4 else 2) else 0
            val tooLong = i - start >= limit
            val wantCut = punctuatedBreak || speakerChanged || pause || response ||
                allRight || tooLong || moonshineBoundary

            // ── 普适性防雷断句 ────────────────────────────────────────────
            // 防线 1：脆弱边界探测。任何切点（换人/停顿/Moonshine/标点/超长），
            // 只要左侧词不可独立作句尾（虚词/数词/助动词），一律推迟切分。
            val fragile = FragileBoundaryDetector.isFragile(prev.word.text, curr.word.text)
            val hardLimit = config.maxWords + 3 // 15 词：宁可长一点也不切半截话
            if (wantCut && (!fragile || i - start >= hardLimit)) {
                if (moonshineBoundary && canMergeSameSpeaker) mergesUsed++
                var cut = i
                if (allRight) {
                    cut = i - 1
                } else if (tooLong && !speakerChanged && !pause && !response) {
                    // 反脆弱兜底：优先在标点处切 → 再找 >300ms 长停顿 → 软断点 → 硬上限。
                    cut = pickRobustCut(i, start, words, punctuationBreaks, config)
                }
                flush(cut)
            }
        }
        return out
    }

    /**
     * 反脆弱兜底：长句需要切时，按优先级挑最稳的切点，绝不切成悬置半截话。
     *
     * 优先级：
     *   1. 标点断句点（punctuationBreaks）——语义最明确的边界
     *   2. >300ms 的长停顿——物理上明显的意群边界
     *   3. 介词/连词软断点（且切后左词可作句尾）
     *   4. 都不满足则接受硬上限（15 词），由 UI 自动折行，绝不硬砍虚词
     */
    private fun pickRobustCut(
        i: Int,
        start: Int,
        words: List<SpeakerWord>,
        punctuationBreaks: Set<Int>,
        config: Config,
    ): Int {
        // 1) 在 [start+minWords, i) 范围内找最近的标点断点
        val punct = (start + config.minWords until i).lastOrNull { it in punctuationBreaks }
        if (punct != null && !FragileBoundaryDetector.isFragile(
                words[punct].word.text, words.getOrNull(punct + 1)?.word?.text.orEmpty())) {
            return punct + 1
        }
        // 2) 找 >300ms 长停顿，且切点两侧都不脆弱
        val longPauses = (start + config.minWords until i).filter { k ->
            val gap = words[k + 1].word.startMs - words[k].word.endMs
            gap > 300L && !FragileBoundaryDetector.isFragile(
                words[k].word.text, words[k + 1].word.text)
        }
        if (longPauses.isNotEmpty()) return longPauses.last() + 1
        // 3) 介词/连词软断点：在介词「之前」切（介词领起下一句），且前一词可作句尾
        val end = minOf(words.size, i + 2)
        val soft = (end - 1 downTo start + config.minWords).firstOrNull { idx ->
            SOFT_BREAKS.contains(plain(words[idx].word.text)) &&
                idx > start && FragileBoundaryDetector.canEndCue(words[idx - 1].word.text)
        }
        if (soft != null) return soft
        // 4) 无安全边界：接受硬上限，由 UI 折行（不返回脆弱切点）
        var cut = i
        while (cut - 1 > start && FragileBoundaryDetector.isFragile(
                words[cut - 1].word.text, words.getOrNull(cut)?.word?.text.orEmpty())) {
            cut--
        }
        return if (cut - 1 > start) cut else i
    }

    private fun plain(text: String): String =
        text.lowercase().filter { it.isLetter() || it == '\'' }
}
