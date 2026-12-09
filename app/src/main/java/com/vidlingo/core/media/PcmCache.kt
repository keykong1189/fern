package com.vidlingo.core.media

import android.content.Context
import android.net.Uri
import android.system.Os
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

/**
 * 音频解码结果的磁盘缓存（Android 侧：拿源文件指纹 + 管理缓存目录）。
 *
 * 只缓存「完整解码成功」的 PCM，解码中途失败一律删临时文件；源文件指纹拿不到
 * （非 seekable 的 content provider）时直接不缓存，宁可重解码也不拿错音频。
 */
class PcmCache @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val dir = File(context.cacheDir, PcmCachePolicy.CACHE_DIR_NAME)
    private val lock = Any()

    /** 源文件 (size, mtimeSec)；拿不到返回 null，调用方跳过缓存。 */
    fun sourceFingerprint(videoUri: String): Pair<Long, Long>? = runCatching {
        val afd = context.contentResolver.openAssetFileDescriptor(videoUri.toUri(), "r")
            ?: return null
        afd.use { descriptor ->
            val stat = Os.fstat(descriptor.fileDescriptor)
            val size = stat.st_size
            if (size <= 0L) return null
            size to stat.st_mtim.tv_sec
        }
    }.getOrNull()

    /** 命中返回可复用文件；传 deleteOnClose=false，避免 Worker finally 把它删掉。 */
    fun locate(key: String, expectedBytes: Long): File? {
        if (!PcmCachePolicy.isUsable(File(dir, PcmCachePolicy.pcmFileName(key)), expectedBytes)) {
            return null
        }
        return synchronized(lock) {
            val file = File(dir, PcmCachePolicy.pcmFileName(key))
            if (PcmCachePolicy.isUsable(file, expectedBytes)) {
                runCatching { file.setLastModified(System.currentTimeMillis()) }
                file
            } else {
                null
            }
        }
    }

    /** 在缓存目录里开一个临时文件；调用方写入后调用 [commit] 或 [discard]。 */
    fun newTemp(key: String): File {
        synchronized(lock) {
            if (!dir.exists()) runCatching { dir.mkdirs() }
        }
        val temp = File(dir, PcmCachePolicy.tmpFileName(key))
        if (temp.exists()) runCatching { temp.delete() }
        return temp
    }

    /** 原子改名为正式缓存，并做容量淘汰。失败返回 null（调用方删临时文件即可）。 */
    fun commit(key: String, temp: File, expectedBytes: Long): File? = synchronized(lock) {
        val final = File(dir, PcmCachePolicy.pcmFileName(key))
        if (!PcmCachePolicy.isUsable(temp, expectedBytes)) return@synchronized null
        if (final.exists()) runCatching { final.delete() }
        if (!runCatching { temp.renameTo(final) }.getOrDefault(false)) return@synchronized null
        PcmCachePolicy.evict(dir, PcmCachePolicy.MAX_CACHE_BYTES, key)
        final
    }

    fun discard(key: String) {
        synchronized(lock) {
            runCatching { File(dir, PcmCachePolicy.tmpFileName(key)).delete() }
        }
    }

    fun clear() {
        synchronized(lock) {
            dir.listFiles()?.forEach { runCatching { it.delete() } }
        }
    }
}
