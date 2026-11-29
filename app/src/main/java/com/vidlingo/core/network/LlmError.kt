package com.vidlingo.core.network

import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeoutException

sealed class LlmError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class NetworkError(message: String, cause: Throwable? = null) : LlmError(message, cause)
    class AuthError(message: String = "API Key 无效或权限不足") : LlmError(message)
    class RateLimit(message: String = "请求频率超限，请稍后重试") : LlmError(message)
    class ServerError(val code: Int, message: String = "服务端错误 ($code)") : LlmError(message)
    class ParseError(message: String = "LLM 返回内容无法解析", cause: Throwable? = null) : LlmError(message, cause)
}

/** 上层据此决定是否重试：仅 NetworkError / ServerError(5xx) 可重试，AuthError/4xx 不重试。 */
fun mapToLlmError(throwable: Throwable): LlmError = when (throwable) {
    is LlmError -> throwable
    is HttpException -> when (throwable.code()) {
        401, 403 -> LlmError.AuthError()
        429 -> LlmError.RateLimit()
        in 500..599 -> LlmError.ServerError(throwable.code())
        else -> LlmError.AuthError("请求被拒绝 (${throwable.code()})")
    }
    is SocketTimeoutException, is TimeoutException -> LlmError.NetworkError("请求超时", throwable)
    is IOException -> LlmError.NetworkError("网络连接失败", throwable)
    else -> LlmError.ParseError(cause = throwable)
}

fun LlmError.isRetryable(): Boolean = this is LlmError.NetworkError || this is LlmError.ServerError
