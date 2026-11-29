package com.vidlingo.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DensityBucketDao {
    @Query("DELETE FROM density_bucket WHERE mediaItemId = :mediaItemId")
    suspend fun deleteForMedia(mediaItemId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(buckets: List<DensityBucket>)

    @Query("SELECT * FROM density_bucket WHERE mediaItemId = :mediaItemId AND tokenizerVersion = :version ORDER BY bucketIndex ASC")
    fun observeForMedia(mediaItemId: String, version: Int): Flow<List<DensityBucket>>

    @Query("SELECT * FROM density_bucket WHERE mediaItemId = :mediaItemId AND tokenizerVersion = :version ORDER BY bucketIndex ASC")
    suspend fun forMedia(mediaItemId: String, version: Int): List<DensityBucket>
}
