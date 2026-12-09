package com.vidlingo.feature.hardsubtitle

/**
 * 字幕边界精修：粗采样发现文字变化后，在变化区间内二分补帧，
 * 把 cue 起点误差从「一个采样间隔」压到约 250ms。
 *
 * 纯逻辑：补帧通过 [sampleAt] 回调注入，便于 JVM 单测；不直接依赖 Bitmap/ML Kit。
 */
object HardCueTiming {
    const val DEFAULT_TARGET_MS = 250L
    const val DEFAULT_MAX_DEPTH = 2

    suspend fun refine(
        samples: List<OcrSample>,
        stepMs: Long,
        sampleAt: suspend (Long) -> OcrSample?,
        targetMs: Long = DEFAULT_TARGET_MS,
        maxDepth: Int = DEFAULT_MAX_DEPTH,
    ): List<OcrSample> {
        val sorted = samples.sortedBy { it.timeMs }
        if (sorted.size < 2 || stepMs <= targetMs) return sorted

        val result = mutableListOf<OcrSample>()
        for (index in 0 until sorted.lastIndex) {
            val left = sorted[index]
            val right = sorted[index + 1]
            result += left
            if (isBoundary(left.text, right.text)) {
                result += probe(left, right, sampleAt, targetMs, maxDepth)
            }
        }
        result += sorted.last()
        return result.sortedBy { it.timeMs }
    }

    /**
     * 顺序解码用的补帧候选表：[refine] 在实际 OCR 前无法知道二分会走哪一支，
     * 因此把每个粗采样边界在 [maxDepth] 内所有可能的中点预先展开（超集）。
     * 顺序解码一次取出这些帧，refine 再按实际分支查表；查不到的点由调用方兜底。
     */
    fun candidateProbeTimes(
        samples: List<OcrSample>,
        stepMs: Long,
        targetMs: Long = DEFAULT_TARGET_MS,
        maxDepth: Int = DEFAULT_MAX_DEPTH,
    ): List<Long> {
        val sorted = samples.sortedBy { it.timeMs }
        if (sorted.size < 2 || stepMs <= targetMs) return emptyList()
        val out = mutableListOf<Long>()
        for (index in 0 until sorted.lastIndex) {
            val left = sorted[index]
            val right = sorted[index + 1]
            if (!isBoundary(left.text, right.text)) continue
            expand(left.timeMs, right.timeMs, out, targetMs, maxDepth)
        }
        return out.distinct().sorted()
    }

    private fun expand(leftMs: Long, rightMs: Long, out: MutableList<Long>, targetMs: Long, depth: Int) {
        if (depth <= 0 || rightMs - leftMs <= targetMs) return
        val middle = leftMs + (rightMs - leftMs) / 2L
        if (middle <= leftMs || middle >= rightMs) return
        out += middle
        expand(leftMs, middle, out, targetMs, depth - 1)
        expand(middle, rightMs, out, targetMs, depth - 1)
    }

    private fun isBoundary(left: String, right: String): Boolean {
        val leftBlank = left.isBlank()
        val rightBlank = right.isBlank()
        return if (leftBlank || rightBlank) {
            leftBlank != rightBlank
        } else {
            HardCueMerger.similarity(left, right) < HardCueMerger.SIMILARITY_THRESHOLD
        }
    }

    private suspend fun probe(
        left: OcrSample,
        right: OcrSample,
        sampleAt: suspend (Long) -> OcrSample?,
        targetMs: Long,
        depth: Int,
    ): List<OcrSample> {
        if (depth <= 0 || right.timeMs - left.timeMs <= targetMs) return emptyList()
        val middleMs = (left.timeMs + right.timeMs) / 2L
        if (middleMs <= left.timeMs || middleMs >= right.timeMs) return emptyList()
        val middle = sampleAt(middleMs) ?: return emptyList()

        val leftBranch = if (isBoundary(left.text, middle.text)) {
            probe(left, middle, sampleAt, targetMs, depth - 1)
        } else {
            emptyList()
        }
        val rightBranch = if (isBoundary(middle.text, right.text)) {
            probe(middle, right, sampleAt, targetMs, depth - 1)
        } else {
            emptyList()
        }
        return leftBranch + middle + rightBranch
    }
}
