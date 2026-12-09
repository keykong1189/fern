package com.vidlingo.core.diarization

/**
 * P1.2 public output of the diarization branch. Consumed by the P1.3 aligner.
 * Timestamps are on the same raw 16 kHz PCM axis as ASR cues (P1.3 applies
 * timingOffsetMs compensation when merging).
 */
data class SpeakerTimeline(
    val turns: List<SpeakerTurn>,
    val speakerCount: Int,
    val frameCount: Int,
    val activeFrameRatio: Double,
    val elapsedMs: Long,
    val stats: TimelineStitcher.LengthStats,
    val switchCount: Int,
    val unitCount: Int,
)
