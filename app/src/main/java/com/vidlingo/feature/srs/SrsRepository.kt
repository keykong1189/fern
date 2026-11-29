package com.vidlingo.feature.srs

import com.vidlingo.core.database.CardType
import com.vidlingo.core.database.Rating
import com.vidlingo.core.database.ReviewCard
import com.vidlingo.core.database.ReviewCardDao
import com.vidlingo.core.dispatchers.DispatcherProvider
import com.vidlingo.core.mastery.ClipBoundary
import com.vidlingo.core.srs.Fsrs
import com.vidlingo.core.storage.SettingsRepository
import com.vidlingo.core.subtitle.Cue
import com.vidlingo.feature.analysis.WordInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SrsRepository @Inject constructor(
    private val dao: ReviewCardDao,
    private val dispatchers: DispatcherProvider,
    private val settings: SettingsRepository,
    private val fsrs: Fsrs,
) {
    suspend fun cardsForMedia(mediaItemId: String): List<ReviewCard> =
        withContext(dispatchers.io) { dao.forMedia(mediaItemId) }

    suspend fun userCefrLevel(): com.vidlingo.core.mastery.CefrLevel =
        settings.userCefrLevel.first()

    fun dueCards(nowMs: Long): Flow<List<ReviewCard>> = dao.observeDue(nowMs)

    fun dueCount(nowMs: Long): Flow<Int> = dao.observeDueCount(nowMs)

    suspend fun addWordCard(
        word: WordInfo,
        mediaItemId: String,
        cue: Cue,
        nowMs: Long,
        source: String = "analysis",
    ): String = withContext(dispatchers.io) {
            val startIndex = cue.en.indexOf(word.word, ignoreCase = true)
                .takeIf { it >= 0 } ?: 0
            val clip = ClipBoundary.forWord(
                cue.startMs, cue.endMs, cue.en,
                startIndex, (startIndex + word.word.length).coerceAtMost(cue.en.length),
            )
            val card = ReviewCard(
                id = "word:$mediaItemId:${word.word.lowercase()}",
                type = CardType.WORD,
                front = word.word,
                back = listOf(word.meaning, word.example).filter { it.isNotBlank() }.joinToString(" · "),
                mediaItemId = mediaItemId,
                clipStartMs = clip.startMs,
                clipEndMs = clip.endMs,
                contextSentence = cue.en,
                dueAt = nowMs,
                source = source,
            )
            dao.insert(card)
            card.id
        }

    suspend fun addSentenceCard(
        translation: String,
        mediaItemId: String,
        cue: Cue,
        nowMs: Long,
        source: String = "analysis",
    ): String = withContext(dispatchers.io) {
            val card = ReviewCard(
                id = "sentence:$mediaItemId:${cue.startMs}",
                type = CardType.SENTENCE,
                front = translation.ifBlank { cue.zh },
                back = cue.en,
                mediaItemId = mediaItemId,
                clipStartMs = cue.startMs,
                clipEndMs = cue.endMs,
                contextSentence = cue.en,
                dueAt = nowMs,
                source = source,
            )
            dao.insert(card)
            card.id
        }

    /** 用 FSRS-4.5 调度；目标保留率从设置读取，改动后下次评分即生效。 */
    suspend fun grade(cardId: String, rating: Rating, nowMs: Long) = withContext(dispatchers.io) {
        val card = dao.getById(cardId) ?: return@withContext
        val retention = settings.desiredRetention.first()
        dao.update(fsrs.schedule(card, rating, nowMs, retention))
    }

    /** 从词频清单加入 SRS：按词在 cue 中的位置估算片段边界。 */
    suspend fun addWordByName(
        word: String,
        mediaItemId: String,
        cues: List<com.vidlingo.core.subtitle.Cue>,
        nowMs: Long,
    ) = withContext(dispatchers.io) {
        val cue = cues.firstOrNull { it.en.contains(word, ignoreCase = true) } ?: return@withContext
        addWordCard(WordInfo(word, "", "", ""), mediaItemId, cue, nowMs, source = "vocabulary")
    }

    /** 模块 10「忘记这个词」：同名卡（可能跨集）全部回到 NEW，清空复习记录。 */
    suspend fun forgetWord(word: String, nowMs: Long) = withContext(dispatchers.io) {
        dao.findByFrontInsensitive(word).forEach { dao.resetCard(it.id, nowMs) }
    }

    /** 挖空提示点击后记一次失败：已有卡则 lapses+1，无卡则建一张即时到期卡。 */
    suspend fun recordClozeFailure(word: String, mediaItemId: String, cue: Cue, nowMs: Long) =
        withContext(dispatchers.io) {
            val id = "word:$mediaItemId:${word.lowercase()}"
            val existing = dao.getById(id)
            if (existing != null) {
                dao.update(
                    existing.copy(
                        lapses = existing.lapses + 1,
                        dueAt = nowMs,
                        state = com.vidlingo.core.database.CardState.LEARNING,
                    )
                )
            } else {
                addWordCard(WordInfo(word, "", "", ""), mediaItemId, cue, nowMs)
            }
        }
}
