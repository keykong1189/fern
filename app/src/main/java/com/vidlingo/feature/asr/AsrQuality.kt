package com.vidlingo.feature.asr

import kotlin.math.abs

/**
 * 识别引擎在纯音乐/环境音片段上会产生 `[Birds]` / `(crying)` / `*Slurp*` 一类音效幻觉字幕。
 * 这类文本不是可学习的语言内容，写库前过滤，并把用户引导到「识别画面硬字幕」。
 */
object AsrQuality {
    // v3.5.7-hotfix：补 `*Slurp*` 星号拟声词变体（截图实测高频幻觉格式）。
    private val AmbientCaption = Regex("""^\s*([\[(（][^\]\)）]{1,48}[\])）]|\*[^\*]{1,48}\*)\s*$""")

    // 句首的 `*Slurp* ` 前缀剥离，保留后面的真实人声文本。
    private val AmbientPrefix = Regex("""^\s*([\[(（][^\]\)）]{1,48}[\])）]|\*[^\*]{1,48}\*)\s*""")

    // 超长且无句读标点的 segment 几乎必然是 识别引擎对背景音块输出的幻觉长句。
    private val SentencePunct = Regex("""[.!?。！？]""")

    // 截图实测 heartless. 循环间隔 3~6s；窗口放宽到 15s 才能覆盖，30s 外的真实重复仍保留。
    private const val REPEAT_WINDOW_MS = 15_000L
    private const val NEAR_START_MS = 3_000L

    fun isAmbientCaption(text: String): Boolean = AmbientCaption.matches(text)

    /** 剥掉句首音效标注（`*Slurp* Oh, baby.` → `Oh, baby.`），剥离后为空则按幻觉丢弃。 */
    fun stripAmbientPrefix(text: String): String = AmbientPrefix.replace(text, "").trim()

    /** 超过 12s 且全句无标点的 segment：真实对话几乎不可能，判为幻觉长句。 */
    fun isSuspiciouslyLong(segment: AsrSegment): Boolean =
        segment.endMs - segment.startMs > 12_000L && !SentencePunct.containsMatchIn(segment.text)

    /**
     * 过滤环境音幻觉后仍可学习的片段；全部无效时返回空列表。
     * 同时剥离句首拟声词前缀，让翻译和学习拿到干净文本。
     */
    fun usableSegments(segments: List<AsrSegment>): List<AsrSegment> =
        segments
            .filterNot { isAmbientCaption(it.text) }
            .map { segment -> segment.copy(text = stripAmbientPrefix(segment.text)) }
            .filterNot { it.text.isBlank() || isSuspiciouslyLong(it) }

    // 长句切分已全部交给 SpeakerAwareCueBuilder（标点+换人+500ms兜底）。
    // 原 splitLongSegments / splitOne / splitText / splitSentence / findBoundary 已删除：
    // 不再按字符数(160)/时长(8s)/连词(and/but/or)强行切句。

    /**
     * 相邻块重叠 + 边界附近近似重复去重。时间接近（重叠或起点差 ≤3s）且文本相似时，
     * 保留更长的一句，避免「You could have made a toast.」盖掉「…with this.」。
     */
    fun dedupeOverlap(segments: List<AsrSegment>): List<AsrSegment> {
        val kept = mutableListOf<AsrSegment>()
        for (seg in segments.sortedBy { it.startMs }) {
            val index = kept.indexOfLast { prev ->
                val overlapMs = minOf(prev.endMs, seg.endMs) - maxOf(prev.startMs, seg.startMs)
                (overlapMs > 0L || abs(prev.startMs - seg.startMs) <= NEAR_START_MS) &&
                    similar(prev.text, seg.text)
            }
            if (index < 0) {
                kept += seg
            } else {
                val prev = kept[index]
                if (seg.text.length > prev.text.length) {
                    kept[index] = seg.copy(
                        startMs = minOf(prev.startMs, seg.startMs),
                        endMs = maxOf(prev.endMs, seg.endMs),
                    )
                }
            }
        }
        return kept
    }

    /**
     * 连续重复过滤：识别引擎在背景音上会输出 `heartless.` / `hahaha.` 幻觉循环。
     * 归一化后相同、间隔 <15s 且 ≤30 字符的重复句只保留第一句。
     * 按文本记录上一次出现位置，循环中间夹了不同短句也能抓到后续重复。
     */
    fun dedupeRepeats(segments: List<AsrSegment>): List<AsrSegment> {
        val kept = mutableListOf<AsrSegment>()
        val lastByText = mutableMapOf<String, AsrSegment>()
        for (seg in segments.sortedBy { it.startMs }) {
            val key = normalize(seg.text)
            val last = lastByText[key]
            val duplicate = last != null &&
                key.isNotEmpty() &&
                seg.text.length <= 30 &&
                seg.startMs - last.endMs < REPEAT_WINDOW_MS
            if (!duplicate) kept += seg
            lastByText[key] = seg
        }
        return kept
    }

    private fun similar(a: String, b: String): Boolean {
        val x = normalize(a)
        val y = normalize(b)
        if (x.isEmpty() || y.isEmpty()) return false
        if (x == y) return true
        val shorter = minOf(x.length, y.length)
        // 一段完全包含另一段（边界处识别引擎常一边多识别几个词），20 字符以上才判定。
        // 门槛过低会把「Arthur, look at me.」这类短句当作「…I just came to see…」
        // 长句的重复而吞掉，造成漏句（bro.mp4 4871s 实测）。
        if (shorter >= 20 && (x.contains(y) || y.contains(x))) return true
        // 编辑距离仅对较长句启用，避免 O(n²) 长文本开销和短句误判。
        if (shorter < 20 || x.length > 200 || y.length > 200) return false
        val distance = levenshtein(x, y)
        return distance.toDouble() / shorter <= 0.25
    }

    private fun normalize(text: String): String =
        text.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), "").trim()

    private fun levenshtein(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in a.indices) {
            val curr = IntArray(b.length + 1) { it }
            curr[0] = i + 1
            for (j in b.indices) {
                curr[j + 1] = minOf(
                    curr[j] + 1,
                    prev[j + 1] + 1,
                    prev[j] + if (a[i] == b[j]) 0 else 1,
                )
            }
            prev = curr
        }
        return prev[b.length]
    }

    /**
     * 折叠句内连续重复：识别引擎在静音/背景音上会输出
     * `no nodules no nodules no nodules`、`hold on hold on hold on` 这类幻觉循环。
     * 只折叠完全相同的连续短语（1~4 词），保留 `never say never again` 这类非连续重复。
     */
    fun collapseIntraSentenceRepeat(text: String): String {
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size < 3) return text
        for (n in 1..4) {
            var i = 0
            while (i + 2 * n <= words.size) {
                if (words.subList(i, i + n) == words.subList(i + n, i + 2 * n)) {
                    var end = i + 2 * n
                    while (end + n <= words.size && words.subList(end, end + n) == words.subList(i, i + n)) {
                        end += n
                    }
                    val phrase = words.subList(i, i + n)
                    var tail = words.subList(end, words.size)
                    // `hold on hold on hold on hold` 的尾部 `hold` 是短语的不完整前缀，一并清掉。
                    if (tail.isNotEmpty() && tail.size < n && phrase.take(tail.size) == tail) {
                        tail = emptyList()
                    }
                    val collapsed = (words.subList(0, i + n) + tail).joinToString(" ")
                    // 递归处理嵌套/连续多段重复，结果变短才继续。
                    return if (collapsed.length < text.length) collapseIntraSentenceRepeat(collapsed) else text
                }
                i++
            }
        }
        return text
    }
}
