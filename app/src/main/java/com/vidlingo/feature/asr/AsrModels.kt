package com.vidlingo.feature.asr

data class AsrSegment(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

data class PcmChunk(
    val offsetMs: Long,
    val bytes: ByteArray,
)

enum class AsrModel(
    val label: String,
    val fileName: String,
    val url: String,
) {
    TINY("tiny", "ggml-tiny.bin", "https://hf-mirror.com/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin"),
    BASE("base", "ggml-base.bin", "https://hf-mirror.com/ggerganov/whisper.cpp/resolve/main/ggml-base.bin"),
    SMALL("small", "ggml-small.bin", "https://hf-mirror.com/ggerganov/whisper.cpp/resolve/main/ggml-small.bin"),
    ;

    companion object {
        fun fromName(name: String): AsrModel =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) || it.label.equals(name, ignoreCase = true) }
                ?: TINY
    }
}

object AsrChunker {
    fun chunk(pcm: ByteArray, sampleRateHz: Int, chunkMs: Long): List<PcmChunk> {
        if (pcm.isEmpty() || sampleRateHz <= 0 || chunkMs <= 0) return emptyList()
        val chunkBytes = (sampleRateHz.toLong() * 2L * chunkMs / 1_000L).toInt().coerceAtLeast(2)
        return pcm.asIterable().chunked(chunkBytes).mapIndexed { index, bytes ->
            PcmChunk(offsetMs = index * chunkMs, bytes = bytes.toByteArray())
        }
    }
}
