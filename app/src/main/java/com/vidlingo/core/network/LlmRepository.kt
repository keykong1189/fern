package com.vidlingo.core.network

import android.os.SystemClock
import com.vidlingo.core.storage.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton

/** 单一职责：只负责发请求 + 错误映射；不做任何缓存，缓存由模块 5 的 SentenceAnalysisDao 负责。 */
@Singleton
class LlmRepository @Inject constructor(
    private val settings: SettingsRepository,
    private val okHttpClient: OkHttpClient,
) {
    @Volatile
    private var cachedBaseUrl = ""

    @Volatile
    private var cachedService: LlmService? = null

    /** Base URL 运行时可变：变化时重建 Retrofit，其余情况复用单例。 */
    private fun service(baseUrl: String): LlmService {
        val normalized = normalizeBaseUrl(baseUrl)
        cachedService?.let { if (cachedBaseUrl == normalized) return it }
        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(okHttpClient)
            .addConverterFactory(JsonConverterFactory())
            .build()
            .create(LlmService::class.java)
            .also {
                cachedService = it
                cachedBaseUrl = normalized
            }
    }

    /** 1 token ping；返回耗时毫秒，供设置页展示。 */
    suspend fun ping(): Long = withContext(Dispatchers.IO) {
        val config = settings.llmConfig()
        if (config.apiKey.isBlank()) throw LlmError.AuthError("请先填写 API Key")
        val start = SystemClock.elapsedRealtime()
        val response = service(config.baseUrl).chat(
            ChatRequest(
                model = config.model,
                messages = listOf(ChatMessage("user", "ping")),
                max_tokens = 1,
                temperature = 0f,
            ),
        )
        if (response.choices.isEmpty()) throw LlmError.ParseError("ping 返回空 choices")
        SystemClock.elapsedRealtime() - start
    }

    /** 供模块 5 复用：带 JSON 输出的句子分析调用。 */
    suspend fun chat(
        messages: List<ChatMessage>,
        maxTokens: Int = 512,
        jsonMode: Boolean = false,
    ): ChatResponse = withContext(Dispatchers.IO) {
        val config = settings.llmConfig()
        if (config.apiKey.isBlank()) throw LlmError.AuthError("请先填写 API Key")
        service(config.baseUrl).chat(
            ChatRequest(
                model = config.model,
                messages = messages,
                max_tokens = maxTokens,
                temperature = 0f,
                response_format = if (jsonMode) mapOf("type" to "json_object") else null,
            ),
        )
    }

    companion object {
        fun normalizeBaseUrl(url: String): String {
            val trimmed = url.trim()
            return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
        }
    }
}
