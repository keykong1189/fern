package com.vidlingo.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<Folder>>

    @Upsert
    suspend fun upsert(folder: Folder)

    /** 删除分类前先把该分类下的视频改为未分类，避免产生孤儿引用。 */
    @Transaction
    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteAndUnassign(id: String) {
        unassignMedia(id)
        deleteFolder(id)
    }

    @Query("UPDATE media_items SET folderId = NULL WHERE folderId = :folderId")
    suspend fun unassignMedia(folderId: String)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteFolder(id: String)
}
