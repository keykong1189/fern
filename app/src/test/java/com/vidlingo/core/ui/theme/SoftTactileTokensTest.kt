package com.vidlingo.core.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoftTactileTokensTest {
    @Test
    fun `canvas and card share exact color so relief comes only from shadow`() {
        assertEquals(SoftTactile.Canvas, SoftTactile.Card)
    }

    @Test
    fun `primary and secondary text meet AA contrast on canvas`() {
        assertTrue(SoftContrast.ratio(SoftTactile.TextPrimary, SoftTactile.Canvas) >= 4.5)
        assertTrue(SoftContrast.ratio(SoftTactile.TextSecondary, SoftTactile.Canvas) >= 4.5)
    }

    @Test
    fun `growth accent meets AA contrast on canvas`() {
        assertTrue(SoftContrast.ratio(SoftTactile.Growth, SoftTactile.Canvas) >= 4.5)
    }

    @Test
    fun `radius hierarchy is card greater than button`() {
        assertTrue(SoftTactile.RadiusCard.value > SoftTactile.RadiusButton.value)
        assertTrue(SoftTactile.RadiusButton.value > 0f)
    }

    @Test
    fun `pressed emboss inverts raised offsets`() {
        assertFalse(SoftTactile.Raised.inset)
        assertTrue(SoftTactile.Pressed.inset)
        assertTrue(SoftTactile.Pressed.darkOffset < SoftTactile.Raised.darkOffset)
        assertTrue(SoftTactile.Pressed.radius < SoftTactile.Raised.radius)
    }

    @Test
    fun `light palette shares canvas and card color`() {
        assertEquals(SoftTactile.Light.canvas, SoftTactile.Light.card)
        assertEquals(SoftTactile.Light, SoftTactile.forTheme(false))
        assertEquals(SoftTactile.Dark, SoftTactile.forTheme(true))
    }

    @Test
    fun `light palette text and accents meet AA contrast`() {
        val light = SoftTactile.Light
        assertTrue(SoftContrast.ratio(light.textPrimary, light.canvas) >= 4.5)
        assertTrue(SoftContrast.ratio(light.textSecondary, light.canvas) >= 4.5)
        assertTrue(SoftContrast.ratio(light.growth, light.canvas) >= 4.5)
        assertTrue(SoftContrast.ratio(light.bloom, light.canvas) >= 4.5)
    }
}
