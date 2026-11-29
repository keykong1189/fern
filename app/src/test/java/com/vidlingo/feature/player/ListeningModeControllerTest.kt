package com.vidlingo.feature.player

import com.vidlingo.core.model.ListeningMode
import com.vidlingo.feature.subtitle.MaskMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningModeControllerTest {

    @Test
    fun `blind forces mask NONE regardless of preferred mask`() {
        MaskMode.entries.forEach { preferred ->
            assertEquals(MaskMode.NONE, ListeningModeController.effectiveMask(ListeningMode.BLIND, preferred))
        }
    }

    @Test
    fun `verify and intensive keep preferred mask`() {
        assertEquals(MaskMode.BLUR_EN, ListeningModeController.effectiveMask(ListeningMode.VERIFY, MaskMode.BLUR_EN))
        assertEquals(MaskMode.CLOZE, ListeningModeController.effectiveMask(ListeningMode.INTENSIVE, MaskMode.CLOZE))
        assertEquals(MaskMode.NONE, ListeningModeController.effectiveMask(ListeningMode.VERIFY, MaskMode.NONE))
    }

    @Test
    fun `subtitle visibility follows three modes`() {
        assertFalse(ListeningModeController.subtitleVisible(ListeningMode.BLIND, true))
        assertFalse(ListeningModeController.subtitleVisible(ListeningMode.VERIFY, false))
        assertTrue(ListeningModeController.subtitleVisible(ListeningMode.VERIFY, true))
        assertTrue(ListeningModeController.subtitleVisible(ListeningMode.INTENSIVE, false))
    }

    @Test
    fun `switching subtitle mode never changes playback speed`() {
        listOf(1f, 0.75f, 1.25f, 2f).forEach { userSpeed ->
            ListeningMode.entries.forEach { mode ->
                assertEquals(userSpeed, ListeningModeController.speedFor(mode, userSpeed))
            }
        }
    }
}
