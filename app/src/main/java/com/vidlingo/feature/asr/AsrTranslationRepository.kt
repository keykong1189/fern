package com.vidlingo.feature.asr

import com.vidlingo.core.network.ChatMessage
import com.vidlingo.core.network.LlmRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AsrTranslationRepository @Inject constructor(
    private val llmRepository: LlmRepository,
) {
    /**
     * 20 句一批翻译，失败批次返回空串，保证英文 Cue 仍可保留。
     * v3.5.7-hotfix 3（提速）：批次由串行改为 3 路并发——
     * 100 句 = 5 批，串行要 5 次完整 LLM 往返，并发后墙钟时间约降为 1/3。
     */
    suspend fun translate(
        english: List<String>,
        onProgress: suspend (done: Int, total: Int) -> Unit,
    ): List<String> = translateBatches(
        english = english,
        parallelism = PARALLELISM,
        onProgress = onProgress,
        translateBatch = ::translateBatch,
    )

    private suspend fun translateBatch(batch: List<String>): List<String> = runCatching {
        val response = llmRepository.chat(
            messages = listOf(
                ChatMessage("system", AsrTranslationJson.systemPrompt()),
                ChatMessage("user", batch.joinToString("\n")),
            ),
            maxTokens = 512,
            jsonMode = true,
        )
        val raw = response.choices.firstOrNull()?.message?.content.orEmpty()
        AsrTranslationJson.parse(raw, batch.size)
    }.getOrDefault(List(batch.size) { "" })

    private companion object {
        const val BATCH_SIZE = ASR_TRANSLATION_BATCH_SIZE

        /** 3 路并发：再高会被多数 API 的限流/队列抵消，收益递减。 */
        const val PARALLELISM = ASR_TRANSLATION_PARALLELISM
    }
}

internal const val ASR_TRANSLATION_BATCH_SIZE = 20

/** 3 路并发：再高会被多数 API 的限流/队列抵消，收益递减。 */
internal const val ASR_TRANSLATION_PARALLELISM = 3

/**
 * 批次编排：与网络层解耦的纯逻辑，单测直接注入 translateBatch。
 * 乱序完成的批次仍按原句序落位；进度按已完成句数累计上报。
 */
internal suspend fun translateBatches(
    english: List<String>,
    parallelism: Int,
    onProgress: suspend (done: Int, total: Int) -> Unit,
    translateBatch: suspend (List<String>) -> List<String>,
): List<String> = withContext(Dispatchers.IO) {
    if (english.isEmpty()) return@withContext emptyList()
    val result = MutableList(english.size) { "" }
    val batches = english.chunked(ASR_TRANSLATION_BATCH_SIZE)
    val batchStarts = IntArray(batches.size)
    var offset = 0
    batches.forEachIndexed { index, batch ->
        batchStarts[index] = offset
        offset += batch.size
    }
    val doneSentences = AtomicInteger(0)
    // parallelism 之前只是注释，所有批次会一次性打满网络。用 Semaphore 真正限流，
    // 避免 10+ 批时触发限流/排队反而更慢，也保证进度回调不会被并发风暴淹没。
    val permits = Semaphore(parallelism.coerceAtLeast(1))
    coroutineScope {
        batches.mapIndexed { index, batch ->
            async {
                permits.withPermit {
                    // 失败批次返回空串：英文 Cue 仍保留，其他批次不受牵连。
                    val translated = runCatching { translateBatch(batch) }
                        .getOrDefault(List(batch.size) { "" })
                    batch.indices.forEach { i ->
                        val target = batchStarts[index] + i
                        if (target < result.size) result[target] = translated.getOrElse(i) { "" }
                    }
                    onProgress(doneSentences.addAndGet(batch.size), english.size)
                }
            }
        }.awaitAll()
    }
    result
}
