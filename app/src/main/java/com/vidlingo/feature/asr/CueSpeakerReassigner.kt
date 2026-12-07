package com.vidlingo.feature.asr

import kotlin.math.sqrt

/**
 * Stage 2: reassignment at cue level, not word level.
 *
 * A whole cue has a much more reliable speaker embedding than a 200 ms word.
 * When two adjacent cues get different speakers, the boundary is re-checked so
 * it never lands between a preposition/conjunction/verb and its object.
 */
object CueSpeakerReassigner {

    private val BAD_LEFT = setOf(
        "to", "in", "on", "at", "of", "for", "with", "and", "but", "so", "because",
        "keep", "buy", "get", "have", "make", "take", "see", "know", "pick",
    )
    private val BAD_RIGHT = setOf(
        "your", "the", "a", "an", "my", "his", "her", "their", "it", "them", "one", "two",
    )

    fun reassign(
        cues: List<AsrSegment>,
        embeddings: List<FloatArray>,
        centroids: List<FloatArray>,
    ): List<AsrSegment> {
        if (cues.isEmpty() || cues.size != embeddings.size || centroids.size < 2) return cues
        val labels = embeddings.map { emb ->
            centroids.indices.minByOrNull { j -> 1f - cosine(normalize(emb), normalize(centroids[j])) }
                ?: 0
        }.toIntArray()
        val out = cues.mapIndexed { i, cue -> cue.copy(speakerId = labels[i]) }.toMutableList()

        for (i in 1 until out.size) {
            if (out[i].speakerId == out[i - 1].speakerId) continue
            val leftWords = out[i - 1].text.split(' ')
            val rightWords = out[i].text.split(' ')
            if (leftWords.isEmpty() || rightWords.isEmpty()) continue
            if (leftWords.last().lowercase() in BAD_LEFT && rightWords.first().lowercase() in BAD_RIGHT) {
                // 切点落在介词/动词短语中间：整句归并给后一位说话人，下一轮再检查。
                out[i] = out[i].copy(speakerId = out[i - 1].speakerId)
            }
        }
        return out
    }

    private fun normalize(v: FloatArray): FloatArray {
        var n = 0f
        for (x in v) n += x * x
        n = sqrt(n)
        val out = v.copyOf()
        if (n > 1e-8f) for (i in out.indices) out[i] /= n
        return out
    }

    private fun cosine(a: FloatArray, b: FloatArray): Float {
        var dot = 0f
        for (i in a.indices) dot += a[i] * b[i]
        return dot
    }
}
