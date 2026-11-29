package com.vidlingo.feature.asr

/**
 * Whisper 在纯音乐/环境音片段上会产生 `[Birds]` / `(crying)` 一类音效幻觉字幕。
 * 这类文本不是可学习的语言内容，写库前过滤，并把用户引导到「识别画面硬字幕」。
 */
object AsrQuality {
    private val AmbientCaption = Regex("""^\s*[\[(][^\]\)]{1,48}[\])]\s*$""")

    fun isAmbientCaption(text: String): Boolean = AmbientCaption.matches(text)

    /** 过滤环境音幻觉后仍可学习的片段；全部无效时返回空列表。 */
    fun usableSegments(segments: List<AsrSegment>): List<AsrSegment> =
        segments.filterNot { isAmbientCaption(it.text) }
}
