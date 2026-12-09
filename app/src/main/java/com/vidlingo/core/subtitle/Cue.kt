package com.vidlingo.core.subtitle

/**
 * 一条字幕。
 *
 * @param startMs 开始时间（毫秒）
 * @param endMs 结束时间（毫秒）
 * @param zh 中文字幕文本（可能为空）
 * @param en 英文字幕文本（可能为空）
 * @param raw 未经双语拆分的原始可读文本
 * @param speakerId Diarization 聚类 ID（0-based），null=无标签
 */
data class Cue(
    val startMs: Long,
    val endMs: Long,
    val zh: String,
    val en: String,
    val raw: String,
    val speakerId: Int? = null,
)
