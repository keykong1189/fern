package com.vidlingo.core.media

import kotlin.math.floor
import kotlin.math.roundToInt

object PcmRange {
    fun plannedSampleCount(startMs: Long, endMs: Long, sampleRateHz: Int): Int {
        if (endMs <= startMs || sampleRateHz <= 0) return 0
        return ((endMs - startMs) * sampleRateHz / 1_000L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }
}

/** 线性插值重采样；只处理 PCM16 short 数据，不引入第三方音频库。 */
object PcmResampler {
    fun resample(input: ShortArray, fromRateHz: Int, toRateHz: Int): ShortArray {
        if (input.isEmpty() || fromRateHz <= 0 || toRateHz <= 0) return ShortArray(0)
        if (fromRateHz == toRateHz) return input.copyOf()

        val ratio = toRateHz.toDouble() / fromRateHz.toDouble()
        val outputSize = (input.size * ratio).toInt().coerceAtLeast(1)
        val output = ShortArray(outputSize)
        for (i in 0 until outputSize) {
            val position = i / ratio
            val leftIndex = floor(position).toInt().coerceAtMost(input.lastIndex)
            val rightIndex = (leftIndex + 1).coerceAtMost(input.lastIndex)
            val fraction = (position - leftIndex).coerceIn(0.0, 1.0)
            val value = input[leftIndex] * (1.0 - fraction) + input[rightIndex] * fraction
            output[i] = value.roundToInt().toShort()
        }
        return output
    }
}
