package com.vidlingo.feature.hardsubtitle

import com.vidlingo.core.database.HardCue
import com.vidlingo.core.model.NormalizedBox
import com.vidlingo.core.subtitle.Cue

/** 把硬字幕 OCR 结果转成可复用字幕列表/点词查词的 Cue，不写回 cue 表。 */
object HardCueDisplay {
    const val DEDUPE_GAP_MS = 1_500L
    /** OCR 偶发漏帧造成的短空档填满，气泡不闪；超过此值视为真无字幕。 */
    const val MAX_DISPLAY_GAP_MS = 4_000L
    /** 起点差在此范围内的多条视为同一次 OCR 的变体，只留内容最全的一条。 */
    const val SAME_START_WINDOW_MS = 300L
    /** 单条至少展示 1 秒，列表不再出现 00:32 - 00:32。 */
    const val MIN_CUE_DURATION_MS = 1_000L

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

    /**
     * 展示前规整时间轴：相邻 cue 不允许重叠。
     * 抽帧 OCR 的 endMs 是「采样时刻 + 采样间隔」，字幕提前切换时上一句会覆盖下一句，
     * 播放器按 firstOrNull 取到旧句，就会出现「画面已经换了、气泡还是上一句」。
     */
    fun prepared(hardCues: List<HardCue>): List<HardCue> {
        // 先清洗再合并：纯符号行/拉丁碎片不参与相似度判断，也不写进气泡或列表。
        val cleaned = hardCues.map { it.copy(text = OcrTextCleanup.clean(it.text)) }
            .filter { it.text.isNotBlank() }
        val deduped = dedupe(cleaned).sortedBy { it.startMs }
        // 同一时刻的 OCR 变体只留一条；否则前几条被压成 1ms，
        // 列表显示 00:32-00:32，播放器在该瞬间也取不到气泡。
        val sorted = deduped.filterIndexed { index, cue ->
            deduped.getOrNull(index + 1)?.startMs?.let {
                it - cue.startMs > SAME_START_WINDOW_MS
            } ?: true
        }
        return sorted.mapIndexed { index, cue ->
            val nextStart = sorted.getOrNull(index + 1)?.startMs
            val gap = nextStart?.minus(cue.endMs) ?: 0L
            // 短空档（OCR 漏帧）填满到下句起点，气泡保持连续；
            // 长空档是真没字幕，保留原 endMs，不制造「字幕落后画面」。
            val filled = when {
                nextStart == null -> cue.endMs
                nextStart <= cue.startMs -> cue.startMs + MIN_CUE_DURATION_MS
                gap in 1..MAX_DISPLAY_GAP_MS -> nextStart
                else -> minOf(cue.endMs, nextStart)
            }
            cue.copy(endMs = filled.coerceAtLeast(cue.startMs + MIN_CUE_DURATION_MS))
        }
    }

    fun asCues(hardCues: List<HardCue>): List<Cue> = prepared(hardCues).map(::toCue)

    /** 已 prepared 的列表直接取句，避免每帧重做 O(n²) 清洗/合并导致卡顿。 */
    fun activeAtPrepared(prepared: List<HardCue>, positionMs: Long): HardCue? =
        prepared.lastOrNull { positionMs in it.startMs..it.endMs }

    /** 当前硬字幕：多条时间重叠时取开始最晚的一条，避免气泡停留在上一句。 */
    fun activeAt(hardCues: List<HardCue>, positionMs: Long): HardCue? =
        activeAtPrepared(prepared(hardCues), positionMs)

    /** 播放器气泡取当前硬字幕时必须走这里，不能直接把 raw 文本塞进 en。 */
    fun cueAtPrepared(prepared: List<HardCue>, positionMs: Long): Cue? =
        activeAtPrepared(prepared, positionMs)?.let(::toCue)

    fun cueAt(hardCues: List<HardCue>, positionMs: Long): Cue? =
        cueAtPrepared(prepared(hardCues), positionMs)

    /** 列表构造入口：toCue 是 private，暴露引用供 Compose remember 直接 map。 */
    val toCueForList: (HardCue) -> Cue = ::toCue

    private fun toCue(cue: HardCue): Cue {
        val split = MixedSubtitleSplitter.split(cue.text)
        return Cue(cue.startMs, cue.endMs, split.zh, split.en, cue.text)
    }

    private fun union(group: List<HardCue>): NormalizedBox = group
        .map { NormalizedBox(it.bboxX, it.bboxY, it.bboxW, it.bboxH) }
        .reduce(HardCueMerger::union)
}
