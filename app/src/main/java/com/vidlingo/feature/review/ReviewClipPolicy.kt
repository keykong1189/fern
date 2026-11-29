package com.vidlingo.feature.review

/**
 * v3.5.4：复习卡媒体兜底。没有可用片段时不要强塞无关画面，改为纯音频/文本提示。
 */
object ReviewClipPolicy {
    fun useAudioFallback(mediaItemId: String, uri: String, clipStartMs: Long, clipEndMs: Long): Boolean =
        mediaItemId.isBlank() || uri.isBlank() || clipEndMs <= clipStartMs
}
