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
    /**
     * 把 MediaCodec 输出的交错多声道 PCM16 下混为单声道。
     * MediaCodec 解码立体声 AAC 后会输出 L,R,L,R... 交错数据；若直接当单声道重采样，
     * 左右声道会被当成一条波形，时长被拉伸 channelCount 倍并被截断，ASR 引擎只能拿到失真音频。
     */
    fun downmixToMono(interleaved: ShortArray, channelCount: Int): ShortArray {
        val channels = channelCount.coerceAtLeast(1)
        if (channels == 1) return interleaved.copyOf()
        val frames = interleaved.size / channels
        val mono = ShortArray(frames)
        for (frame in 0 until frames) {
            var sum = 0
            val base = frame * channels
            for (channel in 0 until channels) sum += interleaved[base + channel].toInt()
            mono[frame] = (sum / channels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return mono
    }

    fun resample(input: ShortArray, fromRateHz: Int, toRateHz: Int): ShortArray {
        if (input.isEmpty() || fromRateHz <= 0 || toRateHz <= 0) return ShortArray(0)
        if (fromRateHz == toRateHz) return input.copyOf()

        // 整数倍降采样快速路径（本项目 48kHz→16kHz 为 3:1）：
        // 插值公式在 position=i/step 恰好为整数时 fraction=0，输出就是每 step 个取第 1 个。
        // 用整数索引替代 double floor + 插值，避免每个样本一次浮点运算；1h37m 音频约 5760 万样本，
        // 这是音频解码阶段（占全片耗时 87%）的主要 CPU 开销之一。PcmResamplerTest 验证逐样本一致。
        if (fromRateHz > toRateHz && fromRateHz % toRateHz == 0) {
            val step = fromRateHz / toRateHz
            val size = input.size / step
            val out = ShortArray(size)
            for (i in 0 until size) out[i] = input[i * step]
            return out
        }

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

/**
 * 跨解码块保相位的重采样器。
 *
 * MediaCodec 每次输出一帧 AAC（通常 1024 样本 @48kHz），旧实现逐块 `input.size / 3`
 * 取整，每帧丢 0.33 样本（0.098%）；1h37m 累积约 5.4s，字幕越到后段越早出现。
 * 这里用累计输入样本数决定应输出多少样本，并保留上一块尾部用于跨块插值，
 * 输出与「整段音频一次性重采样」逐样本一致。
 */
class StreamingResampler(
    private val fromRateHz: Int,
    private val toRateHz: Int,
) {
    private var inputCount = 0L
    private var outputCount = 0L
    private var previousBlock: ShortArray? = null

    fun resample(input: ShortArray): ShortArray {
        if (fromRateHz == toRateHz || input.isEmpty()) return input.copyOf()
        val blockStart = inputCount
        inputCount += input.size
        val targetTotal = inputCount * toRateHz / fromRateHz
        val count = (targetTotal - outputCount).coerceAtLeast(0L)
        if (count > Int.MAX_VALUE) error("resampler output overflow")
        val out = ShortArray(count.toInt())
        val prev = previousBlock
        for (j in out.indices) {
            val globalOut = outputCount + j
            val position = globalOut.toDouble() * fromRateHz / toRateHz
            val local = position - blockStart
            val value = when {
                local < 0.0 -> {
                    val k = (prev?.size ?: 0) + local.toInt()
                    if (prev != null && k >= 0 && k < prev.size) prev[k].toDouble() else input[0].toDouble()
                }
                local >= input.size -> input[input.lastIndex].toDouble()
                else -> {
                    val left = floor(local).toInt()
                    val right = (left + 1).coerceAtMost(input.lastIndex)
                    val fraction = (local - left).coerceIn(0.0, 1.0)
                    input[left] * (1.0 - fraction) + input[right] * fraction
                }
            }
            out[j] = value.roundToInt().toShort()
        }
        outputCount += count
        previousBlock = input
        return out
    }
}
