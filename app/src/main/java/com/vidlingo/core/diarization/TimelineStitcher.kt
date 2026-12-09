package com.vidlingo.core.diarization

import kotlin.math.roundToInt

/**
 * Maps per-frame local speaker sets to global ids, then merges consecutive
 * frames of the same global speaker into [startMs, endMs, speakerId] turns.
 *
 * Migrated verbatim from experimental/diarization-poc (P0 verified).
 * `SpeakerTurn` is the public alias consumed by the later P1.3 aligner.
 */
object TimelineStitcher {

    data class Turn(val startMs: Int, val endMs: Int, val speakerId: Int)

    fun stitch(
        frameClasses: Array<Int>,
        frameToGlobal: IntArray,
        frameMs: Float,
        minTurnMs: Int = 120,
    ): List<Turn> {
        require(frameClasses.size == frameToGlobal.size)
        if (frameClasses.isEmpty()) return emptyList()

        val turns = mutableListOf<Turn>()
        var currentSpeaker = -2
        var startFrame = 0
        for (f in frameClasses.indices) {
            val speaker = if (frameClasses[f] == 0) -1 else frameToGlobal[f]
            if (speaker != currentSpeaker) {
                if (currentSpeaker >= 0 && f > startFrame) {
                    val start = (startFrame * frameMs).roundToInt()
                    val end = (f * frameMs).roundToInt()
                    if (end - start >= minTurnMs) turns.add(Turn(start, end, currentSpeaker))
                }
                currentSpeaker = speaker
                startFrame = f
            }
        }
        if (currentSpeaker >= 0 && frameClasses.isNotEmpty()) {
            val last = frameClasses.size
            val start = (startFrame * frameMs).roundToInt()
            val end = (last * frameMs).roundToInt()
            if (end - start >= minTurnMs) turns.add(Turn(start, end, currentSpeaker))
        }
        return mergeAdjacent(turns, gapMs = 240)
    }

    private fun mergeAdjacent(turns: List<Turn>, gapMs: Int): List<Turn> {
        if (turns.isEmpty()) return turns
        val out = mutableListOf<Turn>()
        var cur = turns[0]
        for (i in 1 until turns.size) {
            val next = turns[i]
            if (next.speakerId == cur.speakerId && next.startMs - cur.endMs <= gapMs) {
                cur = cur.copy(endMs = next.endMs)
            } else {
                out.add(cur)
                cur = next
            }
        }
        out.add(cur)
        return out
    }

    data class LengthStats(
        val count: Int,
        val meanMs: Double,
        val medianMs: Double,
        val minMs: Int,
        val maxMs: Int,
        val p10Ms: Double,
        val p90Ms: Double,
        val under500ms: Int,
        val under1000ms: Int,
        val under2000ms: Int,
        val over5000ms: Int,
    )

    fun lengthStats(turns: List<Turn>): LengthStats {
        if (turns.isEmpty()) return LengthStats(0, 0.0, 0.0, 0, 0, 0.0, 0.0, 0, 0, 0, 0)
        val lens = turns.map { (it.endMs - it.startMs).toDouble() }.sorted()
        val n = lens.size
        fun percentile(p: Double): Double {
            if (n == 1) return lens[0]
            val pos = p * (n - 1)
            val lo = pos.toInt()
            val hi = (lo + 1).coerceAtMost(n - 1)
            return lens[lo] + (lens[hi] - lens[lo]) * (pos - lo)
        }
        return LengthStats(
            count = n,
            meanMs = lens.sum() / n,
            medianMs = percentile(0.5),
            minMs = lens.first().toInt(),
            maxMs = lens.last().toInt(),
            p10Ms = percentile(0.1),
            p90Ms = percentile(0.9),
            under500ms = lens.count { it < 500 },
            under1000ms = lens.count { it < 1000 },
            under2000ms = lens.count { it < 2000 },
            over5000ms = lens.count { it > 5000 },
        )
    }
}

/** Public data structure consumed by the P1.3 speaker-label aligner. */
typealias SpeakerTurn = TimelineStitcher.Turn
