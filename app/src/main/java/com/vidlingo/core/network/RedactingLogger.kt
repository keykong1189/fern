package com.vidlingo.core.network

import android.util.Log
import okhttp3.Interceptor
import okhttp3.Response
/** 仅 debug 启用；Authorization 头一律脱敏，绝不输出完整 Key 或请求体中的 Key。 */
class RedactingLogger : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val auth = request.header("Authorization")
        val safeAuth = if (auth.isNullOrBlank()) "<none>" else "Bearer ****"
        // 不打印 request/response body，避免任何敏感内容落到 Logcat
        val response = chain.proceed(request)
        Log.d(
            TAG,
            "${request.method} ${request.url} auth=$safeAuth code=${response.code}",
        )
        return response
    }

    private companion object {
        const val TAG = "VidLingoHttp"
    }
}
