package com.vidlingo.core.network

data class ChatMessage(val role: String, val content: String)

data class ChatRequest(
    val model: String,
    val messages: List<ChatMessage>,
    val temperature: Float = 0f,
    val max_tokens: Int = 1,
    val response_format: Map<String, String>? = null,
)

data class ChatChoice(
    val index: Int = 0,
    val message: ChatMessage = ChatMessage("assistant", ""),
    val finish_reason: String? = null,
)

data class Usage(
    val prompt_tokens: Int = 0,
    val completion_tokens: Int = 0,
    val total_tokens: Int = 0,
)

data class ChatResponse(val choices: List<ChatChoice>, val usage: Usage? = null)
