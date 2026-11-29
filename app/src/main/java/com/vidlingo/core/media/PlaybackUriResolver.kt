package com.vidlingo.core.media

import com.vidlingo.core.database.MediaItem
import com.vidlingo.core.database.MediaSourceType

/** 播放 URI 分流：本地 SAF 的 content:// 必须原样交给 ContentDataSource，不能被当成 HTTP。 */
object PlaybackUriResolver {
    fun resolve(item: MediaItem): String = when (item.sourceType) {
        MediaSourceType.NETWORK -> item.videoUrl?.takeIf { it.startsWith("http") } ?: item.uri
        MediaSourceType.LOCAL -> item.uri
    }

    fun isHttp(uri: String): Boolean = uri.startsWith("http://") || uri.startsWith("https://")
    fun isContent(uri: String): Boolean = uri.startsWith("content://")
}
