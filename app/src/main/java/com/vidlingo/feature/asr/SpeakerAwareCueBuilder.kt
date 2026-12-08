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
            val response = curr.word.text.lowercase() in RESPONSE_WORDS &&
                gap >= config.responseGapMs
            val allRight = curr.word.text.equals("right", ignoreCase = true) &&
                i - 1 > start &&
                words[i - 1].word.text.equals("all", ignoreCase = true) &&
                gap >= config.responseGapMs
            val currLower = curr.word.text.lowercase()
            val prevLower = prev.word.text.lowercase()
            val determiner = currLower in setOf("your", "the", "a", "an", "my", "his", "her", "their")
            val verbBeforeObject = prevLower in setOf(
                "keep", "buy", "get", "have", "make", "take", "see", "know", "pick",
            )
            val limit = config.maxWords + if (determiner) (if (verbBeforeObject) 4 else 2) else 0
            val tooLong = i - start >= limit
            if (speakerChanged || pause || response || allRight || tooLong || moonshineBoundary) {
                if (moonshineBoundary && canMergeSameSpeaker) mergesUsed++
                var cut = i
                if (allRight) {
                    cut = i - 1
                } else if (tooLong && !speakerChanged && !pause && !response) {
                    // 向后看 1~2 词找最近的介词/连词；找不到就允许 13~14 词长句。
                    val end = minOf(words.size, i + 2)
                    val soft = (end - 1 downTo start + config.minWords).firstOrNull { idx ->
                        SOFT_BREAKS.contains(words[idx].word.text.lowercase())
                    }
                    if (soft != null) cut = soft
                }
                flush(cut)
            }
        }
        return out
    }
}
