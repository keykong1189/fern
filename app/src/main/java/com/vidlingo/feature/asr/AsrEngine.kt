package com.vidlingo.feature.asr

import com.vidlingo.core.dispatchers.DispatcherProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** 一次识别会话：模型只加载一次，供多个 30s 分块复用。 */
interface AsrSession {
    suspend fun transcribe(pcm: ByteArray, lang: String): List<AsrSegment>
    fun close()
}

interface AsrEngine {
    suspend fun transcribe(pcm: ByteArray, lang: String): List<AsrSegment>
    suspend fun openSession(): AsrSession? = null
}

object WhisperJni {
    init {
        System.loadLibrary("vidlingo_whisper")
    }

    external fun transcribe(modelPath: String, pcm: ByteArray, lang: String): Array<String>
    external fun createContext(modelPath: String): Long
    external fun transcribeWithContext(handle: Long, pcm: ByteArray, lang: String): Array<String>
    external fun transcribeWithThreads(handle: Long, pcm: ByteArray, lang: String, threads: Int): Array<String>
    external fun freeContext(handle: Long)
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
            val path = resolveModelPath()
            WhisperJni.transcribe(path.absolutePath, pcm, lang).let(::parseRows)
        }

    /** 模型只加载一次：分块识别避免每个 30s chunk 都重复 init/free，速度接近其他本地 ASR App。 */
    override suspend fun openSession(): AsrSession = withContext(dispatchers.io) {
        val path = resolveModelPath()
        val handle = WhisperJni.createContext(path.absolutePath)
        if (handle == 0L) throw IllegalStateException("模型加载失败：${path.name}")
        val threads = AsrSpeedPolicy.threads()

        object : AsrSession {
            private var closed = false

            override suspend fun transcribe(pcm: ByteArray, lang: String): List<AsrSegment> =
                withContext(dispatchers.io) {
                    if (closed || pcm.isEmpty()) emptyList()
                    else WhisperJni.transcribeWithThreads(handle, pcm, lang, threads).let(::parseRows)
                }

            override fun close() {
                if (closed) return
                closed = true
                runCatching { WhisperJni.freeContext(handle) }
            }
        }
    }

    private suspend fun resolveModelPath(): java.io.File {
        val selected = model.asrModelName.first()
        val asrModel = AsrModel.fromName(selected)
        val path = modelManager.resolveModelPath(asrModel)
        if (!path.exists()) throw IllegalStateException("模型尚未下载：${asrModel.label}")
        return path
    }

    private fun parseRows(rows: Array<String>): List<AsrSegment> = rows.mapNotNull { row ->
        val parts = row.split('\t', limit = 3)
        if (parts.size != 3) return@mapNotNull null
        val start = parts[0].toLongOrNull() ?: return@mapNotNull null
        val end = parts[1].toLongOrNull() ?: return@mapNotNull null
        val text = parts[2].trim()
        if (text.isBlank()) null else AsrSegment(start, end, text)
    }
}
