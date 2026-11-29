package com.vidlingo.core.ui

import androidx.compose.ui.graphics.Color
import com.vidlingo.core.ui.theme.VidDarkColorScheme
import com.vidlingo.core.ui.theme.VidLightColorScheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UxAccessibilityPolicyTest {
    @Test
    fun `touch target baseline is 48dp`() {
        assertTrue(UxAccessibilityPolicy.isTouchTargetCompliant(48, 48))
        assertTrue(UxAccessibilityPolicy.isTouchTargetCompliant(64, 48))
        assertFalse(UxAccessibilityPolicy.isTouchTargetCompliant(47, 48))
        assertFalse(UxAccessibilityPolicy.isTouchTargetCompliant(48, 46))
    }

    @Test
    fun `light theme small text meets AA contrast`() {
        val light = VidLightColorScheme
        assertTrue(
            UxAccessibilityPolicy.contrastRatio(light.primary, light.background) >=
                UxAccessibilityPolicy.MinTextContrastRatio,
        )
        assertTrue(
            UxAccessibilityPolicy.contrastRatio(light.error, light.background) >=
                UxAccessibilityPolicy.MinTextContrastRatio,
        )
        assertTrue(
            UxAccessibilityPolicy.contrastRatio(light.onSurfaceVariant, light.background) >=
                UxAccessibilityPolicy.MinTextContrastRatio,
        )
    }

    @Test
    fun `dark theme small text meets AA contrast`() {
        val dark = VidDarkColorScheme
        assertTrue(
            UxAccessibilityPolicy.contrastRatio(dark.primary, dark.surface) >=
                UxAccessibilityPolicy.MinTextContrastRatio,
        )
        assertTrue(
            UxAccessibilityPolicy.contrastRatio(dark.onSurfaceVariant, dark.surface) >=
                UxAccessibilityPolicy.MinTextContrastRatio,
        )
    }

    @Test
    fun `contrast ratio is symmetric and bounded`() {
        val ratio = UxAccessibilityPolicy.contrastRatio(Color.White, Color.Black)
        assertTrue(ratio > 20f)
        assertTrue(
            kotlin.math.abs(
                ratio - UxAccessibilityPolicy.contrastRatio(Color.Black, Color.White),
            ) < 0.001f,
        )
    }
}
