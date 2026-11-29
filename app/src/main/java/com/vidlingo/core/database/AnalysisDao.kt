package com.vidlingo.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface AnalysisDao {
    @Query("SELECT * FROM sentence_analysis WHERE sentenceHash = :hash")
    suspend fun get(hash: String): SentenceAnalysis?

    /** 生词释义：取最近一次成功分析的 words[].meaning / ipa。 */
    @Query("SELECT * FROM sentence_analysis WHERE status = 'SUCCESS' ORDER BY createdAt DESC")
    suspend fun allSuccessful(): List<SentenceAnalysis>

    @Query("SELECT * FROM sentence_analysis")
    suspend fun all(): List<SentenceAnalysis>

    @Upsert
    suspend fun upsertAll(items: List<SentenceAnalysis>)

    @Upsert
    suspend fun upsert(item: SentenceAnalysis)

    @Query("UPDATE sentence_analysis SET status = 'PENDING' WHERE sentenceHash = :hash")
    suspend fun markPending(hash: String)

    @Query("DELETE FROM sentence_analysis WHERE sentenceHash = :hash")
    suspend fun delete(hash: String)
}
