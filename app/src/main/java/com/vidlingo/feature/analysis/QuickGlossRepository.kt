package com.vidlingo.feature.analysis

import com.vidlingo.core.database.AnalysisDao
import com.vidlingo.core.database.AnalysisStatus
import com.vidlingo.core.dispatchers.DispatcherProvider
import com.vidlingo.core.mastery.CefrLexicon
import com.vidlingo.core.mastery.QuickGloss
import com.vidlingo.core.mastery.QuickGlossPolicy
import com.vidlingo.core.text.EnglishTokenizer
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * v3.4.1：字幕点词即时释义。只读本地数据——当前句的句级分析缓存 → 最近成功分析 →
 * 内置基础词典 → CEFR 等级，全程不联网，DB 操作在 IO 线程。
 */
@Singleton
class QuickGlossRepository @Inject constructor(
    private val analysisDao: AnalysisDao,
    private val cefrLexicon: CefrLexicon,
    private val dispatchers: DispatcherProvider,
) {
    suspend fun resolve(word: String, sentence: String = "", contextZh: String = ""): QuickGloss =
        withContext(dispatchers.io) {
            val normalized = EnglishTokenizer.normalize(word)
            val cached = findCached(word, normalized, sentence)
            QuickGlossPolicy.resolve(
                word = word,
                cached = cached,
                levelOf = { cefrLexicon.levelOf(it) },
                contextZh = contextZh,
            )
        }

    private suspend fun findCached(
        word: String,
        normalized: String,
        sentence: String,
    ): QuickGlossPolicy.CachedDefinition? {
        // 当前句的缓存最贴近语境，优先命中。
        if (sentence.isNotBlank()) {
            analysisDao.get(AnalysisJson.hash(sentence))
                ?.takeIf { it.status == AnalysisStatus.SUCCESS }
                ?.let { definitionIn(it.json, word, normalized) }
                ?.let { return it }
        }
        // allSuccessful 已按 createdAt 倒序。
        analysisDao.allSuccessful().forEach { analysis ->
            definitionIn(analysis.json, word, normalized)?.let { return it }
        }
        return null
    }

    private fun definitionIn(
        json: String,
        word: String,
        normalized: String,
    ): QuickGlossPolicy.CachedDefinition? {
        val words = runCatching { AnalysisJson.parseAnalysis(json).words }.getOrDefault(emptyList())
        val hit = words.firstOrNull {
            val key = EnglishTokenizer.normalize(it.word)
            key.equals(normalized, ignoreCase = true) || it.word.equals(word, ignoreCase = true)
        } ?: return null
        return QuickGlossPolicy.CachedDefinition(
            word = hit.word,
            meaning = hit.meaning,
            ipa = hit.ipa,
            pos = hit.pos,
        )
    }
}
