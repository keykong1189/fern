package com.vidlingo.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

/** v1.5 视频分类。旧视频 folderId = null，表示「未分类」。 */
@Entity(tableName = "folders")
data class Folder(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)
