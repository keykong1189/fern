package com.vidlingo.feature.hardsubtitle

import com.vidlingo.core.database.HardCue
import com.vidlingo.core.model.NormalizedBox

data class OcrSample(
    val timeMs: Long,
    val text: String,
    val box: NormalizedBox,
)

data class HardCueDraft(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val box: NormalizedBox,
) {
    fun toEntity(mediaItemId: String): HardCue = HardCue(
        id = "hard:$mediaItemId:$startMs:$endMs",
        mediaItemId = mediaItemId,
        startMs = startMs,
        endMs = endMs,
        text = text,
        bboxX = box.x,
        bboxY = box.y,
        bboxW = box.w,
        bboxH = box.h,
    )
}

/** 相邻相同文本合并；bbox 取并集。纯逻辑，便于 JVM 单测。 */
object HardCueMerger {
    const val FRAME_DURATION_MS = 500L
    const val MAX_GAP_MS = 700L

    fun normalizeText(text: String): String =
        text.trim().lowercase().replace(Regex("\\s+"), " ")

    fun merge(samples: List<OcrSample>, maxGapMs: Long = MAX_GAP_MS): List<HardCueDraft> {
        val result = mutableListOf<HardCueDraft>()
        var key = ""
        var text = ""
        var start = 0L
        var last = 0L
        var box: NormalizedBox? = null

        fun flush() {
            if (box == null || key.isBlank()) return
            result += HardCueDraft(start, last + FRAME_DURATION_MS, text, box!!)
        }

        samples.sortedBy { it.timeMs }.forEach { sample ->
            val nextKey = normalizeText(sample.text)
            if (nextKey.isBlank()) return@forEach
            if (box == null || nextKey != key || sample.timeMs > last + maxGapMs) {
                flush()
                key = nextKey
                text = sample.text.trim()
                start = sample.timeMs
                last = sample.timeMs
                box = sample.box
            } else {
                last = sample.timeMs
                box = union(box!!, sample.box)
            }
        }
        flush()
        return result
    }

    private fun union(a: NormalizedBox, b: NormalizedBox): NormalizedBox {
        val left = minOf(a.x, b.x)
        val top = minOf(a.y, b.y)
        val right = maxOf(a.x + a.w, b.x + b.w)
        val bottom = maxOf(a.y + a.h, b.y + b.h)
        return NormalizedBox(left, top, right - left, bottom - top)
    }
}
