package com.vidlingo.feature.vocabulary

import com.vidlingo.core.database.AnalysisDao
import com.vidlingo.core.database.CardType
import com.vidlingo.core.database.CueDao
import com.vidlingo.core.database.ListeningBlindSpotDao
import com.vidlingo.core.database.MediaDao
import com.vidlingo.core.database.ReviewCardDao
import com.vidlingo.core.database.WordEntryDao
import com.vidlingo.core.dispatchers.DispatcherProvider
import com.vidlingo.core.mastery.ClipBoundary
import com.vidlingo.core.text.EnglishTokenizer
import com.vidlingo.feature.analysis.AnalysisJson
import com.vidlingo.feature.srs.SrsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** 模块 10 聚合：生词列表/详情、释义、听力盲区；所有 DB 操作走 IO。 */
@Singleton
class VocabularyRepository @Inject constructor(
    private val wordEntryDao: WordEntryDao,
    private val cueDao: CueDao,
    private val reviewCardDao: ReviewCardDao,
    private val blindSpotDao: ListeningBlindSpotDao,
    private val mediaDao: MediaDao,
    private val analysisDao: AnalysisDao,
    private val srsRepository: SrsRepository,
    private val dispatchers: DispatcherProvider,
) {
    suspend fun wordItems(): List<VocabularyWordItem> = withContext(dispatchers.io) {
        val aggregates = wordEntryDao.aggregateAcrossMedia()
        val cards = reviewCardDao.allByType(CardType.WORD).groupBy { it.front.lowercase() }
        val mediaNames = mediaDao.observeAll().first().associate { it.id to it.displayName }
        val definitions = latestDefinitions()
        aggregates.map { aggregate ->
            val card = SrsSummary.pick(cards[aggregate.word.lowercase()].orEmpty())
            val definition = definitions[aggregate.word.lowercase()]
            VocabularyWordItem(
                word = aggregate.word,
                meaning = definition?.meaning.orEmpty(),
                ipa = definition?.ipa.orEmpty(),
                pos = definition?.pos.orEmpty(),
                mediaCount = aggregate.mediaCount,
                totalCount = aggregate.totalCount,
                touchedAt = aggregate.touchedAt,
                lastStartMs = aggregate.lastStartMs,
                lastMediaItemId = aggregate.lastMediaItemId,
                lastMediaName = mediaNames[aggregate.lastMediaItemId] ?: "未知视频",
                dueAt = card?.dueAt,
                stability = card?.stability ?: 0.0,
                reps = card?.reps ?: 0,
            )
        }
    }

    suspend fun coveredMediaCount(): Int = withContext(dispatchers.io) {
        wordEntryDao.coveredMediaCount()
    }

    suspend fun wordDetail(word: String): WordDetailUi = withContext(dispatchers.io) {
        val normalized = EnglishTokenizer.normalize(word)
        val entries = wordEntryDao.forWord(word)
        val merged = WordAggregator.merge(word, entries)
        val mediaNames = mediaDao.observeAll().first().associate { it.id to it.displayName }
        val definition = latestDefinitions()[normalized]

        // LIKE 只是快筛；按归一化后的完整 token 过滤，避免 "sing" 命中 "thinking"。
        val occurrences = cueDao.searchAllByEn(word).mapNotNull { cue ->
            val sentence = cue.en.ifBlank { cue.raw }
            val tokens = EnglishTokenizer.tokenize(sentence)
            val token = tokens.firstOrNull { EnglishTokenizer.normalize(it) == normalized } ?: return@mapNotNull null
            val index = Regex("\\b${Regex.escape(token)}\\b", RegexOption.IGNORE_CASE)
                .find(sentence)?.range?.first ?: return@mapNotNull null
            val range = ClipBoundary.forWord(
                cue.startMs, cue.endMs, sentence, index, index + token.length,
            )
            WordOccurrence(
                mediaItemId = cue.mediaItemId,
                mediaName = mediaNames[cue.mediaItemId] ?: "未知视频",
                en = sentence,
                zh = cue.zh,
                cueStartMs = cue.startMs,
                clipStartMs = range.startMs,
                clipEndMs = range.endMs,
            )
        }

        val card = SrsSummary.pick(reviewCardDao.findByFrontInsensitive(word))
        WordDetailUi(
            word = word,
            meaning = definition?.meaning.orEmpty(),
            ipa = definition?.ipa.orEmpty(),
            mediaCount = merged.mediaCount,
            totalCount = merged.totalCount,
            occurrences = occurrences,
            srs = SrsStateUi(
                dueAt = card?.dueAt,
                stability = card?.stability ?: 0.0,
                reps = card?.reps ?: 0,
                state = card?.state,
            ),
        )
    }

    /** 忘记这个词：保留卡片但回到 NEW，清空 FSRS/SM-2 记录。 */
    suspend fun forgetWord(word: String, nowMs: Long) {
        srsRepository.forgetWord(word, nowMs)
    }

    suspend fun blindSpotTypes(): List<BlindSpotTypeUi> = withContext(dispatchers.io) {
        BlindSpotAggregator.aggregate(blindSpotDao.observeAll().first()).map { aggregate ->
            BlindSpotTypeUi(
                type = aggregate.type,
                label = BlindSpotInsight.label(aggregate.type),
                totalCount = aggregate.count,
                percent = aggregate.percent,
                topExample = aggregate.topExample,
            )
        }
    }

    suspend fun blindSpotRecords(type: String): List<BlindSpotRecordUi> = withContext(dispatchers.io) {
        val mediaNames = mediaDao.observeAll().first().associate { it.id to it.displayName }
        blindSpotDao.forType(type).map { spot ->
            BlindSpotRecordUi(
                id = spot.id,
                confusionType = spot.confusionType,
                wrong = spot.wrong,
                correct = spot.correct,
                count = spot.count,
                context = spot.contextSentence,
                mediaItemId = spot.mediaItemId,
                clipStartMs = spot.clipStartMs,
                clipEndMs = spot.clipEndMs,
                mediaName = mediaNames[spot.mediaItemId] ?: "未知视频",
            )
        }
    }

    /** allSuccessful 已按 createdAt 倒序；同词只取第一条，即最近一次分析的释义/IPA。 */
    private suspend fun latestDefinitions(): Map<String, WordDefinition> = withContext(dispatchers.io) {
        val result = LinkedHashMap<String, WordDefinition>()
        analysisDao.allSuccessful().forEach { analysis ->
            val words = runCatching { AnalysisJson.parseAnalysis(analysis.json).words }
                .getOrDefault(emptyList())
            words.forEach { info ->
                val key = EnglishTokenizer.normalize(info.word)
                if (key.isNotBlank() && !result.containsKey(key)) {
                    result[key] = WordDefinition(
                        word = info.word,
                        meaning = info.meaning,
                        ipa = info.ipa,
                        pos = info.pos,
                        createdAt = analysis.createdAt,
                    )
                }
            }
        }
        result
    }
}
