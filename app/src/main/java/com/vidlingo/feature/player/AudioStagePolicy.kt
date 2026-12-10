package com.vidlingo.feature.player

/** v3.9：音频文件没有视频帧，播放器应显示音频舞台而不是黑屏。 */
object AudioStagePolicy {
    private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "wav", "ogg", "flac", "opus")

    fun isAudioOnly(displayName: String, width: Int, height: Int): Boolean {
        val ext = displayName.substringAfterLast('.', missingDelimiterValue = "").lowercase()
        return ext in AUDIO_EXTENSIONS || (width <= 0 && height <= 0 && ext.isNotEmpty())
    }

    fun label(displayName: String): String = "音频 · ${displayName.substringBeforeLast('.')}"
}
