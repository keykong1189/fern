package com.vidlingo.core.ui

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class HapticPulseTest {
    private class Counter : HapticFeedback {
        var count = 0
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            count++
        }
    }

    @Before
    fun setUp() {
        HapticPulse.resetForTest()
    }

    @After
    fun tearDown() {
        HapticPulse.resetForTest()
    }

    @Test
    fun `disabled switch produces no vibration`() {
        val haptics = Counter()
        HapticPulse.enabled = false
        repeat(3) { HapticPulse.perform(haptics) }
        assertEquals(0, haptics.count)
    }

    @Test
    fun `concurrent feedback sources produce a single light tap`() {
        val haptics = Counter()
        HapticPulse.perform(haptics)
        HapticPulse.perform(haptics)
        assertEquals(1, haptics.count)
    }

    @Test
    fun `enabled switch vibrates once`() {
        val haptics = Counter()
        HapticPulse.perform(haptics)
        assertEquals(1, haptics.count)
    }
}
