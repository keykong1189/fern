package com.vidlingo.core.network

import retrofit2.http.Body
import retrofit2.http.POST

interface LlmService {
    @POST("chat/completions")
    suspend fun chat(@Body req: ChatRequest): ChatResponse
}
