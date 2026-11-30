package com.vidlingo.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

class AutoBboxDurationPolicyTest {
    @Test
    fun `metadata duration wins when available`() {
        assertEquals(91_000L, AutoBboxDurationPolicy.resolve(91_000L, 60_000L))
    }

    @Test
    fun `player duration covers zero metadata duration`() {
        assertEquals(91_000L, AutoBboxDurationPolicy.resolve(0L, 91_000L))
    }

    @Test
    fun `negative durations are ignored`() {
        assertEquals(91_000L, AutoBboxDurationPolicy.resolve(-1L, 91_000L))
        assertEquals(0L, AutoBboxDurationPolicy.resolve(-1L, -2L))
    }
}
