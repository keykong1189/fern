package com.vidlingo.feature.cloze

import kotlin.math.abs

/**
 * Offline calibration for [ClozeWeights.USER_GAP].
 *
 * The current UI only emits one implicit outcome: a blank was revealed (user
 * did not recall it). We rank blanks by the same score used in
 * [ClozeGenerator.generate] and pick the weight that best separates revealed
 * blanks from non-revealed ones (Mann-Whitney AUC). A conservative margin and
 * sample floor keep the shipped 0.40 default until real data justifies a move.
 */
object ClozeWeightCalibrator {

    data class Result(
        val weight: Float,
        val auc: Float,
        val defaultAuc: Float,
        val samples: Int,
        val keptDefault: Boolean,
    )

    fun calibrate(
        observations: List<ClozeObservation>,
        minSamples: Int = MIN_SAMPLES,
        minPerClass: Int = MIN_PER_CLASS,
    ): Result {
        val positives = observations.count { it.revealed }
        val negatives = observations.size - positives
        val defaultAuc = aucAt(observations, ClozeWeights.USER_GAP)

        val enoughData = observations.size >= minSamples &&
            positives >= minPerClass && negatives >= minPerClass
        if (!enoughData) {
            return Result(ClozeWeights.USER_GAP, defaultAuc, defaultAuc, observations.size, true)
        }

        val best = candidates
            .map { it to aucAt(observations, it) }
            .maxWith(
                compareBy<Pair<Float, Float>> { it.second }
                    .thenBy { -abs(it.first - ClozeWeights.USER_GAP) },
            )

        val keptDefault = best.second - defaultAuc < MIN_IMPROVEMENT
        return if (keptDefault) {
            Result(ClozeWeights.USER_GAP, defaultAuc, defaultAuc, observations.size, true)
        } else {
            Result(best.first, best.second, defaultAuc, observations.size, false)
        }
    }

    fun score(observation: ClozeObservation, weight: Float): Float =
        ClozeWeights.DIFFICULTY * observation.difficulty +
            weight * observation.userGap +
            ClozeWeights.POS * observation.posWeight -
            ClozeWeights.PREDICTABILITY * observation.predictability

    private fun aucAt(observations: List<ClozeObservation>, weight: Float): Float {
        val positives = mutableListOf<Float>()
        val negatives = mutableListOf<Float>()
        for (observation in observations) {
            val score = score(observation, weight)
            if (observation.revealed) positives += score else negatives += score
        }
        if (positives.isEmpty() || negatives.isEmpty()) return 0.5f

        val ranked = (positives.map { it to true } + negatives.map { it to false })
            .sortedBy { it.first }
        var rank = 1
        var positiveRankSum = 0.0
        var i = 0
        while (i < ranked.size) {
            var j = i + 1
            while (j < ranked.size && ranked[j].first == ranked[i].first) j++
            val averageRank = (rank + (rank + j - i - 1)) / 2.0
            for (k in i until j) {
                if (ranked[k].second) positiveRankSum += averageRank
            }
            rank += j - i
            i = j
        }
        return ((positiveRankSum - positives.size * (positives.size + 1L) / 2.0) /
            (positives.size.toDouble() * negatives.size)).toFloat()
    }

    private val candidates: List<Float> = (0..16).map { it * 0.05f }

    private const val MIN_SAMPLES = 40
    private const val MIN_PER_CLASS = 10
    private const val MIN_IMPROVEMENT = 0.005f
}
