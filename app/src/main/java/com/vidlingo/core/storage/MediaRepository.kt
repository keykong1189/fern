package com.vidlingo.core.storage

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import com.vidlingo.core.database.AppDatabase
import com.vidlingo.core.database.ContentKind
import com.vidlingo.core.database.CueDao
import com.vidlingo.core.database.DensityBucketDao
import com.vidlingo.core.database.Folder
import com.vidlingo.core.database.FolderDao
import com.vidlingo.core.database.HardCueDao
import com.vidlingo.core.database.MediaDao
import com.vidlingo.core.database.MediaItem
import com.vidlingo.core.database.MediaSourceType
import com.vidlingo.core.database.WordEntryDao
import com.vidlingo.core.dispatchers.DispatcherProvider
import com.vidlingo.core.subtitle.SubtitleAutoMatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    database: AppDatabase,
    private val dispatchers: DispatcherProvider,
    private val folderDao: FolderDao,
    private val cueDao: CueDao,
    private val wordEntryDao: WordEntryDao,
    private val densityBucketDao: DensityBucketDao,
    private val hardCueDao: HardCueDao,
    private val settingsRepository: SettingsRepository,
) {
    private val dao: MediaDao = database.mediaDao()

    fun observeAll(): Flow<List<MediaItem>> = dao.observeAll()

    /** v1.5 分类胶囊数据源。 */
    fun observeFolders(): Flow<List<Folder>> = folderDao.observeAll()

    suspend fun createFolder(name: String): Folder = withContext(dispatchers.io) {
        val folder = Folder(name = name.trim())
        folderDao.upsert(folder)
        folder
    }

    suspend fun deleteFolder(id: String) = withContext(dispatchers.io) { folderDao.deleteAndUnassign(id) }

    /** SAF 授权失效后重新绑定视频 URI，并持久化读权限。 */
    suspend fun reauthorizeMedia(id: String, uri: Uri) = withContext(dispatchers.io) {
        // ACTION_OPEN_DOCUMENT 只授予 READ；同时请求 WRITE 会让整个持久化失败。
        SafUtils.persistReadPermission(context, uri)
        dao.updateUri(id, uri.toString())
    }

    suspend fun moveToFolder(mediaId: String, folderId: String?) = withContext(dispatchers.io) {
        dao.updateFolder(mediaId, folderId)
    }

    /** 删除视频本身及可直接按 mediaId 索引的派生数据；视频文件不删（SAF 无写权限）。 */
    suspend fun deleteMedia(id: String) = withContext(dispatchers.io) {
        cueDao.deleteForMedia(id)
        wordEntryDao.deleteForMedia(id)
        densityBucketDao.deleteForMedia(id)
        hardCueDao.deleteForMedia(id)
        dao.delete(id)
    }

    suspend fun import(uri: Uri, displayName: String): MediaItem = withContext(dispatchers.io) {
        SafUtils.persistReadPermission(context, uri)
        val retriever = MediaMetadataRetriever()
        var durationMs = 0L
        var width = 0
        var height = 0
        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
        } catch (_: Exception) {
            // 元数据不可用时仍允许导入，播放时通过 onVideoSizeChanged 补齐
        } finally {
            runCatching { retriever.release() }
        }
        val treeUri = settingsRepository.mediaTreeUri.first()?.let { runCatching { it.toUri() }.getOrNull() }
        val siblingSubtitle = SubtitleAutoMatcher
            .findSiblingSubtitles(context, uri, displayName, treeUri)
            .firstOrNull()
            ?.let { candidate ->
                SafUtils.persistReadPermission(context, candidate.uri)
                candidate.uri.toString()
            }
        val item = MediaItem(
            uri = uri.toString(),
            displayName = displayName,
            durationMs = durationMs,
            width = width,
            height = height,
            subtitleTrackId = siblingSubtitle,
            contentKind = ContentKind.fromDimensions(width, height),
        )
        dao.upsert(item)
        item
    }

    /** 公开 HTTP(S) 直链导入；不做视频探测，播放/缓存由 ExoPlayer 处理。 */
    suspend fun importNetwork(url: String, displayName: String): MediaItem = withContext(dispatchers.io) {
        val item = MediaItem(
            uri = url,
            displayName = displayName.ifBlank { url.substringAfterLast('/').takeIf { it.isNotBlank() } ?: "网络视频" },
            sourceType = MediaSourceType.NETWORK,
            videoUrl = url,
        )
        dao.upsert(item)
        item
    }

    /** 失效清理：本地 SAF 文件不可读，或网络直链 HEAD 返回 4xx/5xx。 */
    suspend fun findInvalidMedia(): List<MediaItem> = withContext(dispatchers.io) {
        dao.all().filter { item ->
            when (item.sourceType) {
                MediaSourceType.LOCAL -> MediaUriAccess.isInvalid(
                    uri = item.uri,
                    open = { raw -> context.contentResolver.openAssetFileDescriptor(raw.toUri(), "r") },
                    onError = { raw, error ->
                        Log.w(
                            TAG,
                            "SAF read grant lost: mediaId=${item.id}, uri=$raw, " +
                                "${error.javaClass.simpleName}: ${error.message}",
                        )
                    },
                )
                MediaSourceType.NETWORK -> runCatching {
                    val url = item.videoUrl ?: return@runCatching true
                    val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
                        requestMethod = "HEAD"
                        connectTimeout = 6_000
                        readTimeout = 6_000
                    }
                    try { conn.responseCode >= 400 } finally { conn.disconnect() }
                }.getOrDefault(true)
            }
        }
    }

    suspend fun deleteMedia(ids: List<String>) = withContext(dispatchers.io) {
        ids.forEach { id ->
            cueDao.deleteForMedia(id)
            wordEntryDao.deleteForMedia(id)
            densityBucketDao.deleteForMedia(id)
            hardCueDao.deleteForMedia(id)
            dao.delete(id)
        }
    }

    suspend fun updatePosition(id: String, positionMs: Long) = withContext(dispatchers.io) {
        dao.updatePlayback(id, positionMs, System.currentTimeMillis())
    }

    suspend fun updateSubtitle(id: String, subtitleUri: String?) = withContext(dispatchers.io) {
        dao.updateSubtitle(id, subtitleUri)
    }

    /** v2.0 播放页形态手动覆盖：菜单切换后持久保存，下次进入沿用。 */
    suspend fun setContentKind(id: String, kind: ContentKind) = withContext(dispatchers.io) {
        dao.updateContentKind(id, kind)
    }

    suspend fun getById(id: String): MediaItem? = withContext(dispatchers.io) { dao.getById(id) }

    private companion object {
        const val TAG = "MediaRepository"
    }
}
