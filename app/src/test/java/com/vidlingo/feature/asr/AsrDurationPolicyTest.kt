package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Test

class AsrDurationPolicyTest {
    @Test
    fun `prefers metadata when available`() {
        assertEquals(91_000L, AsrDurationPolicy.resolve(91_000L, 120_000L, 60_000L))
    }

    @Test
    fun `falls back to probed duration when metadata is zero`() {
        assertEquals(91_000L, AsrDurationPolicy.resolve(0L, 91_000L, 120_000L))
    }

    @Test
    fun `falls back to default when both are zero`() {
        assertEquals(120_000L, AsrDurationPolicy.resolve(0L, 0L, 120_000L))
    }
}
