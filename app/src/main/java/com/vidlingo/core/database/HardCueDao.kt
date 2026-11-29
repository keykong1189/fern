package com.vidlingo.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HardCueDao {
    @Query("DELETE FROM hard_cue WHERE mediaItemId = :mediaItemId")
    suspend fun deleteForMedia(mediaItemId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(cues: List<HardCue>)

    @Query("SELECT * FROM hard_cue WHERE mediaItemId = :mediaItemId ORDER BY startMs ASC")
    fun observeForMedia(mediaItemId: String): Flow<List<HardCue>>

    /** 播放时按当前时间查覆盖中的硬字幕，取最晚开始的一条。 */
    @Query(
        """SELECT * FROM hard_cue
           WHERE mediaItemId = :mediaItemId AND startMs <= :timeMs AND endMs >= :timeMs
           ORDER BY startMs DESC LIMIT 1"""
    )
    suspend fun at(mediaItemId: String, timeMs: Long): HardCue?
}
