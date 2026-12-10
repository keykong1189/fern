package com.vidlingo.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleOnboardingPolicyTest {
    @Test
    fun `guide shows only when no subtitle exists`() {
        assertTrue(SubtitleOnboardingPolicy.shouldShow(hasCues = false, hasHardCues = false))
        assertFalse(SubtitleOnboardingPolicy.shouldShow(hasCues = true, hasHardCues = false))
        assertFalse(SubtitleOnboardingPolicy.shouldShow(hasCues = false, hasHardCues = true))
    }

    @Test
    fun `narrow player uses single column`() {
        assertEquals(1, SubtitleOnboardingPolicy.columns(393))
        assertEquals(4, SubtitleOnboardingPolicy.rows(4, 393))
    }

    @Test
    fun `wide player uses two columns so ASR button stays visible`() {
        assertEquals(2, SubtitleOnboardingPolicy.columns(1164))
        assertEquals(2, SubtitleOnboardingPolicy.rows(4, 1164))
    }

    @Test
    fun `no subtitle guide means the video stage gets all remaining space`() {
        assertTrue(SubtitleOnboardingPolicy.useFullStage(true))
        assertFalse(SubtitleOnboardingPolicy.useFullStage(false))
    }
}
