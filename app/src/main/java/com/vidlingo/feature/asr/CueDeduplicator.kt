package com.vidlingo.feature.asr

import com.vidlingo.core.database.CueEntity

/**
 * 落库前相邻【完全重复】cue 去重合并（ASR 幻觉：同一句连续吐两遍）。
 *
 * 只处理「相邻且文本归一化后完全相同」的 cue，保留首条的时间起点、合并末条终点、
 * speakerId 取首条。**不做前后缀包含/子串吞噬**——那会吞掉合法的长句。
 */
object CueDeduplicator {

    fun dedupe(cues: List<AsrSegment>): List<AsrSegment> {
        if (cues.isEmpty()) return cues
        val out = mutableListOf<AsrSegment>()
        for (raw in cues) {
            val last = out.lastOrNull()
            if (last != null && words(last.text) == words(raw.text)) {
                out[out.size - 1] = last.copy(endMs = maxOf(last.endMs, raw.endMs))
            } else {
                out += raw
            }
        }
        return out
    }

    /** 落库实体版本：相邻完全重复 en 文本合并，保留首条起点/说话人、末条终点。 */
    fun dedupeEntities(cues: List<CueEntity>): List<CueEntity> {
        if (cues.isEmpty()) return cues
        val out = mutableListOf<CueEntity>()
        for (raw in cues) {
            val last = out.lastOrNull()
            if (last != null && words(last.en) == words(raw.en)) {
                out[out.size - 1] = last.copy(endMs = maxOf(last.endMs, raw.endMs))
            } else {
                out += raw
            }
        }
        return out
    }

    private fun words(text: String): List<String> =
        text.trim().lowercase().split(Regex("\\s+"))
            .map { it.replace(Regex("^[^a-z0-9]+|[^a-z0-9]+$"), "") }
            .filter { it.isNotEmpty() }
}
