package com.vidlingo.core.media

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.roundToInt

class PcmResamplerTest {
    @Test
    fun `planned sample count follows duration and sample rate`() {
        assertEquals(32_000, PcmRange.plannedSampleCount(1_000L, 3_000L, 16_000))
        assertEquals(0, PcmRange.plannedSampleCount(3_000L, 1_000L, 16_000))
        assertEquals(0, PcmRange.plannedSampleCount(0L, 1_000L, 0))
    }

    @Test
    fun `resample doubles rate and preserves endpoints`() {
        val input = shortArrayOf(0, 1_000, -1_000, 500)
        val output = PcmResampler.resample(input, 8_000, 16_000)
        assertEquals(8, output.size)
        assertEquals(0.toShort(), output.first())
        assertEquals(500.toShort(), output.last())
    }

    @Test
    fun `integer decimation matches interpolation for 48k to 16k`() {
        // 48k→16k 是整数 3:1：线性插值在整数位置 fraction=0，输出就是每 3 个取第 1 个。
        // 走整数抽取路径必须与原插值逐样本一致（ASR 音频内容不能变）。
        val input = ShortArray(3_000) { (it * 37 % 2000 - 1000).toShort() }
        val fast = PcmResampler.resample(input, 48_000, 16_000)
        // 参考：原始 double floor + 线性插值实现。
        val ratio = 16_000.0 / 48_000.0
        val reference = ShortArray((input.size * ratio).toInt()) { i ->
            val position = i / ratio
            val left = kotlin.math.floor(position).toInt().coerceAtMost(input.lastIndex)
            val right = (left + 1).coerceAtMost(input.lastIndex)
            val fraction = (position - left).coerceIn(0.0, 1.0)
            (input[left] * (1.0 - fraction) + input[right] * fraction)
                .roundToInt().toShort()
        }
        assertArrayEquals(reference, fast)
        assertEquals(1_000, fast.size)
        assertEquals(input[0], fast[0])
        assertEquals(input[2_997], fast.last())
    }

    @Test
    fun `same rate returns copy and invalid rate returns empty`() {
        val input = shortArrayOf(1, 2, 3)
        assertArrayEquals(input, PcmResampler.resample(input, 16_000, 16_000))
        assertEquals(0, PcmResampler.resample(input, 0, 16_000).size)
    }

    @Test
    fun `downmix stereo averages interleaved channels`() {
        val stereo = shortArrayOf(1_000, -1_000, 2_000, 0, -4_000, 4_000)
        assertArrayEquals(shortArrayOf(0, 1_000, 0), PcmResampler.downmixToMono(stereo, 2))
    }

    @Test
    fun `downmix mono copies and keeps frame count`() {
        val mono = shortArrayOf(10, 20, 30)
        assertArrayEquals(mono, PcmResampler.downmixToMono(mono, 1))
        assertEquals(2, PcmResampler.downmixToMono(shortArrayOf(1, 2, 3, 4, 5, 6), 3).size)
    }

    @Test
    fun `streaming resampler keeps accumulated sample count across AAC frames`() {
        // AAC 帧 1024 样本 / 48k→16k 的整数 3:1：逐帧 floor(1024/3)=341 会每帧丢 0.33 样本，
        // 全片累积 0.098% 时间轴漂移。有状态重采样必须按累计输入数取整。
        val resampler = StreamingResampler(48_000, 16_000)
        var total = 0
        for (block in 0 until 1_000) {
            val input = ShortArray(1_024) { ((block * 1_024 + it) * 37 % 2_000 - 1_000).toShort() }
            total += resampler.resample(input).size
        }
        assertEquals(1_000 * 1_024 / 3, total)
    }

    @Test
    fun `streaming resample matches one-shot resample sample by sample`() {
        val blocks = (0 until 20).map { block ->
            ShortArray(1_024) { ((block * 1_024 + it) * 37 % 2_000 - 1_000).toShort() }
        }
        val resampler = StreamingResampler(48_000, 16_000)
        val streamed = buildList {
            blocks.forEach { addAll(resampler.resample(it).toList()) }
        }
        val joined = ShortArray(blocks.sumOf { it.size }) { i -> blocks[i / 1_024][i % 1_024] }
        assertArrayEquals(PcmResampler.resample(joined, 48_000, 16_000), streamed.toShortArray())
    }

    @Test
    fun `streaming resampler handles non integer ratio without drift`() {
        val resampler = StreamingResampler(44_100, 16_000)
        var total = 0
        for (block in 0 until 400) {
            val input = ShortArray(1_024) { ((block * 1_024 + it) * 29 % 2_000 - 1_000).toShort() }
            total += resampler.resample(input).size
        }
        val expected = (400L * 1_024L * 16_000L / 44_100L).toInt()
        assertEquals(expected, total)
    }
}
