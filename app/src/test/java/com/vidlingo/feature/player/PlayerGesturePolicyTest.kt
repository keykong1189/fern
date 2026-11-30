package com.vidlingo.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerGesturePolicyTest {
    @Test
    fun `swipe down lowers volume and brightness`() {
        assertEquals(-48f, PlayerGesturePolicy.upwardDelta(48f))
        assertFalse(PlayerGesturePolicy.isRaise(48f))
    }

    @Test
    fun `swipe up raises volume and brightness`() {
        assertEquals(48f, PlayerGesturePolicy.upwardDelta(-48f))
        assertTrue(PlayerGesturePolicy.isRaise(-48f))
    }
}
