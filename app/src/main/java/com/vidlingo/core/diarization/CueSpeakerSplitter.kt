package com.vidlingo.core.diarization

import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Fallback for clips where segmentation collapses every speaker into one
 * powerset class (e.g. re.mp4: two male voices with very similar timbre).
 *
 * The normal timeline path is unchanged. This splitter is only called when
 * diarization reports exactly one speaker. It embeds each ASR cue independently
 * and does a forced K=2 assignment with a Viterbi temporal-continuity
 * constraint: adjacent cues prefer the same label unless the embedding cost
 * difference or a long pause justifies a switch.
 *
 * Pure JVM: no Android / model dependencies, so the algorithm is unit-testable.
 */
object CueSpeakerSplitter {

    data class CueAudio(val startMs: Long, val endMs: Long)

    fun interface EmbeddingSource {
        /** Returns an L2-normalizable embedding for the cue's audio range. */
        fun embed(startMs: Long, endMs: Long): FloatArray
    }

    data class Config(
        /** Switch cost when cues are back-to-back; decays with the gap. */
        val switchPenalty: Float = 0.01f,
        /** Gap in ms after which the switch penalty decays to ~1/e. */
        val gapScaleMs: Float = 1_500f,
        /** Runs shorter than this are merged into the more likely neighbour. */
        val minRun: Int = 2,
        val maxIterations: Int = 20,
        val minCues: Int = 4,
        /** Prefer a balanced split when two local optima have similar cost. */
        val balanceWeight: Float = 12f,
    )

    /**
     * Returns 0/1 labels aligned with [cues], or null when a reliable split
     * cannot be produced (too few cues, bad embeddings, or no genuine 2-cluster
     * structure).
     */
    fun split(
        cues: List<CueAudio>,
        source: EmbeddingSource,
        config: Config = Config(),
    ): IntArray? {
        if (cues.size < config.minCues) return null
        val embeddings = cues.map { cue ->
            val v = source.embed(cue.startMs, cue.endMs)
            if (v.isEmpty() || v.any { !it.isFinite() }) return null
            normalize(v)
        }

        val n = cues.size
        val gaps = LongArray(n) { i ->
            if (i == 0) 0L else maxOf(0L, cues[i].startMs - cues[i - 1].endMs)
        }

        // Deterministic multi-seed k-means; a single seed can collapse under
        // the temporal constraint, which would look like "no second speaker".
        val seedCandidates = linkedSetOf<Int>().apply {
            add(0)
            add((1 until n).maxByOrNull { i -> 1f - cosine(embeddings[0], embeddings[i]) } ?: 0)
            repeat(12) { add((it * n) / 12) }
        }
        var bestLabels: IntArray? = null
        var bestObjective = Double.POSITIVE_INFINITY

        for (seed in seedCandidates) {
            val farthest = (0 until n).maxByOrNull { i -> 1f - cosine(embeddings[seed], embeddings[i]) }
                ?: continue
            var centers = arrayOf(embeddings[seed].copyOf(), embeddings[farthest].copyOf())
            var labels = IntArray(n) { i ->
                if (cosine(embeddings[i], centers[0]) >= cosine(embeddings[i], centers[1])) 0 else 1
            }

            repeat(config.maxIterations) {
                val costs = Array(n) { i ->
                    floatArrayOf(1f - cosine(embeddings[i], centers[0]), 1f - cosine(embeddings[i], centers[1]))
                }
                val next = enforceMinRun(viterbi(costs, gaps, config), costs, config.minRun)
                if (next.distinct().size != 2) return@repeat
                val newCenters = Array(2) { k ->
                    val members = embeddings.filterIndexed { i, _ -> next[i] == k }
                    val sum = FloatArray(embeddings[0].size)
                    for (v in members) for (j in v.indices) sum[j] += v[j]
                    normalize(sum)
                }
                val converged = next.contentEquals(labels) &&
                    newCenters.indices.all { k -> cosine(newCenters[k], centers[k]) > 0.9999f }
                labels = next
                centers = newCenters
                if (converged) return@repeat
            }
            if (labels.distinct().size != 2) continue
            val objective = (0 until n).sumOf { i -> (1f - cosine(embeddings[i], centers[labels[i]])).toDouble() }
            val counts = labels.toList().groupingBy { it }.eachCount()
            val imbalance = kotlin.math.abs((counts[0] ?: 0) - (counts[1] ?: 0)).toDouble() / n
            val score = objective + config.balanceWeight * imbalance
            if (score < bestObjective) {
                bestObjective = score
                bestLabels = labels.copyOf()
            }
        }
        return bestLabels
    }

    private fun viterbi(
        costs: Array<FloatArray>,
        gaps: LongArray,
        config: Config,
    ): IntArray {
        val n = costs.size
        val dp = Array(n) { FloatArray(2) { Float.POSITIVE_INFINITY } }
        val prev = Array(n) { IntArray(2) }
        dp[0][0] = costs[0][0]
        dp[0][1] = costs[0][1]
        for (i in 1 until n) {
            val penalty = config.switchPenalty * exp(-gaps[i].toFloat() / config.gapScaleMs)
            for (k in 0..1) {
                val stay = dp[i - 1][k] + costs[i][k]
                val switch = dp[i - 1][1 - k] + costs[i][k] + penalty
                if (switch < stay) {
                    dp[i][k] = switch
                    prev[i][k] = 1 - k
                } else {
                    dp[i][k] = stay
                    prev[i][k] = k
                }
            }
        }
        val labels = IntArray(n)
        var k = if (dp[n - 1][0] <= dp[n - 1][1]) 0 else 1
        for (i in n - 1 downTo 0) {
            labels[i] = k
            k = prev[i][k]
        }
        return labels
    }

    private fun enforceMinRun(labels: IntArray, costs: Array<FloatArray>, minRun: Int): IntArray {
        if (minRun <= 1) return labels
        val out = labels.copyOf()
        var changed = true
        while (changed) {
            changed = false
            val runs = mutableListOf<Triple<Int, Int, Int>>()
            var i = 0
            while (i < out.size) {
                var j = i + 1
                while (j < out.size && out[j] == out[i]) j++
                runs += Triple(i, j, out[i])
                i = j
            }
            for ((start, end, _) in runs) {
                if (end - start >= minRun) continue
                val candidates = buildList {
                    if (start > 0) add(out[start - 1])
                    if (end < out.size) add(out[end])
                }.distinct()
                if (candidates.isEmpty()) continue
                val target = candidates.minByOrNull { k ->
                    (start until end).sumOf { idx -> costs[idx][k].toDouble() }
                } ?: continue
                for (idx in start until end) out[idx] = target
                changed = true
                break
            }
        }
        return out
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
        val n = minOf(a.size, b.size)
        for (i in 0 until n) {
            dot += a[i] * b[i]
            na += a[i] * a[i]
            nb += b[i] * b[i]
        }
        val denom = sqrt(na.toDouble() * nb.toDouble()).toFloat()
        return if (denom > 1e-8f) dot / denom else 0f
    }
}
