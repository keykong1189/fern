package com.vidlingo.feature.player

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackControlPolicyTest {
    @Test
    fun `ended state requires restart`() {
        assertTrue(PlaybackControlPolicy.shouldRestart(Player.STATE_ENDED, 90_000L, 90_000L))
        assertTrue(PlaybackControlPolicy.shouldRestart(Player.STATE_IDLE, 89_900L, 90_000L))
    }

    @Test
    fun `playing in middle does not restart`() {
        assertFalse(PlaybackControlPolicy.shouldRestart(Player.STATE_READY, 45_000L, 90_000L))
        assertFalse(PlaybackControlPolicy.shouldRestart(Player.STATE_BUFFERING, 0L, 0L))
    }

    @Test
    fun `seek position clamps to duration and start`() {
        assertEquals(0L, PlaybackControlPolicy.seekPosition(-10f, 100f, 60_000L))
        assertEquals(30_000L, PlaybackControlPolicy.seekPosition(50f, 100f, 60_000L))
        assertEquals(60_000L, PlaybackControlPolicy.seekPosition(120f, 100f, 60_000L))
        assertEquals(0L, PlaybackControlPolicy.seekPosition(50f, 0f, 60_000L))
        assertEquals(0L, PlaybackControlPolicy.seekPosition(50f, 100f, 0L))
    }
}
