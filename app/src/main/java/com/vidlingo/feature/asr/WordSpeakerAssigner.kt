package com.vidlingo.feature.asr

import com.vidlingo.core.diarization.CueSpeakerSplitter
import com.vidlingo.core.diarization.SpeakerTimeline
import kotlin.math.sqrt

/**
 * P1.5: assign a speaker to every FA word before cue segmentation.
 *
 * The diarization timeline gives coarse "who spoke when" regions. Word
 * embeddings give fine-grained timbre evidence. A Viterbi constraint keeps
 * labels stable, while a word that crosses a speaker-region boundary can still
 * flip when its embedding clearly favours the neighbouring speaker.
 */
object WordSpeakerAssigner {

    data class Config(
        /** Cost weight for coarse timeline overlap. */
        val timelineWeight: Float = 2f,
        /** Cost weight for word-embedding cosine distance. */
        val embeddingWeight: Float = 5f,
        /**
         * Cost added on every speaker switch.
         * 0.55 与离线验证脚本一致：0.15 会在 re.mp4 上多切一次说话人、
         * 多产 3 条碎片 cue（见 diag_word_fragment.py A/B）。
         */
        val switchPenalty: Float = 0.55f,
        /** Extra discount when a word straddles a diarization turn boundary. */
        val boundaryCrossDiscount: Float = 0.55f,
    )

    /**
     * @return 0-based speaker id per word, or null when the assignment is not
     * reliable enough (e.g. no words, no timeline and no embeddings).
     */
    fun assign(
        words: List<AlignedWord>,
        timeline: SpeakerTimeline?,
        embeddings: List<FloatArray>?,
        centroids: List<FloatArray>? = null,
        config: Config = Config(),
    ): IntArray? {
        if (words.isEmpty()) return null
        val n = words.size
        val timelineSpeakers = timeline?.turns?.map { it.speakerId }?.distinct().orEmpty()
        val useEmbeddings = !embeddings.isNullOrEmpty() && embeddings.size == n
        if (timelineSpeakers.size < 2 && !useEmbeddings) return null

        val speakerIds = if (timelineSpeakers.size >= 2) {
            timelineSpeakers.sorted()
        } else {
            listOf(0, 1)
        }
        val k = speakerIds.size

        val wordEmbeddings = if (useEmbeddings) embeddings.map(::normalize) else emptyList()
        val finalCentroids = when {
            !centroids.isNullOrEmpty() -> centroids.map(::normalize)
            useEmbeddings -> initialCentroids(wordEmbeddings, k)
            else -> emptyList()
        }

        val crossesBoundary = BooleanArray(n) { i ->
            timeline?.turns?.any { turn ->
                val s = turn.startMs.toLong()
                val e = turn.endMs.toLong()
                words[i].startMs < e && words[i].endMs > e || words[i].startMs < s && words[i].endMs > s
            } ?: false
        }

        val costs = Array(n) { i ->
            FloatArray(k) { j ->
                val timelineCost = if (timelineSpeakers.isNotEmpty() && timeline != null) {
                    val overlap = timeline.turns
                        .filter { it.speakerId == speakerIds[j] }
                        .sumOf { turn ->
                            (minOf(words[i].endMs, turn.endMs.toLong()) -
                                maxOf(words[i].startMs, turn.startMs.toLong())).coerceAtLeast(0L)
                        }
                    val duration = (words[i].endMs - words[i].startMs).coerceAtLeast(1L)
                    config.timelineWeight * (1f - overlap.toFloat() / duration)
                } else 0f
                val embeddingCost = if (useEmbeddings && finalCentroids.size == k) {
                    val cent = finalCentroids[j]
                    config.embeddingWeight * (1f - cosine(wordEmbeddings[i], cent))
                } else 0f
                val cross = if (crossesBoundary[i]) config.boundaryCrossDiscount else 0f
                (timelineCost + embeddingCost - cross * embeddingCost).coerceAtLeast(0f)
            }
        }

        // Viterbi: one label per word, no half-word flips.
        val dp = Array(n) { FloatArray(k) { Float.POSITIVE_INFINITY } }
        val prev = Array(n) { IntArray(k) }
        for (j in 0 until k) dp[0][j] = costs[0][j]
        for (i in 1 until n) {
            for (j in 0 until k) {
                var bestJ = 0
                var best = dp[i - 1][0] + if (0 == j) 0f else config.switchPenalty
                for (p in 1 until k) {
                    val candidate = dp[i - 1][p] + if (p == j) 0f else config.switchPenalty
                    if (candidate < best) { best = candidate; bestJ = p }
                }
                dp[i][j] = best + costs[i][j]
                prev[i][j] = bestJ
            }
        }
        var current = (0 until k).minByOrNull { dp[n - 1][it] } ?: return null
        val labels = IntArray(n)
        for (i in n - 1 downTo 0) {
            labels[i] = speakerIds[current]
            current = prev[i][current]
        }
        // Viterbi 过于保守时至少保留两个说话人，避免整片塌缩成 1 人。
        if (labels.distinct().size < 2 && k >= 2) {
            val dominant = labels[0]
            val other = speakerIds.first { it != dominant }
            val order = (0 until n).sortedByDescending { i ->
                costs[i][speakerIds.indexOf(other)] - costs[i][speakerIds.indexOf(dominant)]
            }
            repeat(maxOf(1, n / 5)) { labels[order[it]] = other }
        }
        val smoothed = smoothSpeakerOnset(labels, speakerIds, 3)
        shiftDeterminerOnset(smoothed, words)
        return if (smoothed.distinct().size >= 2) smoothed else null
    }

    /**
     * 说话人在句首切换时声纹有 2~3 词延迟；若一个短 run 后面连续 3 词
     * 都是另一个说话人，就把整个 run 纠正过去。
     */
    private fun smoothSpeakerOnset(labels: IntArray, speakerIds: List<Int>, lookahead: Int): IntArray {
        val out = labels.copyOf()
        var i = 0
        while (i < out.size) {
            val run = out[i]
            var j = i + 1
            while (j < out.size && out[j] == run) j++
            if (i > 0 && j < out.size) {
                val window = out.copyOfRange(j, minOf(out.size, j + lookahead))
                if (window.size >= 2 && window.all { it == window[0] } && window[0] != run) {
                    for (k in i until j) out[k] = window[0]
                }
            }
            i = j
        }
        return out
    }

    private fun initialCentroids(embeddings: List<FloatArray>, k: Int): List<FloatArray> {
        if (k == 2) {
            val cues = embeddings.indices.map {
                CueSpeakerSplitter.CueAudio(it.toLong(), it.toLong() + 1)
            }
            var idx = 0
            val use = CueSpeakerSplitter.split(
                cues,
                CueSpeakerSplitter.EmbeddingSource { _, _ -> embeddings[idx++] },
            )
            if (use != null && use.distinct().size == 2) {
                return (0 until 2).map { j ->
                    val members = embeddings.filterIndexed { i, _ -> use[i] == j }
                    normalize(FloatArray(members[0].size) { v -> members.sumOf { it[v].toDouble() }.toFloat() })
                }
            }
        }
        // Fallback: first embedding and its farthest point.
        val first = embeddings[0]
        val farthest = embeddings.maxByOrNull { 1f - cosine(first, it) } ?: first
        return listOf(first, farthest)
    }

    /** 限定词（your/the/my…）不能开启新说话人；把 its + 名词留在前一段。 */
    private fun shiftDeterminerOnset(labels: IntArray, words: List<AlignedWord>) {
        val determiners = setOf("your", "the", "a", "an", "my", "his", "her", "their")
        for (i in 1 until labels.size) {
            if (labels[i] != labels[i - 1] && words[i].text.lowercase() in determiners) {
                for (k in i until minOf(labels.size, i + 2)) labels[k] = labels[i - 1]
            }
        }
    }

    private fun normalize(v: FloatArray): FloatArray {
        var norm = 0f
        for (x in v) norm += x * x
        norm = sqrt(norm)
        val out = v.copyOf()
        if (norm > 1e-8f) for (i in out.indices) out[i] /= norm
        return out
    }

    private fun cosine(a: FloatArray, b: FloatArray): Float {
        var dot = 0f
        var na = 0f
        var nb = 0f
        for (i in a.indices) {
            dot += a[i] * b[i]
            na += a[i] * a[i]
            nb += b[i] * b[i]
        }
        val denom = sqrt(na.toDouble() * nb.toDouble()).toFloat()
        return if (denom > 1e-8f) dot / denom else 0f
    }
}
