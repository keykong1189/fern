package com.vidlingo.core.network

import com.vidlingo.core.di.NetworkModule
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONException
import retrofit2.HttpException
import retrofit2.Response
import java.net.SocketTimeoutException

class NetworkLayerTest {
    @Test
    fun `okhttp timeouts are 10s 60s 30s`() {
        val client = NetworkModule.buildOkHttpClient({ "" }, enableLogging = false)
        assertEquals(10_000, client.connectTimeoutMillis)
        assertEquals(60_000, client.readTimeoutMillis)
        assertEquals(30_000, client.writeTimeoutMillis)
        assertEquals(2, client.interceptors.size) // Auth + Retry（logger 仅 debug 追加）
    }

    @Test
    fun `retry uses 1s 2s 4s backoff and skips 4xx`() {
        assertEquals(1_000L, RetryInterceptor.backoffMs(0))
        assertEquals(2_000L, RetryInterceptor.backoffMs(1))
        assertEquals(4_000L, RetryInterceptor.backoffMs(2))
        assertTrue(RetryInterceptor.isRetryableStatus(500))
        assertTrue(RetryInterceptor.isRetryableStatus(503))
        assertFalse(RetryInterceptor.isRetryableStatus(401))
        assertFalse(RetryInterceptor.isRetryableStatus(429))
    }

    @Test
    fun `api key is masked to first 4 and last 4`() {
        assertEquals("未设置", com.vidlingo.core.storage.LlmConfig.maskApiKey(""))
        assertEquals("sk12***cdef", com.vidlingo.core.storage.LlmConfig.maskApiKey("sk1234567890cdef"))
        assertEquals("****", com.vidlingo.core.storage.LlmConfig.maskApiKey("short"))
    }

    @Test
    fun `malformed LLM responses are recovered`() {
        val base = """{"choices":[{"message":{"role":"assistant","content":"pong"}}],"usage":{"total_tokens":2}}"""
        val fenced = "```json\n$base\n```"
        val prefixed = "Here is the JSON: $base Hope it helps."
        assertEquals(base, JsonConverterFactory.extractJsonObject(fenced))
        assertEquals(base, JsonConverterFactory.extractJsonObject(prefixed))
        val missingFields = """{"choices":[{"message":{"content":"only content"}}]}"""
        val extracted = JsonConverterFactory.extractJsonObject(missingFields)
        assertTrue(org.json.JSONObject(extracted).getJSONArray("choices").length() == 1)
        assertTrue(runCatching { JsonConverterFactory.extractJsonObject("no json here") }.exceptionOrNull() is JSONException)
    }

    @Test
    fun `errors map to sealed LlmError categories`() {
        fun http(code: Int) = HttpException(
            Response.error<Any>(code, ResponseBody.create("text/plain".toMediaType(), ""))
        )
        assertTrue(mapToLlmError(http(401)) is LlmError.AuthError)
        assertTrue(mapToLlmError(http(429)) is LlmError.RateLimit)
        assertTrue(mapToLlmError(http(503)) is LlmError.ServerError)
        assertTrue(mapToLlmError(SocketTimeoutException()) is LlmError.NetworkError)
        assertTrue(mapToLlmError(JSONException("bad json")) is LlmError.ParseError)
        assertTrue(mapToLlmError(LlmError.AuthError()) is LlmError.AuthError)
        assertFalse(mapToLlmError(http(401)).isRetryable())
        assertTrue(mapToLlmError(http(503)).isRetryable())
    }
}
