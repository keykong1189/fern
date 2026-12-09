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

/**
 * 相邻字幕合并；bbox 取并集。纯逻辑，便于 JVM 单测。
 *
 * v3.5.6-hotfix：OCR 对同一句在相邻帧的识别常有细微差异（大小写、个别字符噪声，
 * 如 bought / Ubought / boughtf）。仅靠字符编辑距离会把长句的 OCR 噪声判成不同句，
 * 因此叠加 token 级相似度，并从重复样本中挑更干净的代表文本。
 */
object HardCueMerger {
    const val FRAME_DURATION_MS = 500L
    const val MAX_GAP_MS = 700L
    /** 归一化文本相似度阈值：低于此值视为不同句。 */
    const val SIMILARITY_THRESHOLD = 0.68f
    /** 单个 token  fuzzy 匹配阈值。 */
    const val TOKEN_SIMILARITY = 0.70f

    fun normalizeText(text: String): String =
        text.trim().lowercase().replace(Regex("\\s+"), " ")

    private fun canonical(text: String): String =
        normalizeText(text).replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    /** 原始编辑距离相似度，取值 0..1；输入须已 canonical。 */
    private fun editSimilarity(a: String, b: String): Float {
        if (a == b) return 1f
        if (a.isEmpty() || b.isEmpty()) return 0f
        val prev = IntArray(b.length + 1) { it }
        val cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            for (j in 0..b.length) prev[j] = cur[j]
        }
        return 1f - prev[b.length].toFloat() / maxOf(a.length, b.length)
    }

    private fun tokenize(text: String): List<String> =
        canonical(text).split(' ').filter { it.isNotEmpty() }

    /**
     * token 级相似度：长句里个别 OCR 错词不应把同一句判成两句。
     * 贪心一对一匹配，避免重复 token 抬高分数。
     */
    private fun tokenSimilarity(a: String, b: String): Float {
        val left = tokenize(a)
        val right = tokenize(b)
        if (left.isEmpty() || right.isEmpty()) return 0f
        val used = BooleanArray(right.size)
        var matched = 0
        for (token in left) {
            var bestIndex = -1
            var bestScore = 0f
            for (index in right.indices) {
                if (used[index]) continue
                val score = editSimilarity(token, right[index])
                if (score > bestScore) {
                    bestScore = score
                    bestIndex = index
                }
            }
            if (bestScore >= TOKEN_SIMILARITY && bestIndex >= 0) {
                used[bestIndex] = true
                matched++
            }
        }
        return matched.toFloat() / maxOf(left.size, right.size)
    }

    /** 字符 + token 双重相似度：短噪声用字符，长句 OCR 漂移用 token。 */
    fun similarity(a: String, b: String): Float {
        val left = canonical(a)
        val right = canonical(b)
        return maxOf(editSimilarity(left, right), tokenSimilarity(left, right))
    }

    /**
     * 从同一句的多个 OCR 样本里选代表文本：优先与多数样本相近、长度接近中位数的版本。
     * 直接取最长会把叠加的乱码/重复片段写进字幕。
     */
    fun pickBestText(texts: List<String>): String {
        // 统一走文本清洗：写库与展示同源，旧库数据也由 HardCueDisplay 再清洗一次。
        val cleaned = texts.map(OcrTextCleanup::clean).filter { it.isNotBlank() }
        if (cleaned.isEmpty()) return ""
        if (cleaned.size == 1) return cleaned.first()
        val lengths = cleaned.map { it.length }.sorted()
        val median = lengths[lengths.size / 2].toFloat().coerceAtLeast(1f)
        var best = cleaned.first()
        var bestScore = Float.NEGATIVE_INFINITY
        for (index in cleaned.indices) {
            val candidate = cleaned[index]
            val others = cleaned.filterIndexed { otherIndex, _ -> otherIndex != index }.take(12)
            val average = if (others.isEmpty()) 1f else others.sumOf { similarity(candidate, it).toDouble() }.toFloat() / others.size
            val lengthPenalty = kotlin.math.abs(candidate.length - median) / median * 20f
            val shortPenalty = if (candidate.length < median * 0.6f) 8f else 0f
            val punctuationPenalty = candidate.count { !it.isLetterOrDigit() && !it.isWhitespace() } * 0.5f
            val score = average * 100f - lengthPenalty - shortPenalty - punctuationPenalty
            if (score > bestScore) {
                bestScore = score
                best = candidate
            }
        }
        return best
    }

    fun merge(
        samples: List<OcrSample>,
        maxGapMs: Long = MAX_GAP_MS,
        frameDurationMs: Long = FRAME_DURATION_MS,
        similarityThreshold: Float = SIMILARITY_THRESHOLD,
    ): List<HardCueDraft> {
        val result = mutableListOf<HardCueDraft>()
        val current = mutableListOf<OcrSample>()

        fun flush() {
            if (current.isEmpty()) return
            val text = pickBestText(current.map { it.text })
            if (text.isNotBlank()) {
                val box = current.map { it.box }.reduce(::union)
                result += HardCueDraft(
                    startMs = current.first().timeMs,
                    endMs = current.last().timeMs + frameDurationMs,
                    text = text,
                    box = box,
                )
            }
            current.clear()
        }

        samples.sortedBy { it.timeMs }.forEach { sample ->
            if (sample.text.isBlank()) return@forEach
            val representative = pickBestText(current.map { it.text })
            val lastText = current.lastOrNull()?.text.orEmpty()
            val sameCue = representative.isNotBlank() &&
                sample.timeMs <= current.last().timeMs + maxGapMs &&
                (similarity(representative, sample.text) >= similarityThreshold ||
                    similarity(lastText, sample.text) >= similarityThreshold)
            if (!sameCue) flush()
            current += sample
        }
        flush()
        return result
    }

    fun union(a: NormalizedBox, b: NormalizedBox): NormalizedBox {
        val left = minOf(a.x, b.x)
        val top = minOf(a.y, b.y)
        val right = maxOf(a.x + a.w, b.x + b.w)
        val bottom = maxOf(a.y + a.h, b.y + b.h)
        return NormalizedBox(left, top, right - left, bottom - top)
    }
}
