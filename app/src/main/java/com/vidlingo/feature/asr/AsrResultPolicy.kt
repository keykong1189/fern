package com.vidlingo.feature.asr

/** ASR 何时算失败：全块异常或过滤后无任何可学习片段。返回失败文案，成功则为 null。 */
object AsrResultPolicy {
    fun failureReason(chunkCount: Int, failedChunks: Int, usableCount: Int): String? = when {
        chunkCount > 0 && failedChunks == chunkCount -> "语音识别失败"
        usableCount == 0 -> "未识别到有效语音"
        else -> null
    }
}
