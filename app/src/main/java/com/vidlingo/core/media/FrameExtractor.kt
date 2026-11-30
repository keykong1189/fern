package com.vidlingo.core.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import androidx.core.net.toUri
import com.vidlingo.core.dispatchers.DispatcherProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** 抽帧接口：UI 与 Worker 只依赖该接口，便于 JVM/模拟器 fake。 */
interface FrameExtractor {
    suspend fun extractFrame(videoUri: String, timeMs: Long): Bitmap?
}

object FramePolicy {
    fun sanitizeTimeMs(timeMs: Long): Long = timeMs.coerceAtLeast(0L)

    fun uriLooksUsable(uri: String): Boolean {
        val value = uri.trim()
        return value.startsWith("content://") || value.startsWith("file://") || value.startsWith("/")
    }
}

/**
 * MediaMetadataRetriever 实现，全部在 IO 线程执行。
 *
 * v3.5.6-hotfix：
 * 1) 用 OPTION_CLOSEST 解码到精确时间点。CLOSEST_SYNC 只返回最近关键帧，
 *    长 GOP 视频（本例 I 帧间隔 10.67s）会让 500ms 抽帧反复拿到同一帧，硬字幕大量漏识别。
 * 2) 同一 uri 复用 retriever，避免每帧 setDataSource（OPTION_CLOSEST 需要反复解码，
 *    重建 retriever 会让抽帧慢一个数量级）。更换 uri 或出错时释放。
 */
class MediaMetadataFrameExtractor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: DispatcherProvider,
) : FrameExtractor {
    private val mutex = Mutex()
    private var cachedUri: String? = null
    private var cachedRetriever: MediaMetadataRetriever? = null

    override suspend fun extractFrame(videoUri: String, timeMs: Long): Bitmap? = withContext(dispatchers.io) {
        if (!FramePolicy.uriLooksUsable(videoUri)) return@withContext null
        mutex.withLock {
            val retriever = obtainRetriever(videoUri) ?: return@withLock null
            try {
                retriever.getFrameAtTime(
                    FramePolicy.sanitizeTimeMs(timeMs) * 1_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST,
                )
            } catch (_: Exception) {
                releaseRetriever()
                null
            }
        }
    }

    private fun obtainRetriever(videoUri: String): MediaMetadataRetriever? {
        if (cachedUri == videoUri) {
            cachedRetriever?.let { return it }
        }
        releaseRetriever()
        return try {
            MediaMetadataRetriever().also {
                it.setDataSource(context, videoUri.toUri())
                cachedUri = videoUri
                cachedRetriever = it
            }
        } catch (_: Exception) {
            releaseRetriever()
            null
        }
    }

    private fun releaseRetriever() {
        runCatching { cachedRetriever?.release() }
        cachedRetriever = null
        cachedUri = null
    }
}
