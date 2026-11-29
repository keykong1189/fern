package com.vidlingo.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface WordEntryDao {
    @Query("DELETE FROM word_entry WHERE mediaItemId = :mediaItemId")
    suspend fun deleteForMedia(mediaItemId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<WordEntry>)

    /**
     * 跨集统计：出现集数 + 总次数 + 最近添加/最后出现位置。
     * 子查询走 idx_word_entry_word，拿同一行的 mediaItemId 与 lastStartMs，避免 MAX 错配。
     */
    @Query(
        """SELECT w.word AS word,
                  COUNT(DISTINCT w.mediaItemId) AS mediaCount,
                  SUM(w.count) AS totalCount,
                  MAX(w.touchedAt) AS touchedAt,
                  (SELECT w2.lastStartMs FROM word_entry w2
                   WHERE w2.word = w.word
                   ORDER BY w2.touchedAt DESC, w2.lastStartMs DESC LIMIT 1) AS lastStartMs,
                  (SELECT w2.mediaItemId FROM word_entry w2
                   WHERE w2.word = w.word
                   ORDER BY w2.touchedAt DESC, w2.lastStartMs DESC LIMIT 1) AS lastMediaItemId
           FROM word_entry w
           GROUP BY w.word
           ORDER BY totalCount DESC"""
    )
    suspend fun aggregateAcrossMedia(): List<WordAggregate>

    @Query("SELECT COUNT(DISTINCT mediaItemId) FROM word_entry")
    suspend fun coveredMediaCount(): Int

    /** 本集词频，降序。 */
    @Query("SELECT * FROM word_entry WHERE mediaItemId = :mediaItemId AND tokenizerVersion = :version ORDER BY count DESC")
    suspend fun forMedia(mediaItemId: String, version: Int): List<WordEntry>

    @Query("SELECT * FROM word_entry WHERE word = :word ORDER BY count DESC")
    suspend fun forWord(word: String): List<WordEntry>

    @Query("SELECT COUNT(*) FROM word_entry WHERE mediaItemId = :mediaItemId AND tokenizerVersion = :version")
    suspend fun countForMedia(mediaItemId: String, version: Int): Int

    @Query("SELECT * FROM word_entry")
    suspend fun all(): List<WordEntry>
}

data class WordAggregate(
    val word: String,
    val mediaCount: Int,
    val totalCount: Int,
    val touchedAt: Long = 0L,
    val lastStartMs: Long = 0L,
    val lastMediaItemId: String = "",
)
