package com.vidlingo.feature.hardsubtitle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class FrameSignaturePolicyTest {
    @Test
    fun `same crop pattern yields same signature`() {
        val pixels = IntArray(32 * 16) { -1 }
        val sampler = { x: Int, y: Int -> pixels[y * 32 + x] }

        assertEquals(
            FrameSignaturePolicy.signature(32, 16, sampler),
            FrameSignaturePolicy.signature(32, 16, sampler),
        )
    }

    @Test
    fun `one changed sample pixel changes signature`() {
        val before = IntArray(32 * 16) { 0xFF000000.toInt() }
        val after = before.copyOf()
        after[8 * 32 + 16] = 0xFFFFFFFF.toInt()

        assertNotEquals(
            FrameSignaturePolicy.signature(32, 16) { x, y -> before[y * 32 + x] },
            FrameSignaturePolicy.signature(32, 16) { x, y -> after[y * 32 + x] },
        )
    }

    @Test
    fun `different crop size changes signature`() {
        val sampler = { _: Int, _: Int -> 0xFF808080.toInt() }

        assertNotEquals(
            FrameSignaturePolicy.signature(32, 16, sampler),
            FrameSignaturePolicy.signature(64, 16, sampler),
        )
    }
}
