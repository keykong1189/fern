package com.vidlingo.feature.asr

import com.vidlingo.core.dispatchers.DispatcherProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

interface AsrEngine {
    suspend fun transcribe(pcm: ByteArray, lang: String): List<AsrSegment>
}

object WhisperJni {
    init {
        System.loadLibrary("vidlingo_whisper")
    }

    external fun transcribe(modelPath: String, pcm: ByteArray, lang: String): Array<String>
}

@Singleton
class WhisperAsrEngine @Inject constructor(
    private val modelManager: AsrModelManager,
    private val model: com.vidlingo.core.storage.SettingsRepository,
    private val dispatchers: DispatcherProvider,
) : AsrEngine {
    override suspend fun transcribe(pcm: ByteArray, lang: String): List<AsrSegment> =
        withContext(dispatchers.io) {
            if (pcm.isEmpty()) return@withContext emptyList()
            val modelName = model.asrModelName
            val selected = modelName.first()
            val asrModel = AsrModel.fromName(selected)
            val path = modelManager.resolveModelPath(asrModel)
            if (!path.exists()) throw IllegalStateException("模型尚未下载：${asrModel.label}")
            WhisperJni.transcribe(path.absolutePath, pcm, lang).mapNotNull { row ->
                val parts = row.split('\t', limit = 3)
                if (parts.size != 3) return@mapNotNull null
                val start = parts[0].toLongOrNull() ?: return@mapNotNull null
                val end = parts[1].toLongOrNull() ?: return@mapNotNull null
                val text = parts[2].trim()
                if (text.isBlank()) null else AsrSegment(start, end, text)
            }
        }
}
