package com.vidlingo.feature.analysis

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.vidlingo.core.database.AnalysisDao
import com.vidlingo.core.database.AnalysisStatus
import com.vidlingo.core.database.CueDao
import com.vidlingo.core.database.CueEntity
import com.vidlingo.core.database.SentenceAnalysis
import com.vidlingo.core.dispatchers.DispatcherProvider
import com.vidlingo.core.network.ChatMessage
import com.vidlingo.core.network.LlmError
import com.vidlingo.core.network.LlmRepository
import com.vidlingo.core.network.isRetryable
import com.vidlingo.core.subtitle.Cue
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AnalysisRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val analysisDao: AnalysisDao,
    private val cueDao: CueDao,
    private val llmRepository: LlmRepository,
    private val dispatchers: DispatcherProvider,
    private val cefrLexicon: com.vidlingo.core.mastery.CefrLexicon,
) {
    suspend fun analyze(sentence: String): AnalysisOutcome = withContext(dispatchers.io) {
        val hash = AnalysisJson.hash(sentence)
        val cached = analysisDao.get(hash)
        if (cached?.status == AnalysisStatus.SUCCESS) {
            Log.d(TAG, "cache hit $hash")
            return@withContext runCatching { AnalysisOutcome.CacheHit(AnalysisJson.parseAnalysis(cached.json)) }
                .getOrElse { AnalysisOutcome.Failed("缓存解析失败", false, cached.json) }
        }

        if (!isOnline()) {
            Log.d(TAG, "offline $hash → local CEFR fallback")
            return@withContext AnalysisOutcome.LocalFallback(LocalAnalysisFallback.analyze(sentence, cefrLexicon))
        }

        analysisDao.upsert(
            SentenceAnalysis(hash, sentence, "", System.currentTimeMillis(), AnalysisStatus.PENDING)
        )
        Log.d(TAG, "network call $hash")
        var raw = ""
        try {
            val response = llmRepository.chat(
                messages = listOf(
                    ChatMessage("system", AnalysisJson.systemPrompt()),
                    ChatMessage("user", sentence),
                ),
                jsonMode = true,
            )
            raw = response.choices.firstOrNull()?.message?.content.orEmpty()
            val result = AnalysisJson.parseAnalysis(raw)
            analysisDao.upsert(
                SentenceAnalysis(hash, sentence, result.toJson(), System.currentTimeMillis(), AnalysisStatus.SUCCESS)
            )
            AnalysisOutcome.NetworkHit(result)
        } catch (error: LlmError) {
            Log.d(TAG, "failed $hash ${error::class.java.simpleName}")
            // v2.5：未配置 Key 与离线同策略——降级到本地 CEFR 基础模式，不消耗网络。
            if (error is LlmError.AuthError && error.message?.contains("API Key") == true) {
                return@withContext AnalysisOutcome.LocalFallback(
                    LocalAnalysisFallback.analyze(sentence, cefrLexicon)
                )
            }
            analysisDao.upsert(
                SentenceAnalysis(hash, sentence, raw, System.currentTimeMillis(), AnalysisStatus.FAILED)
            )
            AnalysisOutcome.Failed(error.message ?: "分析失败", error.isRetryable(), raw)
        } catch (error: Exception) {
            Log.d(TAG, "parse failed $hash")
            analysisDao.upsert(
                SentenceAnalysis(hash, sentence, raw, System.currentTimeMillis(), AnalysisStatus.FAILED)
            )
            AnalysisOutcome.Failed("LLM 返回内容无法解析", false, raw)
        }
    }

    /** 仅调试/验收使用：清除单句缓存，便于验证离线与重试路径。 */
    suspend fun clearCache(sentence: String) = withContext(dispatchers.io) {
        analysisDao.delete(AnalysisJson.hash(sentence))
    }

    suspend fun retry(sentence: String): AnalysisOutcome {
        val hash = AnalysisJson.hash(sentence)
        analysisDao.markPending(hash)
        return analyze(sentence)
    }

    suspend fun lookupWord(word: String, mediaItemId: String): WordLookup = withContext(dispatchers.io) {
        val local = cueDao.searchByEn(word).map {
            Occurrence(it.mediaItemId, it.startMs, it.endMs, it.en, it.zh)
        }
        if (!isOnline()) {
            return@withContext WordLookup(word, "离线，联网后重试", "", "", local)
        }
        runCatching {
            val response = llmRepository.chat(
                messages = listOf(
                    ChatMessage(
                        "system",
                        "你是英语老师。查词：只输出 JSON {\"word\":\"\",\"meaning\":\"\",\"pos\":\"\",\"example\":\"\"}，不要多余文字。",
                    ),
                    ChatMessage("user", word),
                ),
                maxTokens = 256,
            )
            val raw = response.choices.firstOrNull()?.message?.content.orEmpty()
            AnalysisJson.parseWordLookup(raw, word).copy(otherOccurrences = local)
        }.getOrElse { WordLookup(word, "查词失败", "", "", local) }
    }

    suspend fun saveCues(mediaItemId: String, cues: List<Cue>) = withContext(dispatchers.io) {
        cueDao.deleteForMedia(mediaItemId)
        cueDao.insertAll(cues.mapIndexed { index, cue ->
            CueEntity(
                id = "$mediaItemId:${cue.startMs}:$index",
                mediaItemId = mediaItemId,
                startMs = cue.startMs,
                endMs = cue.endMs,
                zh = cue.zh,
                en = cue.en,
                raw = cue.raw,
            )
        })
    }

    suspend fun cuesForMedia(mediaItemId: String): List<CueEntity> = withContext(dispatchers.io) {
        cueDao.getForMedia(mediaItemId)
    }

    /** 只删本机语音识别（source=ASR）生成的字幕；外挂字幕与硬字幕 OCR 不受影响。 */
    suspend fun deleteAsrCues(mediaItemId: String) = withContext(dispatchers.io) {
        cueDao.deleteForMediaAndSource(mediaItemId, "ASR")
    }

    /**
     * 用户人工纠错：仅更新文本与说话人标签，不碰时间轴。
     * raw 同步为新英文 + 原中文，保证点词查词与气泡显示同源。
     */
    suspend fun updateCue(
        mediaItemId: String,
        cue: Cue,
        newText: String,
        speakerId: Int?,
        newStartMs: Long = cue.startMs,
        newEndMs: Long = cue.endMs,
    ): Boolean = withContext(dispatchers.io) {
        val en = newText.trim()
        if (en.isEmpty() || newEndMs <= newStartMs) return@withContext false
        val entity = findCueEntity(mediaItemId, cue.startMs, cue.endMs) ?: return@withContext false
        cueDao.updateEdited(
            mediaItemId = mediaItemId,
            startMs = cue.startMs,
            endMs = cue.endMs,
            en = en,
            raw = composeEditedRaw(en, entity.zh),
            speakerId = speakerId,
            newStartMs = newStartMs,
            newEndMs = newEndMs,
        ) > 0
    }

    /** 合并相邻 cue：文本空格拼接，首句 start / 末句 end，说话人取首句。 */
    suspend fun mergeCues(mediaItemId: String, cues: List<Cue>): Boolean = withContext(dispatchers.io) {
        if (cues.size < 2) return@withContext false
        val sorted = cues.sortedBy { it.startMs }
        val entities = sorted.map { findCueEntity(mediaItemId, it.startMs, it.endMs) ?: return@withContext false }
        val text = sorted.joinToString(" ") { it.en.trim() }.trim()
        val zh = entities.joinToString(" ") { it.zh.trim() }.trim()
        val first = entities.first()
        cueDao.updateEdited(
            mediaItemId = mediaItemId,
            startMs = first.startMs,
            endMs = first.endMs,
            en = text,
            raw = composeEditedRaw(text, zh),
            speakerId = first.speakerId,
            newStartMs = sorted.first().startMs,
            newEndMs = sorted.last().endMs,
        )
        sorted.drop(1).forEach { cueDao.deleteAt(mediaItemId, it.startMs, it.endMs) }
        true
    }

    /** 在指定时刻把一句拆成两句：左半句留在原行，右半句新建一行，时间按调用方估算值写入。 */
    suspend fun splitCue(
        mediaItemId: String,
        cue: Cue,
        leftText: String,
        rightText: String,
        splitMs: Long,
    ): Boolean = withContext(dispatchers.io) {
        val left = leftText.trim()
        val right = rightText.trim()
        val entity = findCueEntity(mediaItemId, cue.startMs, cue.endMs) ?: return@withContext false
        if (left.isEmpty() || right.isEmpty() || splitMs <= cue.startMs || splitMs >= cue.endMs) {
            return@withContext false
        }
        cueDao.updateEdited(
            mediaItemId = mediaItemId,
            startMs = cue.startMs,
            endMs = cue.endMs,
            en = left,
            raw = composeEditedRaw(left, entity.zh),
            speakerId = cue.speakerId,
            newStartMs = cue.startMs,
            newEndMs = splitMs,
        )
        cueDao.insert(
            entity.copy(
                id = "$mediaItemId:$splitMs:${System.currentTimeMillis()}",
                startMs = splitMs,
                en = right,
                raw = composeEditedRaw(right, entity.zh),
            )
        )
        true
    }

    private suspend fun findCueEntity(mediaItemId: String, startMs: Long, endMs: Long) =
        cueDao.getForMedia(mediaItemId).firstOrNull { it.startMs == startMs && it.endMs == endMs }

    /** 批量分析：最多 3 并发；已 SUCCESS 的由 analyze() 缓存命中自动跳过。 */
    suspend fun analyzeBatch(
        sentences: List<String>,
        onProgress: (done: Int, total: Int) -> Unit,
    ): Unit = withContext(dispatchers.io) {
        val semaphore = Semaphore(3)
        val mutex = Mutex()
        var done = 0
        coroutineScope {
            sentences.map { sentence ->
                async(Dispatchers.IO) {
                    semaphore.acquire()
                    try {
                        analyze(sentence)
                        mutex.withLock {
                            done++
                            onProgress(done, sentences.size)
                        }
                    } finally {
                        semaphore.release()
                    }
                }
            }.forEach { it.await() }
        }
    }

    private fun isOnline(): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = manager.activeNetwork ?: return false
        return manager.getNetworkCapabilities(network)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }

    companion object {
        const val TAG = "VidLingoAnalysis"

        /** 编辑英文后重建 raw：与 ASR 写入口径一致（英文 + 中文，各自非空）。 */
        fun composeEditedRaw(en: String, zh: String): String =
            listOf(en.trim(), zh.trim()).filter { it.isNotBlank() }.joinToString("\n")
    }
}

private fun AnalysisResult.toJson(): String = org.json.JSONObject().apply {
    put("translation", translation)
    put("level", level)
    put("words", org.json.JSONArray().apply {
        words.forEach { word ->
            put(org.json.JSONObject().apply {
                put("word", word.word)
                put("pos", word.pos)
                put("meaning", word.meaning)
                put("example", word.example)
            })
        }
    })
    put("phrases", org.json.JSONArray().apply {
        phrases.forEach { phrase ->
            put(org.json.JSONObject().apply {
                put("phrase", phrase.phrase)
                put("meaning", phrase.meaning)
                put("note", phrase.note)
            })
        }
    })
    put("grammar", org.json.JSONArray().apply {
        grammar.forEach { item ->
            put(org.json.JSONObject().apply {
                put("point", item.point)
                put("explain", item.explain)
            })
        }
    })
    put("pron", org.json.JSONObject().apply {
        put("liaison", pron.liaison)
        put("stress", pron.stress)
    })
    put("note", note)
}.toString()
