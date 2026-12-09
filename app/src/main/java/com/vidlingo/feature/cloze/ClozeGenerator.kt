package com.vidlingo.feature.cloze

import com.vidlingo.core.mastery.UserMasteryProvider
import com.vidlingo.core.mastery.WordLists
import com.vidlingo.feature.analysis.WordInfo
import kotlin.math.max
import kotlin.math.min

/** 可调权重，集中在此便于 A/B 调优。 */
object ClozeWeights {
    const val DIFFICULTY = 0.35f
    const val USER_GAP = 0.40f
    const val POS = 0.25f
    const val PREDICTABILITY = 0.20f

    /**
     * v2.5 动态权重接口。0.40f 已经真实数据校准确认：
     * 61 条真实 reveal 标签 + 43 张真实 SRS 卡，userGap 区间 0.4/0.7/0.8；
     * AUC(0.40)=0.8355，AUC(0)=0.5，所有正权重处于同一最优平台，
     * 因此保留 0.40（最小改动且位于平台中心）。
     */
    fun interface UserGapWeightProvider {
        fun weight(): Float
    }

    @Volatile
    private var provider: UserGapWeightProvider? = null

    fun setUserGapProvider(value: UserGapWeightProvider?) { provider = value }

    fun userGap(): Float = provider?.weight()?.coerceIn(0f, 1f) ?: USER_GAP
}

object ClozeGenerator {
    private val FUNCTION_WORDS = setOf(
        "a", "an", "the", "of", "in", "on", "at", "to", "for", "with", "by", "from", "about",
        "and", "or", "but", "if", "so", "because", "although", "while", "that", "which", "who",
        "i", "you", "he", "she", "it", "we", "they", "me", "him", "her", "us", "them", "my",
        "your", "his", "its", "our", "this", "these", "those", "is", "am", "are", "was", "were",
        "be", "been", "being", "do", "does", "did", "have", "has", "had", "will", "would", "can",
        "could", "shall", "should", "may", "might", "must", "not", "no", "than", "then",
    )

    val PHRASES = listOf(
        "give up", "look forward to", "in spite of", "take care of", "get along with", "look after",
        "look up", "look into", "look out", "turn on", "turn off", "turn up", "turn down",
        "put off", "put up with", "run into", "run out of", "come up with", "come across",
        "break down", "break out", "break up", "carry on", "carry out", "check in", "check out",
        "clean up", "cut down", "deal with", "depend on", "figure out", "fill in", "find out",
        "get away", "get back", "get over", "get through", "give in", "go on", "go over",
        "hold on", "keep in mind", "keep up with", "learn from", "let down", "live up to",
        "look like", "make sense", "make up", "move on", "pick up", "point out", "refer to",
        "set up", "show off", "slow down", "speak up", "stay up", "take advantage of", "take off",
        "think about", "think over", "try out", "use up", "wait for", "wake up", "work out",
        "worry about", "write down", "catch up with", "fall in love with", "be used to",
    )

    /** 轻量词形归一，用于短语匹配（looks/looked/looking → look，ran → run 等）。 */
    private fun normalizeToken(raw: String): String {
        val word = raw.lowercase()
        val irregular = mapOf(
            "ran" to "run", "came" to "come", "broke" to "break", "wrote" to "write",
            "took" to "take", "made" to "make", "went" to "go", "got" to "get",
            "gave" to "give", "found" to "find", "kept" to "keep", "left" to "leave",
        )
        irregular[word]?.let { return it }
        if (word.length <= 3) return word
        return when {
            word.endsWith("ies") -> word.dropLast(3) + "y"
            word.endsWith("ing") -> {
                val base = word.dropLast(3)
                if (base.length > 3 && base.last() == base[base.length - 2]) base.dropLast(1) else base
            }
            word.endsWith("ied") -> word.dropLast(3) + "y"
            word.endsWith("ed") -> {
                val base = word.dropLast(2)
                if (base.length > 3 && base.last() == base[base.length - 2]) base.dropLast(1) else base
            }
            word.endsWith("s") && !word.endsWith("ss") -> word.dropLast(1)
            else -> word
        }
    }

    suspend fun generate(
        sentence: String,
        words: List<WordInfo>,
        masteryProvider: UserMasteryProvider,
        mode: ClozeMode = ClozeMode.CONTENT,
    ): ClozeResult {
        val tokens = Regex("[A-Za-z]+(?:'[A-Za-z]+)?").findAll(sentence).map { it.value }.toList()
        if (tokens.isEmpty()) return ClozeResult(emptyList(), emptyList())
        val posByWord = words.associate { it.word.lowercase() to it.pos.lowercase() }

        val phraseSpans = mutableListOf<Triple<Int, Int, String>>()
        val occupied = BooleanArray(tokens.size)
        if (mode == ClozeMode.CONTENT) {
            for (phrase in PHRASES) {
                val phraseTokens = phrase.split(" ")
                for (i in 0..tokens.size - phraseTokens.size) {
                    if (occupied[i]) continue
                    if ((0 until phraseTokens.size).any { j -> occupied[i + j] }) continue
                    val match = (0 until phraseTokens.size).all { j ->
                        normalizeToken(tokens[i + j]) == normalizeToken(phraseTokens[j])
                    }
                    if (match) {
                        phraseSpans.add(
                            Triple(i, i + phraseTokens.size, tokens.subList(i, i + phraseTokens.size).joinToString(" "))
                        )
                        repeat(phraseTokens.size) { j -> occupied[i + j] = true }
                        break
                    }
                }
            }
        }

        data class Candidate(
            val index: Int,
            val count: Int,
            val text: String,
            val pos: String,
            val value: Float,
            val isPhrase: Boolean,
            val difficulty: Float,
            val userGap: Float,
            val posWeight: Float,
            val predictability: Float,
        )

        val candidates = mutableListOf<Candidate>()
        phraseSpans.forEach { (start, end, phrase) ->
            candidates.add(Candidate(start, end - start, phrase, "phrase", 1f, true, 1f, 0f, 0f, 0f))
        }
        for (i in tokens.indices) {
            if (occupied[i]) continue
            val word = tokens[i]
            val lower = word.lowercase()
            val isFunction = lower in FUNCTION_WORDS
            if (mode == ClozeMode.CONTENT && isFunction) continue
            if (mode == ClozeMode.FUNCTION && !isFunction) continue
            val difficulty = when {
                lower in WordLists.HIGH_FREQUENCY -> 0.2f
                lower in WordLists.CEFR_BASIC -> 0.4f
                else -> 0.8f
            }
            val userGap = masteryProvider.gap(word)
            val posWeight = when (posByWord[lower]) {
                "noun", "verb", "n", "v" -> 1f
                "adj", "a" -> 0.7f
                "adv", "adverb" -> 0.6f
                else -> 0.5f
            }
            val predictability = 0f
            val value = ClozeWeights.DIFFICULTY * difficulty +
                ClozeWeights.userGap() * userGap +
                ClozeWeights.POS * posWeight -
                ClozeWeights.PREDICTABILITY * predictability
            candidates.add(
                Candidate(i, 1, word, posByWord[lower] ?: "", value, false, difficulty, userGap, posWeight, predictability),
            )
        }

        val wordCount = tokens.size
        val k = min(3, max(1, wordCount / 6))
        val selected = mutableListOf<Candidate>()
        for (candidate in candidates.sortedByDescending { it.value }) {
            if (selected.size >= k) break
            val end = candidate.index + candidate.count
            val adjacent = selected.any { other ->
                val otherEnd = other.index + other.count
                !(end < other.index || candidate.index > otherEnd)
            }
            if (!adjacent) selected.add(candidate)
        }
        selected.forEach { candidate ->
            if (!candidate.isPhrase) {
                ClozeTelemetry.record(
                    candidate.text,
                    candidate.difficulty,
                    candidate.userGap,
                    candidate.posWeight,
                    candidate.predictability,
                )
            }
        }

        val sorted = selected.sortedBy { it.index }
        val blanks = sorted.flatMap { it.index until it.index + it.count }
        return ClozeResult(
            slots = sorted.map { Slot(it.text, it.pos, it.isPhrase, it.index, it.count) },
            blankIndices = blanks,
        )
    }

    /** 三态提示：0=_____ / 1=首字母 / 2=完整词。 */
    fun render(sentence: String, result: ClozeResult, hintLevel: Int): String {
        val tokens = Regex("[A-Za-z]+(?:'[A-Za-z]+)?").findAll(sentence).map { it.value }.toList()
        if (tokens.isEmpty()) return sentence
        val replacement = mutableMapOf<Int, String>()
        result.slots.forEach { slot ->
            val display = when {
                hintLevel >= 2 -> slot.text
                hintLevel == 1 -> slot.text.firstOrNull()?.toString().orEmpty() +
                    "_".repeat(max(1, slot.text.length - 1))
                else -> "_".repeat(max(1, slot.text.length))
            }
            replacement[slot.tokenIndex] = display
            for (i in 1 until slot.tokenCount) replacement[slot.tokenIndex + i] = ""
        }
        var index = 0
        return sentence.replace(Regex("[A-Za-z]+(?:'[A-Za-z]+)?")) { match ->
            val value = replacement[index] ?: match.value
            index++
            value
        }.replace(Regex("\\s{2,}"), " ").trim()
    }
}
