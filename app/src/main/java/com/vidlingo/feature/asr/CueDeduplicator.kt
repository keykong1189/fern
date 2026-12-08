package com.vidlingo.feature.asr

import com.vidlingo.core.database.CueEntity

/**
 * 落库前相邻完全重复 cue 去重合并（ASR 幻觉：同一句连续吐两遍）。
 *
 * 只处理「相邻且文本归一化后完全相同」的 cue，保留首条的时间起点、合并末条终点、
 * speakerId 取首条。非相邻重复不动（可能是有意重复）。
 */
object CueDeduplicator {

    fun dedupe(cues: List<AsrSegment>): List<AsrSegment> {
        if (cues.isEmpty()) return cues
        val out = mutableListOf<AsrSegment>()
        for (raw in cues) {
            val cue = raw.copy(text = foldSelfRepeat(raw.text))
            val last = out.lastOrNull()
            if (last != null && isDuplicateOrFragment(last.text, cue.text)) {
                out[out.size - 1] = last.copy(endMs = maxOf(last.endMs, cue.endMs))
            } else {
                out += cue
            }
        }
        return out
    }

    /** 落库实体版本：相邻重复 en 文本合并，保留首条起点/说话人、末条终点。 */
    fun dedupeEntities(cues: List<CueEntity>): List<CueEntity> {
        if (cues.isEmpty()) return cues
        val out = mutableListOf<CueEntity>()
        for (raw in cues) {
            val cue = raw.copy(en = foldSelfRepeat(raw.en))
            val last = out.lastOrNull()
            if (last != null && isDuplicateOrFragment(last.en, cue.en)) {
                out[out.size - 1] = last.copy(endMs = maxOf(last.endMs, cue.endMs))
            } else {
                out += cue
            }
        }
        return out
    }

    /**
     * 当前 cue 与前一条重复，或是前一条的后缀/子集（ASR 幻觉断头话）→ 剔除。
     * 用「词」而非字符判断，避免 idine 这类巧合子串误伤。
     */
    private fun isDuplicateOrFragment(previous: String, current: String): Boolean {
        val prevWords = words(previous)
        val curWords = words(current)
        if (prevWords.isEmpty() || curWords.isEmpty()) return false
        if (prevWords == curWords) return true
        if (curWords.size > prevWords.size) return false
        // 当前 cue 是前一条的词级前缀或后缀（幻觉断头话：I didn't start | I didn）。
        // 末词允许 ASR 截断（didn't → didn），其余词必须严格相等。
        fun samePrefix(a: String, b: String): Boolean {
            val x = a.replace(Regex("[^a-z0-9]"), "")
            val y = b.replace(Regex("[^a-z0-9]"), "")
            return x == y || x.startsWith(y) || y.startsWith(x)
        }
        fun matches(a: List<String>, b: List<String>): Boolean =
            a.dropLast(1) == b.dropLast(1) && samePrefix(a.last(), b.last())
        return matches(prevWords.take(curWords.size), curWords) ||
            matches(prevWords.takeLast(curWords.size), curWords)
    }

    /**
     * 单条 cue 内自重复折叠：尾部若干词与开头词序列重复时，截掉尾部。
     * I didn't start I didn → I didn't start（尾部 "I didn" 与开头重复）。
     * 只折叠尾部与开头的完整词序列重复，避免误伤合法重复词。
     */
    private fun foldSelfRepeat(text: String): String {
        val original = text.trim().split(Regex("\\s+"))
        if (original.size < 3) return text
        val normalized = original.map { it.lowercase().replace(Regex("[^a-z0-9]"), "") }
        // 从长到短尝试尾部 k 词是否与开头 k 词相同（允许 ASR 截断前缀，如 didn't→didn）
        for (k in (original.size / 2) downTo 1) {
            val head = normalized.take(k)
            val tail = normalized.takeLast(k)
            // 严格相等，或仅最后一个词是前缀截断（didn't→didn，避免 i|it 误伤）
            val exact = head == tail
            val truncatedTail = k > 1 && head.dropLast(1) == tail.dropLast(1) &&
                head.last().startsWith(tail.last())
            if (exact || truncatedTail) {
                return original.dropLast(k).joinToString(" ")
            }
        }
        return text
    }

    private fun words(text: String): List<String> =
        text.trim().lowercase().split(Regex("\\s+"))
            .map { it.replace(Regex("^[^a-z0-9]+|[^a-z0-9]+$"), "") }
            .filter { it.isNotEmpty() }

    private fun normalize(text: String): String =
        text.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim().replace(Regex("\\s+"), " ")
}
