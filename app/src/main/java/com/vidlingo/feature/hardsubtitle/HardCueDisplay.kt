package com.vidlingo.feature.hardsubtitle

import com.vidlingo.core.database.HardCue
import com.vidlingo.core.model.NormalizedBox
import com.vidlingo.core.subtitle.Cue

/** 把硬字幕 OCR 结果转成可复用字幕列表/点词查词的 Cue，不写回 cue 表。 */
object HardCueDisplay {
    const val DEDUPE_GAP_MS = 1_500L

    /** 旧数据里相邻帧的同一句被 OCR 拆成多条，展示前按文本相似度与时间间隔再合并。 */
    fun dedupe(hardCues: List<HardCue>, maxGapMs: Long = DEDUPE_GAP_MS): List<HardCue> {
        val sorted = hardCues.sortedBy { it.startMs }
        val result = mutableListOf<HardCue>()
        val group = mutableListOf<HardCue>()

        fun flush() {
            if (group.isEmpty()) return
            result += HardCue(
                id = group.first().id,
                mediaItemId = group.first().mediaItemId,
                startMs = group.first().startMs,
                endMs = group.maxOf { it.endMs },
                text = HardCueMerger.pickBestText(group.map { it.text }),
                bboxX = union(group).x,
                bboxY = union(group).y,
                bboxW = union(group).w,
                bboxH = union(group).h,
            )
            group.clear()
        }

        sorted.forEach { cue ->
            if (cue.text.isBlank()) return@forEach
            val representative = HardCueMerger.pickBestText(group.map { it.text })
            val last = group.lastOrNull()
            val same = last != null &&
                cue.startMs <= last.endMs + maxGapMs &&
                (HardCueMerger.similarity(representative, cue.text) >= HardCueMerger.SIMILARITY_THRESHOLD ||
                    HardCueMerger.similarity(last.text, cue.text) >= HardCueMerger.SIMILARITY_THRESHOLD)
            if (!same) flush()
            group += cue
        }
        flush()
        return result
    }

    fun asCues(hardCues: List<HardCue>): List<Cue> = dedupe(hardCues)
        .sortedBy { it.startMs }
        .map { cue ->
            val split = MixedSubtitleSplitter.split(cue.text)
            Cue(cue.startMs, cue.endMs, split.zh, split.en, cue.text)
        }

    /** 播放器气泡取当前硬字幕时必须走这里，不能直接把 raw 文本塞进 en。 */
    fun cueAt(hardCues: List<HardCue>, positionMs: Long): Cue? =
        asCues(hardCues).firstOrNull { positionMs in it.startMs..it.endMs }

    private fun union(group: List<HardCue>): NormalizedBox = group
        .map { NormalizedBox(it.bboxX, it.bboxY, it.bboxW, it.bboxH) }
        .reduce(HardCueMerger::union)
}
