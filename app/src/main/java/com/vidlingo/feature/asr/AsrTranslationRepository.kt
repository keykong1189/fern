package com.vidlingo.feature.asr

import com.vidlingo.core.network.ChatMessage
import com.vidlingo.core.network.LlmRepository
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers

@Singleton
class AsrTranslationRepository @Inject constructor(
    private val llmRepository: LlmRepository,
) {
    /** 20 句一批翻译；失败批次返回空串，保证英文 Cue 仍可保留。 */
    suspend fun translate(
        english: List<String>,
        onProgress: suspend (done: Int, total: Int) -> Unit,
    ): List<String> = withContext(Dispatchers.IO) {
        val result = MutableList(english.size) { "" }
        val batches = english.chunked(BATCH_SIZE)
        var done = 0
        batches.forEach { batch ->
            val translated = runCatching {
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
            batch.indices.forEach { index -> result[done + index] = translated[index] }
            done += batch.size
            onProgress(done, english.size)
        }
        result
    }

    private companion object {
        const val BATCH_SIZE = 20
    }
}
