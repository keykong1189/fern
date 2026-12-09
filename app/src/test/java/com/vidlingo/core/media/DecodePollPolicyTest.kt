package com.vidlingo.core.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 解码轮询策略单测。
 *
 * 真机 1h37m 音频解码耗 106min（0.92x 实时），根因是旧循环每帧用 10ms 超时等输出：
 * AAC 1024 samples @48kHz ≈ 21.3ms/帧，全片约 27.5 万帧，10ms × 27.5 万 ≈ 46min 纯等待。
 * 本策略把超时降到 1ms，并用空轮询让出 CPU，避免忙等烧核。
 */
class DecodePollPolicyTest {

    @Test
    fun `poll timeout is at least 5x shorter than legacy 10ms`() {
        assertTrue(
            "timeout must be <= 2000us (legacy 10000us)",
            DecodePollPolicy.OUTPUT_TIMEOUT_US <= 2_000L,
        )
        assertTrue(
            "input timeout must also be short",
            DecodePollPolicy.INPUT_TIMEOUT_US <= 2_000L,
        )
    }

    @Test
    fun `estimated worst-case wait drops from 46min to under 10min`() {
        val frames = 275_000L
        val legacyMs = DecodePollPolicy.estimatedWaitMs(frames, 10_000L)
        val optimizedMs = DecodePollPolicy.estimatedWaitMs(frames, DecodePollPolicy.OUTPUT_TIMEOUT_US)
        assertEquals(2_750_000L, legacyMs) // 45.8min
        assertTrue(
            "optimized wait must be < 10min, was ${optimizedMs / 60_000}min",
            optimizedMs < 600_000L,
        )
    }

    @Test
    fun `yield only after consecutive idle polls reach threshold`() {
        assertFalse(DecodePollPolicy.shouldYield(0))
        assertFalse(DecodePollPolicy.shouldYield(DecodePollPolicy.IDLE_YIELD_THRESHOLD - 1))
        assertTrue(DecodePollPolicy.shouldYield(DecodePollPolicy.IDLE_YIELD_THRESHOLD))
        assertTrue(DecodePollPolicy.shouldYield(DecodePollPolicy.IDLE_YIELD_THRESHOLD + 5))
    }
}
