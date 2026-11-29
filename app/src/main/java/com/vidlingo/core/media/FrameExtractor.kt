package com.vidlingo.core.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import androidx.core.net.toUri
import com.vidlingo.core.dispatchers.DispatcherProvider
import dagger.hilt.android.qualifiers.ApplicationContext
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

/** MediaMetadataRetriever 实现，全部在 IO 线程执行。 */
class MediaMetadataFrameExtractor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: DispatcherProvider,
) : FrameExtractor {
    override suspend fun extractFrame(videoUri: String, timeMs: Long): Bitmap? = withContext(dispatchers.io) {
        if (!FramePolicy.uriLooksUsable(videoUri)) return@withContext null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, videoUri.toUri())
            retriever.getFrameAtTime(
                FramePolicy.sanitizeTimeMs(timeMs) * 1_000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}
