package com.vidlingo.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

/** v1.6 媒体来源：本地 SAF 文件 / 公开 HTTP(S) 直链。 */
enum class MediaSourceType { LOCAL, NETWORK }

/** v2.0 播放页形态：长视频用布局 A，竖屏短剧用布局 B。 */
enum class ContentKind {
    LONG_FORM,
    SHORT_DRAMA;

    companion object {
        /** 元数据可用时按宽高判定；宽高未知一律按长视频处理。 */
        fun fromDimensions(width: Int, height: Int): ContentKind =
            if (width > 0 && height > 0 && width < height) SHORT_DRAMA else LONG_FORM
    }
}

@Entity(tableName = "media_items")
data class MediaItem(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val displayName: String,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val importedAt: Long = System.currentTimeMillis(),
    val lastPositionMs: Long = 0L,
    /** chosen subtitle content:// URI; 与字幕轨道选择的持久标识共用该字段 */
    val subtitleTrackId: String? = null,
    /** v1.5 分类 ID；null = 未分类（迁移后旧视频都落在此类）。 */
    val folderId: String? = null,
    /** v1.5 最近一次播放时间，供「继续学习」主卡排序；旧数据为 null。 */
    val lastPlayedAt: Long? = null,
    /** v1.6 来源；旧数据迁移后全部为 LOCAL。 */
    val sourceType: MediaSourceType = MediaSourceType.LOCAL,
    /** v1.6 网络直链；本地视频为 null。 */
    val videoUrl: String? = null,
    /** v2.0 播放页形态；旧数据迁移后为 LONG_FORM，竖屏旧库回填 SHORT_DRAMA。 */
    val contentKind: ContentKind = ContentKind.LONG_FORM,
)
