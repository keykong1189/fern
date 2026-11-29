package com.vidlingo.feature.player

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
}
