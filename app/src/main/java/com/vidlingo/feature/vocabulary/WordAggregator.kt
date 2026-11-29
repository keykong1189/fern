package com.vidlingo.feature.vocabulary

import com.vidlingo.core.database.WordEntry

/** 同一个词在多集的合并口径；与 WordEntryDao.aggregateAcrossMedia 的子查询顺序一致。 */
data class WordMerge(
    val word: String,
    val mediaCount: Int,
    val totalCount: Int,
    val lastMediaItemId: String,
    val lastStartMs: Long,
    val touchedAt: Long,
)

object WordAggregator {
    fun merge(word: String, entries: List<WordEntry>): WordMerge {
        val latest = entries.maxWithOrNull(
            compareBy<WordEntry> { it.touchedAt }.thenBy { it.lastStartMs },
        )
        return WordMerge(
            word = word,
            mediaCount = entries.map { it.mediaItemId }.distinct().size,
            totalCount = entries.sumOf { it.count },
            lastMediaItemId = latest?.mediaItemId.orEmpty(),
            lastStartMs = latest?.lastStartMs ?: 0L,
            touchedAt = latest?.touchedAt ?: 0L,
        )
    }
}
