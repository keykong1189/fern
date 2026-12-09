package com.vidlingo.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface CueDao {
    @Query("DELETE FROM cue WHERE mediaItemId = :mediaItemId")
    suspend fun deleteForMedia(mediaItemId: String)

    @Query("DELETE FROM cue WHERE mediaItemId = :mediaItemId AND source = :source")
    suspend fun deleteForMediaAndSource(mediaItemId: String, source: String)

    @Query("SELECT DISTINCT mediaItemId FROM cue WHERE source = 'ASR'")
    suspend fun asrMediaIds(): List<String>

    /** 诊断导出：全量 cue，按媒体+时间排序。 */
    @Query("SELECT * FROM cue ORDER BY mediaItemId, startMs")
    suspend fun all(): List<CueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(cues: List<CueEntity>)

    @Query("SELECT * FROM cue WHERE mediaItemId = :mediaItemId ORDER BY startMs ASC")
    suspend fun getForMedia(mediaItemId: String): List<CueEntity>

    /** 用户人工纠错：按媒体+原起止时间定位单句，可同时改文本、说话人与时间轴。 */
    @Query(
        "UPDATE cue SET en = :en, raw = :raw, speakerId = :speakerId, " +
            "startMs = :newStartMs, endMs = :newEndMs " +
            "WHERE mediaItemId = :mediaItemId AND startMs = :startMs AND endMs = :endMs",
    )
    suspend fun updateEdited(
        mediaItemId: String,
        startMs: Long,
        endMs: Long,
        en: String,
        raw: String,
        speakerId: Int?,
        newStartMs: Long,
        newEndMs: Long,
    ): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(cue: CueEntity)

    @Query("DELETE FROM cue WHERE mediaItemId = :mediaItemId AND startMs = :startMs AND endMs = :endMs")
    suspend fun deleteAt(mediaItemId: String, startMs: Long, endMs: Long)

    /** otherOccurrences：走 idx_cue_en，最多 5 条。 */
    @Query("SELECT * FROM cue WHERE en LIKE '%' || :word || '%' COLLATE NOCASE LIMIT 5")
    suspend fun searchByEn(word: String): List<CueEntity>

    /** 生词详情：跨集全量候选句，调用方再按分词边界过滤子串误命中。 */
    @Query("SELECT * FROM cue WHERE en LIKE '%' || :word || '%' COLLATE NOCASE ORDER BY mediaItemId, startMs")
    suspend fun searchAllByEn(word: String): List<CueEntity>
}
