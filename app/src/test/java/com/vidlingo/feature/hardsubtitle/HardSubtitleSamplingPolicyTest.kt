package com.vidlingo.feature.hardsubtitle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HardSubtitleSamplingPolicyTest {
    @Test
    fun `short videos keep two frames per second`() {
        assertEquals(HardSubtitleSamplingPolicy.FINE_STEP_MS, HardSubtitleSamplingPolicy.frameStepMs(10 * 60_000L))
    }

    @Test
    fun `one hour video drops to half frame per second and still covers full duration`() {
        val durationMs = 60 * 60_000L
        val step = HardSubtitleSamplingPolicy.frameStepMs(durationMs)
        val frames = HardSubtitleSamplingPolicy.frameCount(durationMs, 3_600)

        assertEquals(HardSubtitleSamplingPolicy.COARSE_STEP_MS, step)
        assertEquals(1_800, frames)
        assertTrue((frames - 1) * step < durationMs)
        assertTrue(frames * step >= durationMs)
    }

    @Test
    fun `very long videos drop to four seconds and stay within frame cap`() {
        val durationMs = 180 * 60_000L
        val step = HardSubtitleSamplingPolicy.frameStepMs(durationMs)
        val frames = HardSubtitleSamplingPolicy.frameCount(durationMs, 3_600)

        assertEquals(HardSubtitleSamplingPolicy.VERY_LONG_STEP_MS, step)
        assertEquals(2_700, frames)
        assertTrue(frames * step >= durationMs)
    }

    @Test
    fun `medium videos use one frame per second`() {
        assertEquals(HardSubtitleSamplingPolicy.MEDIUM_STEP_MS, HardSubtitleSamplingPolicy.frameStepMs(30 * 60_000L))
        assertEquals(1_800, HardSubtitleSamplingPolicy.frameCount(30 * 60_000L, 3_600))
    }
}
