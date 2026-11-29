package com.vidlingo.core.network

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okhttp3.ResponseBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import retrofit2.Converter
import retrofit2.Retrofit
import java.lang.reflect.Type

/**
 * 不引入未列出的 JSON 库：用 Android framework 的 org.json 实现 Retrofit Converter。
 * Phase 2 模块 5 可直接复用同一 DTO 契约。
 */
class JsonConverterFactory : Converter.Factory() {
    override fun requestBodyConverter(
        type: Type,
        parameterAnnotations: Array<out Annotation>,
        methodAnnotations: Array<out Annotation>,
        retrofit: Retrofit,
    ): Converter<*, RequestBody>? = when (type) {
        ChatRequest::class.java -> Converter<ChatRequest, RequestBody> { req ->
            val json = JSONObject().apply {
                put("model", req.model)
                put("temperature", req.temperature.toDouble())
                put("max_tokens", req.max_tokens)
                req.response_format?.let { format ->
                    put("response_format", JSONObject().apply { format.forEach { (k, v) -> put(k, v) } })
                }
                put("messages", JSONArray().apply {
                    req.messages.forEach { message ->
                        put(JSONObject().apply {
                            put("role", message.role)
                            put("content", message.content)
                        })
                    }
                })
            }
            RequestBody.create(JSON_MEDIA_TYPE, json.toString())
        }
        else -> null
    }

    override fun responseBodyConverter(
        type: Type,
        annotations: Array<out Annotation>,
        retrofit: Retrofit,
    ): Converter<ResponseBody, *>? = when (type) {
        ChatResponse::class.java -> Converter<ResponseBody, ChatResponse> { body ->
            val root = JSONObject(extractJsonObject(body.string()))
            val choices = root.optJSONArray("choices") ?: JSONArray()
            val parsed = (0 until choices.length()).mapNotNull { index ->
                runCatching {
                    val item = choices.getJSONObject(index)
                    val message = item.optJSONObject("message")
                    ChatChoice(
                        index = item.optInt("index", index),
                        message = ChatMessage(
                            role = message?.optString("role", "assistant") ?: "assistant",
                            content = message?.optString("content", "") ?: "",
                        ),
                        finish_reason = item.optString("finish_reason", "").takeIf { it.isNotBlank() },
                    )
                }.getOrNull()
            }
            val usageJson = root.optJSONObject("usage")
            val usage = usageJson?.let {
                Usage(
                    prompt_tokens = it.optInt("prompt_tokens"),
                    completion_tokens = it.optInt("completion_tokens"),
                    total_tokens = it.optInt("total_tokens"),
                )
            }
            ChatResponse(parsed, usage)
        }
        else -> null
    }

    companion object {
        /**
         * LLM 返回容错：剥离 ```json 围栏与前后文字，只取第一个 { 到最后一个 } 的子串。
         * 字段缺失/类型不符由各 DTO 的 opt* 读取继续兜底。
         */
        fun extractJsonObject(raw: String): String {
            val start = raw.indexOf('{')
            val end = raw.lastIndexOf('}')
            if (start < 0 || end <= start) throw JSONException("no JSON object found")
            return raw.substring(start, end + 1)
        }

        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
