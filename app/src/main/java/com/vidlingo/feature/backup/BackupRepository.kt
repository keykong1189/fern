package com.vidlingo.feature.backup

import android.content.Context
import android.net.Uri
import com.vidlingo.core.database.AnalysisDao
import com.vidlingo.core.database.CueDao
import com.vidlingo.core.database.ListeningBlindSpotDao
import com.vidlingo.core.database.MediaDao
import com.vidlingo.core.database.MediaItem
import com.vidlingo.core.database.ReviewCardDao
import com.vidlingo.core.database.WordEntryDao
import com.vidlingo.core.dispatchers.DispatcherProvider
import com.vidlingo.core.mastery.CefrLevel
import com.vidlingo.core.storage.SafUtils
import com.vidlingo.core.storage.SettingsRepository
import com.vidlingo.core.storage.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class BackupResult(
    val fileName: String,
    val mediaCount: Int,
    val wordCount: Int,
    val cardCount: Int,
    val blindSpotCount: Int,
    val analysisCount: Int = 0,
)

/** 模块 13：JSON 备份只写 SAF 文件；API Key 从 EncryptedSharedPreferences 之外完全不读取。 */
@Singleton
class BackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaDao: MediaDao,
    private val wordEntryDao: WordEntryDao,
    private val reviewCardDao: ReviewCardDao,
    private val blindSpotDao: ListeningBlindSpotDao,
    private val analysisDao: AnalysisDao,
    private val cueDao: CueDao,
    private val settings: SettingsRepository,
    private val dispatchers: DispatcherProvider,
) {
    suspend fun exportToTree(
        treeUri: Uri,
        includeAnalysis: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ): BackupResult = withContext(dispatchers.io) {
        val media = mediaDao.all().map { it.toBackup() }
        val words = wordEntryDao.all()
        val cards = reviewCardDao.all()
        val spots = blindSpotDao.all()
        val analysis = if (includeAnalysis) analysisDao.all() else emptyList()
        // 字幕 cue 只进诊断导出，不参与导入写回（见 importFromUri 未处理 cues）。
        val cues = cueDao.all().map { CueBackup(it.mediaItemId, it.startMs, it.endMs, it.en, it.source) }
        val payload = BackupPayload(
            exportedAt = nowMs,
            cues = cues,
            media = media,
            words = words,
            cards = cards,
            blindSpots = spots,
            analysis = analysis,
            settings = SettingsBackup(
                cefrLevel = settings.userCefrLevel.first().name,
                desiredRetention = settings.desiredRetention.first(),
                themeMode = settings.themeMode.first().name,
            ),
            notes = emptyList(),
        )
        val fileName = "vidlingo_backup_%s.json".format(
            SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date(nowMs)),
        )
        SafUtils.writeTextToTree(context, treeUri, fileName, BackupJsonCodec.encode(payload))
        BackupResult(fileName, media.size, words.size, cards.size, spots.size, analysis.size)
    }

    suspend fun importFromUri(uri: Uri): BackupResult = withContext(dispatchers.io) {
        val payload = BackupJsonCodec.decode(SafUtils.readText(context, uri))
        val media = BackupConflictResolver.mergeMedia(mediaDao.all(), payload.media)
        val words = BackupConflictResolver.mergeWords(wordEntryDao.all(), payload.words)
        val cards = BackupConflictResolver.mergeCards(reviewCardDao.all(), payload.cards)
        val spots = BackupConflictResolver.mergeBlindSpots(blindSpotDao.all(), payload.blindSpots)
        val analysis = BackupConflictResolver.mergeAnalysis(analysisDao.all(), payload.analysis)

        if (media.isNotEmpty()) mediaDao.upsertAll(media.map { it.toMediaItem() })
        if (words.isNotEmpty()) wordEntryDao.insertAll(words)
        if (cards.isNotEmpty()) reviewCardDao.upsertAll(cards)
        if (spots.isNotEmpty()) blindSpotDao.upsertAll(spots)
        if (analysis.isNotEmpty()) analysisDao.upsertAll(analysis)

        settings.setUserCefrLevel(
            runCatching { CefrLevel.valueOf(payload.settings.cefrLevel) }.getOrDefault(CefrLevel.B1),
        )
        settings.setDesiredRetention(payload.settings.desiredRetention.coerceIn(0.8f, 0.95f))
        settings.setThemeMode(
            runCatching { ThemeMode.valueOf(payload.settings.themeMode) }.getOrDefault(ThemeMode.SYSTEM),
        )

        BackupResult(
            fileName = uri.lastPathSegment.orEmpty(),
            mediaCount = media.size,
            wordCount = words.size,
            cardCount = cards.size,
            blindSpotCount = spots.size,
            analysisCount = analysis.size,
        )
    }
}

private fun MediaItem.toBackup(): MediaBackup = MediaBackup(
    id = id,
    uri = uri,
    displayName = displayName,
    durationMs = durationMs,
    lastPositionMs = lastPositionMs,
    importedAt = importedAt,
    width = width,
    height = height,
    subtitleTrackId = subtitleTrackId,
)

private fun MediaBackup.toMediaItem(): MediaItem = MediaItem(
    id = id,
    uri = uri,
    displayName = displayName,
    durationMs = durationMs,
    width = width,
    height = height,
    importedAt = importedAt,
    lastPositionMs = lastPositionMs,
    subtitleTrackId = subtitleTrackId,
)
