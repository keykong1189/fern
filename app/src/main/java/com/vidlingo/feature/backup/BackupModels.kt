package com.vidlingo.feature.backup

import com.vidlingo.core.database.ListeningBlindSpot
import com.vidlingo.core.database.ReviewCard
import com.vidlingo.core.database.SentenceAnalysis
import com.vidlingo.core.database.WordEntry

/** 只备份 URI，不备份视频文件；SQLite 表结构变化不影响该 JSON 版本号。 */
data class MediaBackup(
    val id: String,
    val uri: String,
    val displayName: String,
    val durationMs: Long = 0L,
    val lastPositionMs: Long = 0L,
    val importedAt: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val subtitleTrackId: String? = null,
)

/** 明确不含 API Key / Base URL / Model；Key 只在设备本地 EncryptedSharedPreferences。 */
data class SettingsBackup(
    val cefrLevel: String = "B1",
    val desiredRetention: Float = 0.9f,
    val themeMode: String = "SYSTEM",
)

/** 字幕 cue 备份：仅用于诊断导出（文本/时间轴对齐），导入时不写回，避免污染线上数据。 */
data class CueBackup(
    val mediaItemId: String,
    val startMs: Long,
    val endMs: Long,
    val en: String,
    val source: String,
)

data class BackupPayload(
    val schemaVersion: Int = SCHEMA_VERSION,
    val exportedAt: Long = 0L,
    val media: List<MediaBackup> = emptyList(),
    val words: List<WordEntry> = emptyList(),
    val cards: List<ReviewCard> = emptyList(),
    val blindSpots: List<ListeningBlindSpot> = emptyList(),
    val analysis: List<SentenceAnalysis> = emptyList(),
    val settings: SettingsBackup = SettingsBackup(),
    val notes: List<String> = emptyList(),
    val cues: List<CueBackup> = emptyList(),
) {
    companion object {
        const val SCHEMA_VERSION = 1
    }
}
