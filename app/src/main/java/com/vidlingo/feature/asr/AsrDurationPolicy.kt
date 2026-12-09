package com.vidlingo.feature.asr

/**
 * ASR 时长解析：优先用媒体库元数据，元数据为 0（导入时未解析）时用
 * MediaMetadataRetriever 从文件读到的真实时长，最后才回退默认值。
 */
object AsrDurationPolicy {
    fun resolve(metadataMs: Long, probedMs: Long, fallbackMs: Long): Long =
        metadataMs.takeIf { it > 0L }
            ?: probedMs.takeIf { it > 0L }
            ?: fallbackMs
}
