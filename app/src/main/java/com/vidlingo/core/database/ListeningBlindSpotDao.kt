package com.vidlingo.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ListeningBlindSpotDao {
    @Query("SELECT * FROM listening_blind_spots ORDER BY count DESC")
    fun observeAll(): Flow<List<ListeningBlindSpot>>

    /** 按混淆类型聚合，输出「你最常听错的是 th 音」这类洞察。 */
    @Query(
        """SELECT confusionType, SUM(count) AS totalCount
           FROM listening_blind_spots
           GROUP BY confusionType
           ORDER BY totalCount DESC"""
    )
    suspend fun aggregateByType(): List<BlindSpotTypeAggregate>

    @Query("SELECT * FROM listening_blind_spots WHERE confusionType = :type ORDER BY count DESC, lastAt DESC")
    suspend fun forType(type: String): List<ListeningBlindSpot>

    @Query("SELECT * FROM listening_blind_spots")
    suspend fun all(): List<ListeningBlindSpot>

    @Upsert
    suspend fun upsertAll(spots: List<ListeningBlindSpot>)

    /** 同类错误按 wrong/correct 合并计数；同时刷新最近一次的原句与片段，便于回放。 */
    @Query(
        """INSERT INTO listening_blind_spots
           (id, confusionType, wrong, correct, count, lastAt, mediaItemId, contextSentence, clipStartMs, clipEndMs)
           VALUES (:id, :type, :wrong, :correct, 1, :now, :mediaItemId, :contextSentence, :clipStartMs, :clipEndMs)
           ON CONFLICT(id) DO UPDATE SET
             count = count + 1,
             lastAt = excluded.lastAt,
             mediaItemId = excluded.mediaItemId,
             contextSentence = excluded.contextSentence,
             clipStartMs = excluded.clipStartMs,
             clipEndMs = excluded.clipEndMs"""
    )
    suspend fun upsert(
        id: String,
        type: String,
        wrong: String,
        correct: String,
        now: Long,
        mediaItemId: String = "",
        contextSentence: String = "",
        clipStartMs: Long = 0L,
        clipEndMs: Long = 0L,
    )
}

data class BlindSpotTypeAggregate(
    val confusionType: String,
    val totalCount: Int,
)
