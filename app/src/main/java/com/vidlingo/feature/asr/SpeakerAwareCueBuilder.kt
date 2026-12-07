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
        val pauseGapMs: Long = 300L,
        val maxWords: Int = 8,
        val minWords: Int = 2,
    )

    private val SOFT_BREAKS = setOf(
        "to", "in", "on", "at", "of", "for", "with", "and", "but", "so", "because",
    )

    data class SpeakerWord(
        val word: AlignedWord,
        val speakerId: Int,
    )

    fun build(words: List<SpeakerWord>, config: Config = Config()): List<AsrSegment> {
        if (words.isEmpty()) return emptyList()
        val out = mutableListOf<AsrSegment>()
        var start = 0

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
            val pause = curr.word.startMs - prev.word.endMs > config.pauseGapMs
            val tooLong = i - start >= config.maxWords
            if (speakerChanged || pause || tooLong) {
                var cut = i
                if (tooLong && !speakerChanged && !pause) {
                    val soft = (i - 1 downTo start + config.minWords).firstOrNull { idx ->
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
