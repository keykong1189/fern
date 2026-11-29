package com.vidlingo.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ReviewCardDao {
    @Query("SELECT * FROM review_cards WHERE dueAt <= :now ORDER BY dueAt ASC")
    fun observeDue(now: Long): Flow<List<ReviewCard>>

    @Query("SELECT COUNT(*) FROM review_cards WHERE dueAt <= :now")
    fun observeDueCount(now: Long): Flow<Int>

    @Query("SELECT * FROM review_cards WHERE front = :word LIMIT 20")
    suspend fun findByFront(word: String): List<ReviewCard>

    @Query("SELECT * FROM review_cards WHERE lower(front) = lower(:word) LIMIT 20")
    suspend fun findByFrontInsensitive(word: String): List<ReviewCard>

    @Query("SELECT * FROM review_cards WHERE type = :type")
    suspend fun allByType(type: CardType): List<ReviewCard>

    @Query("SELECT * FROM review_cards")
    suspend fun all(): List<ReviewCard>

    @Upsert
    suspend fun upsertAll(cards: List<ReviewCard>)

    @Query("SELECT * FROM review_cards WHERE mediaItemId = :mediaItemId")
    suspend fun forMedia(mediaItemId: String): List<ReviewCard>

    @Query("SELECT * FROM review_cards WHERE id = :id")
    suspend fun getById(id: String): ReviewCard?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(card: ReviewCard)

    @Update
    suspend fun update(card: ReviewCard)

    /** 「忘记这个词」：保留卡片但回到 NEW，清空全部 FSRS/SM-2 复习记录。 */
    @Query(
        """UPDATE review_cards
           SET state = 'NEW', dueAt = :nowMs, stability = 0, difficulty = 0,
               reps = 0, lastReviewAt = 0, lapses = 0,
               easeFactor = 2.5, interval = 0, repetitions = 0
           WHERE id = :id"""
    )
    suspend fun resetCard(id: String, nowMs: Long)
}
