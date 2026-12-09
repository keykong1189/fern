package com.vidlingo.core.media

import java.io.File
import java.security.MessageDigest
import kotlin.math.min

/**
 * PCM 磁盘缓存的纯策略（无 Android 依赖，便于 JVM 单测）。
 *
 * 解码 1h37m 音频在 x86 模拟器上要 8min；同一视频重跑 ASR（调参、失败重试、
 * 重新翻译）时完全重复这段开销。缓存键绑定「视频 URI + 源文件大小 + 修改时间 +
 * 解码区间 + 采样率」，源视频被替换会自然失效，不会拿旧 PCM 冒充新音频。
 */
object PcmCachePolicy {
    const val CACHE_DIR_NAME = "vidlingo_asr_pcm"

    /** 16kHz 单声道 PCM16 = 32KB/s ≈ 1.9MB/min；512MB 可留 2 部长片。 */
    const val MAX_CACHE_BYTES = 512L * 1024 * 1024

    fun keyFor(
        videoUri: String,
        sourceSizeBytes: Long,
        sourceModifiedSec: Long,
        startMs: Long,
        endMs: Long,
        sampleRateHz: Int,
    ): String {
        val raw = listOf(
            videoUri, sourceSizeBytes, sourceModifiedSec, startMs, endMs, sampleRateHz,
        ).joinToString("|")
        val digest = MessageDigest.getInstance("MD5").digest(raw.toByteArray(Charsets.UTF_8))
        return buildString(32) {
            for (byte in digest) {
                val value = byte.toInt() and 0xFF
                append(Character.forDigit(value ushr 4, 16))
                append(Character.forDigit(value and 0x0F, 16))
            }
        }
    }

    fun pcmFileName(key: String): String = "$key.raw"

    fun tmpFileName(key: String): String = "$key.tmp"

    /** AAC 帧边界会多写几帧（1024 samples @48k ≈ 2KB PCM16）；留 64KB 容差。 */
    const val BYTE_TOLERANCE = 64L * 1_024

    /** 命中条件：文件存在且字节数与计划值在容差内。 */
    fun isUsable(file: File?, expectedBytes: Long): Boolean {
        if (file == null || !file.isFile || expectedBytes <= 0L) return false
        val delta = kotlin.math.abs(file.length() - expectedBytes)
        return delta <= BYTE_TOLERANCE
    }

    /**
     * LRU 淘汰：按 lastModified 由旧到新删，直到总量 <= 上限；当前写入键永不删除。
     * 返回实际删除的字节数，便于诊断。
     */
    fun evict(dir: File, maxBytes: Long, keepKey: String): Long {
        val keepName = pcmFileName(keepKey)
        val candidates = dir.listFiles { file ->
            file.isFile && file.name.endsWith(".raw") && file.name != keepName
        }?.sortedBy { it.lastModified() } ?: return 0L
        val keepBytes = File(dir, keepName).let { if (it.isFile) it.length() else 0L }
        var total = keepBytes + candidates.sumOf { it.length() }
        var freed = 0L
        for (file in candidates) {
            if (total <= maxBytes) break
            total -= file.length()
            freed += file.length()
            runCatching { file.delete() }
        }
        // 顺手清理上一次异常退出残留的 .tmp（只清理非当前键）。
        val tmpPrefix = keepKey.substring(0, min(8, keepKey.length))
        dir.listFiles { file ->
            file.isFile && file.name.endsWith(".tmp") && !file.name.startsWith(tmpPrefix)
        }?.forEach { runCatching { it.delete() } }
        return freed
    }
}
