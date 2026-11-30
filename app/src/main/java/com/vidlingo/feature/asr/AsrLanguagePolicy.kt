package com.vidlingo.feature.asr

/** ASR 语言策略：交给 Whisper 自动检测，避免强制英文把中文/多语音视频识别成空。 */
object AsrLanguagePolicy {
    const val WHISPER_LANGUAGE = "auto"
}
