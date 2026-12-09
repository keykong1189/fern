package com.vidlingo.core.media

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.min

/**
 * 16kHz 单声道 PCM16 的只读来源。
 *
 * 长视频（1h37m ≈ 178MiB）不能把整段 PCM 驻留堆内：解码时 ByteArrayOutputStream
 * 扩容 + toByteArray 会直接 OOM，切块时再 copyOfRange 又是第二次 OOM。
 * ASR Worker 改用该接口按时间窗读取，文件实现只在堆内保留单个 30s 块。
 */
interface PcmSource : Closeable {
    val sampleRateHz: Int
    val durationMs: Long
    /** 文件来源的真实路径；Moonshine 引擎需要按文件随机读 PCM，内存来源为 null。 */
    val filePath: String? get() = null
    /** 是否命中解码缓存；仅用于性能诊断，不影响识别。 */
    val fromCache: Boolean get() = false
    suspend fun readChunk(offsetMs: Long, durationMs: Long): ByteArray?
}

class ByteArrayPcmSource(
    private val pcm: ByteArray,
    override val sampleRateHz: Int,
    durationMs: Long = -1L,
) : PcmSource {
    private val bytesPerMs = bytesPerMs(sampleRateHz)

    override val durationMs: Long = if (durationMs >= 0L) {
        durationMs
    } else {
        pcm.size / bytesPerMs
    }

    override suspend fun readChunk(offsetMs: Long, durationMs: Long): ByteArray? {
        if (bytesPerMs <= 0L || offsetMs < 0L || durationMs <= 0L || offsetMs >= this.durationMs) {
            return null
        }
        val start = (offsetMs * bytesPerMs).toInt().coerceAtMost(pcm.size)
        val end = (min(this.durationMs, offsetMs + durationMs) * bytesPerMs)
            .toInt().coerceAtMost(pcm.size)
        if (end <= start) return null
        return pcm.copyOfRange(start, end)
    }

    override fun close() = Unit
}

/**
 * 解码时直接落盘的 PCM；默认 [close] 会删除临时文件，调用方必须用 try/finally。
 * 命中磁盘缓存时传 [deleteOnClose] = false，复用文件不能被 finally 删掉。
 */
class FilePcmSource(
    private val file: File,
    override val sampleRateHz: Int,
    durationMs: Long = -1L,
    private val deleteOnClose: Boolean = true,
    override val fromCache: Boolean = false,
) : PcmSource {
    override val filePath: String get() = file.absolutePath
    private val bytesPerMs = bytesPerMs(sampleRateHz)
    private val lock = Any()

    override val durationMs: Long = if (durationMs >= 0L) {
        durationMs
    } else {
        file.length() / bytesPerMs
    }

    override suspend fun readChunk(offsetMs: Long, durationMs: Long): ByteArray? = withContext(Dispatchers.IO) {
        if (bytesPerMs <= 0L || offsetMs < 0L || durationMs <= 0L || offsetMs >= this@FilePcmSource.durationMs) {
            return@withContext null
        }
        synchronized(lock) {
            if (!file.exists()) return@synchronized null
            val start = min(offsetMs * bytesPerMs, file.length())
            val end = min(this@FilePcmSource.durationMs, offsetMs + durationMs)
                .let { min(it * bytesPerMs, file.length()) }
            if (end <= start) return@synchronized null
            RandomAccessFile(file, "r").use { reader ->
                reader.seek(start)
                val out = ByteArray((end - start).toInt())
                reader.readFully(out)
                out
            }
        }
    }

    override fun close() {
        if (deleteOnClose) runCatching { if (file.exists()) file.delete() }
    }
}

private fun bytesPerMs(sampleRateHz: Int): Long =
    if (sampleRateHz > 0) sampleRateHz * 2L / 1_000L else 0L
