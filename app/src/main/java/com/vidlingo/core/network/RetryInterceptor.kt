package com.vidlingo.core.network

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/** 网络错误 / 5xx 最多重试 3 次，指数退避 1s/2s/4s；4xx 不重试。 */
class RetryInterceptor(
    private val maxRetries: Int = 3,
    private val sleeper: (Long) -> Unit = { Thread.sleep(it) },
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        for (attempt in 0..maxRetries) {
            try {
                val response = chain.proceed(request)
                if (isRetryableStatus(response.code) && attempt < maxRetries) {
                    response.close()
                    sleeper(backoffMs(attempt))
                    continue
                }
                return response
            } catch (e: IOException) {
                if (attempt == maxRetries) throw e
                sleeper(backoffMs(attempt))
            }
        }
        throw IOException("retry exhausted")
    }

    companion object {
        fun backoffMs(attempt: Int): Long = 1000L * (1L shl attempt.coerceIn(0, 2))

        /** 4xx 一律不重试；5xx 与网络异常重试。 */
        fun isRetryableStatus(code: Int): Boolean = code in 500..599
    }
}
