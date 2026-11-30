package com.vidlingo.feature.asr

import kotlin.math.log10
import kotlin.math.sqrt

data class AudioLevel(val rmsDbfs: Float, val peakDbfs: Float)

/**
 * 静音分块直接跳过 Whisper，避免把算力花在无人声的片段上。
 * 阈值刻意保守：只有整体 RMS 与峰值都极低才跳过，低声说话不会被吞掉。
 */
object AsrAudioPolicy {
    const val RMS_DBFS_THRESHOLD = -50f
    const val PEAK_DBFS_THRESHOLD = -38f
    private const val MAX_AMPLITUDE = 32768f

    fun level(pcm: ByteArray): AudioLevel {
        if (pcm.size < 2) return AudioLevel(-Float.MAX_VALUE, -Float.MAX_VALUE)
        var sum = 0.0
        var peak = 0.0
        var count = 0
        var i = 0
        while (i + 1 < pcm.size) {
            val sample = ((pcm[i + 1].toInt() shl 8) or (pcm[i].toInt() and 0xFF)).toShort().toInt()
            val amplitude = kotlin.math.abs(sample).toDouble()
            sum += amplitude * amplitude
            if (amplitude > peak) peak = amplitude
            count++
            i += 2
        }
        if (count == 0) return AudioLevel(-Float.MAX_VALUE, -Float.MAX_VALUE)
        val rms = sqrt(sum / count)
        return AudioLevel(
            rmsDbfs = toDbfs(rms),
            peakDbfs = toDbfs(peak),
        )
    }

    fun shouldSkip(pcm: ByteArray): Boolean {
        val audio = level(pcm)
        return audio.rmsDbfs < RMS_DBFS_THRESHOLD && audio.peakDbfs < PEAK_DBFS_THRESHOLD
    }

    private fun toDbfs(amplitude: Double): Float =
        if (amplitude <= 0.0) -Float.MAX_VALUE
        else (20.0 * log10(amplitude / MAX_AMPLITUDE)).toFloat()
}
