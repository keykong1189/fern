package com.vidlingo.core.subtitle

import com.vidlingo.core.database.CueEntity
import com.vidlingo.core.diarization.SpeakerTimeline

/**
 * Strategy C 的合流点：不切字幕、不改文本，只给已经生成好的整句 cue 贴说话人标签。
 *
 * 时间轴：Diarization 的 turn 与 Moonshine 的 cue 都来自同一份 16 kHz PCM，但
 * Moonshine 在 Worker 里经过 AsrTimingShift / 边界吸附。对齐时把 cue 时间平移
 * [Config.timingOffsetMs] 后与 turn 求重叠。offset 为 0 表示直接用两者当前时间轴。
 *
 * 本类刻意保持纯 JVM：不读 Context、不加载模型，便于用普通 JUnit 覆盖所有边界。
 */
object SpeakerLabelAligner {

    /**
     * P1.3 MuMu 端到端实测值（bro-30s，见 P1.3-REPORT.md）。
     * FA 后 Moonshine 原始 cue 起点与 Diarization turn 起点中位差约 -2ms（基本重合），
     * 但 AsrSubtitleWorker 为修正旧基线另加了 +100ms 的 AsrTimingShift；
     * Aligner 收到的是已平移的落库时间，因此这里补偿 -100ms 回到 Diarization 原始 PCM 轴。
     * 不是历史全片的 -32ms：那条数据来自未叠加 +100ms 平移与 FA 的旧管线。
     */
    const val DEFAULT_TIMING_OFFSET_MS: Long = -100L

    data class Config(
        /** 最优说话人在整句时长中的占比下限；不足则视为静音/不可靠，不贴标签。 */
        val minCoverage: Float = 0.40f,
        /** 次优/最优 > 该比例时标记 isMixed；仅标记，绝不切句。 */
        val mixedRatio: Float = 0.50f,
        /** cue 时间平移量，见类注释。 */
        val timingOffsetMs: Long = DEFAULT_TIMING_OFFSET_MS,
    )

    data class LabeledCue(
        val cue: CueEntity,
        /** null = 静音或置信度不足，UI 不显示前缀。ID 为 0-based。 */
        val speakerId: Int?,
        /** bestOverlap / totalOverlap，表示标签 purity，不是覆盖率。 */
        val confidence: Float,
        /** 句内有竞争说话人；只作为诊断标记，字幕文本与切句不变。 */
        val isMixed: Boolean,
    ) {
        fun toCueEntity(): CueEntity = cue.copy(
            speakerId = speakerId,
            speakerConfidence = if (speakerId == null) null else confidence,
        )
    }

    fun align(
        cues: List<CueEntity>,
        timeline: SpeakerTimeline?,
        config: Config = Config(),
    ): List<LabeledCue> {
        val turns = timeline?.turns.orEmpty()
        if (cues.isEmpty()) return emptyList()
        if (turns.isEmpty()) return cues.map { LabeledCue(it, null, 0f, false) }

        return cues.map { cue ->
            val cueDuration = (cue.endMs - cue.startMs).coerceAtLeast(1L)
            val cueStart = cue.startMs + config.timingOffsetMs
            val cueEnd = cueStart + cueDuration
            val overlapBySpeaker = mutableMapOf<Int, Long>()
            var totalOverlap = 0L
            for (turn in turns) {
                val turnStart = turn.startMs.toLong()
                val turnEnd = turn.endMs.toLong()
                val overlap = (minOf(cueEnd, turnEnd) - maxOf(cueStart, turnStart)).coerceAtLeast(0L)
                if (overlap == 0L) continue
                overlapBySpeaker[turn.speakerId] = (overlapBySpeaker[turn.speakerId] ?: 0L) + overlap
                totalOverlap += overlap
            }
            if (overlapBySpeaker.isEmpty()) {
                LabeledCue(cue, null, 0f, false)
            } else {
                val ranked = overlapBySpeaker.entries.sortedWith(
                    compareByDescending<Map.Entry<Int, Long>> { it.value }.thenBy { it.key },
                )
                val best = ranked.first()
                val second = ranked.getOrNull(1)?.value ?: 0L
                val coverage = best.value.toFloat() / cueDuration
                val speakerId = if (coverage >= config.minCoverage) best.key else null
                LabeledCue(
                    cue = cue,
                    speakerId = speakerId,
                    confidence = if (totalOverlap == 0L) 0f else best.value.toFloat() / totalOverlap,
                    isMixed = best.value > 0L && second.toFloat() / best.value > config.mixedRatio,
                )
            }
        }
    }

}

/** UI 展示格式：0-based 聚类 ID → `[S1]`；无标签返回 null。 */
object SpeakerLabelFormat {
    fun prefix(speakerId: Int?): String? = speakerId?.let { "[S${it + 1}]" }
}
