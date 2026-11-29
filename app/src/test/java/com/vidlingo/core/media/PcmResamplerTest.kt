package com.vidlingo.core.media

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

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
    fun `same rate returns copy and invalid rate returns empty`() {
        val input = shortArrayOf(1, 2, 3)
        assertArrayEquals(input, PcmResampler.resample(input, 16_000, 16_000))
        assertEquals(0, PcmResampler.resample(input, 0, 16_000).size)
    }
}
