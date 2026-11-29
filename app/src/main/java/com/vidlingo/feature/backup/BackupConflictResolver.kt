package com.vidlingo.feature.backup

import com.vidlingo.core.database.ListeningBlindSpot
import com.vidlingo.core.database.MediaItem
import com.vidlingo.core.database.ReviewCard
import com.vidlingo.core.database.SentenceAnalysis
import com.vidlingo.core.database.WordEntry

/** 纯合并策略，所有判定走 JVM 单测；与 Room DAO 无关。 */
object BackupConflictResolver {
    /** 同 ID 卡保留 lastReviewAt 较新的一方；相等时保留本地。 */
    fun mergeCards(local: List<ReviewCard>, incoming: List<ReviewCard>): List<ReviewCard> {
        val result = LinkedHashMap(local.associateBy { it.id })
        incoming.forEach { card ->
            val existing = result[card.id]
            if (existing == null || card.lastReviewAt > existing.lastReviewAt) {
                result[card.id] = card
            }
        }
        return result.values.toList()
    }

    /** 同 ID 媒体不覆盖本地 URI/元数据；仅当导入方 lastPositionMs 更大时同步进度。 */
    fun mergeMedia(local: List<MediaItem>, incoming: List<MediaBackup>): List<MediaBackup> {
        val result = LinkedHashMap(local.associate { it.id to it.toBackup() })
        incoming.forEach { media ->
            val existing = result[media.id]
            if (existing == null || media.lastPositionMs > existing.lastPositionMs) {
                result[media.id] = if (existing == null) {
                    media
                } else {
                    existing.copy(lastPositionMs = media.lastPositionMs)
                }
            }
        }
        return result.values.toList()
    }

    /** 同 (word, mediaItemId) 按 tokenizerVersion 比较，新版本覆盖旧版本。 */
    fun mergeWords(local: List<WordEntry>, incoming: List<WordEntry>): List<WordEntry> {
        val result = LinkedHashMap(local.associateBy { wordKey(it) })
        incoming.forEach { word ->
            val existing = result[wordKey(word)]
            if (existing == null || word.tokenizerVersion > existing.tokenizerVersion) {
                result[wordKey(word)] = word
            }
        }
        return result.values.toList()
    }

    /** 盲区按 id 合并，最近发生或累计次数更高的导入记录覆盖旧记录。 */
    fun mergeBlindSpots(
        local: List<ListeningBlindSpot>,
        incoming: List<ListeningBlindSpot>,
    ): List<ListeningBlindSpot> {
        val result = LinkedHashMap(local.associateBy { it.id })
        incoming.forEach { spot ->
            val existing = result[spot.id]
            if (existing == null || spot.lastAt > existing.lastAt ||
                (spot.lastAt == existing.lastAt && spot.count > existing.count)
            ) {
                result[spot.id] = spot
            }
        }
        return result.values.toList()
    }

    /** 分析缓存按 sentenceHash 合并，保留 createdAt 较新的一条。 */
    fun mergeAnalysis(
        local: List<SentenceAnalysis>,
        incoming: List<SentenceAnalysis>,
    ): List<SentenceAnalysis> {
        val result = LinkedHashMap(local.associateBy { it.sentenceHash })
        incoming.forEach { item ->
            val existing = result[item.sentenceHash]
            if (existing == null || item.createdAt > existing.createdAt) {
                result[item.sentenceHash] = item
            }
        }
        return result.values.toList()
    }

    private fun wordKey(word: WordEntry): String = "${word.word}|${word.mediaItemId}"
}

private fun MediaItem.toBackup(): MediaBackup = MediaBackup(
    id = id,
    uri = uri,
    displayName = displayName,
    durationMs = durationMs,
    lastPositionMs = lastPositionMs,
    importedAt = importedAt,
    width = width,
    height = height,
    subtitleTrackId = subtitleTrackId,
)
