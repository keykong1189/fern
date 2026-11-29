package com.vidlingo.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDao {
    @Query("SELECT * FROM media_items ORDER BY importedAt DESC")
    fun observeAll(): Flow<List<MediaItem>>

    @Query("SELECT * FROM media_items WHERE id = :id")
    suspend fun getById(id: String): MediaItem?

    @Query("SELECT * FROM media_items")
    suspend fun all(): List<MediaItem>

    @Upsert
    suspend fun upsert(item: MediaItem)

    @Upsert
    suspend fun upsertAll(items: List<MediaItem>)

    @Query("UPDATE media_items SET lastPositionMs = :positionMs WHERE id = :id")
    suspend fun updatePosition(id: String, positionMs: Long)

    @Query("UPDATE media_items SET subtitleTrackId = :subtitleUri WHERE id = :id")
    suspend fun updateSubtitle(id: String, subtitleUri: String?)

    /** v2.3.1：SAF 授权失效后重新绑定媒体文件 URI。 */
    @Query("UPDATE media_items SET uri = :uri WHERE id = :id")
    suspend fun updateUri(id: String, uri: String)

    @Query("UPDATE media_items SET folderId = :folderId WHERE id = :id")
    suspend fun updateFolder(id: String, folderId: String?)

    @Query("UPDATE media_items SET contentKind = :kind WHERE id = :id")
    suspend fun updateContentKind(id: String, kind: ContentKind)

    @Query("UPDATE media_items SET lastPositionMs = :positionMs, lastPlayedAt = :playedAt WHERE id = :id")
    suspend fun updatePlayback(id: String, positionMs: Long, playedAt: Long)

    @Query("DELETE FROM media_items WHERE id = :id")
    suspend fun delete(id: String)
}
