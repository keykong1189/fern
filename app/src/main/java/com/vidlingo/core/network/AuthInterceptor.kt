package com.vidlingo.core.network

import okhttp3.Interceptor
import okhttp3.Response

/** 每次请求从 EncryptedSharedPreferences 同步读取 Key，日志与其他位置均不保存完整值。 */
class AuthInterceptor(private val apiKeyProvider: () -> String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val key = apiKeyProvider()
        val request = if (key.isBlank()) {
            chain.request()
        } else {
            chain.request().newBuilder()
                .header("Authorization", "Bearer $key")
                .build()
        }
        return chain.proceed(request)
    }
}
