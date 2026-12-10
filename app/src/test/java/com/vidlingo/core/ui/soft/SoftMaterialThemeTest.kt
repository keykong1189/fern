package com.vidlingo.core.ui.soft

import com.vidlingo.core.ui.theme.SoftContrast
import com.vidlingo.core.ui.theme.SoftTactile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoftMaterialThemeTest {
    @Test
    fun `dark bridge maps background and primary from palette`() {
        val scheme = softColorScheme(SoftTactile.Dark, dark = true)
        assertEquals(SoftTactile.Dark.canvas, scheme.background)
        assertEquals(SoftTactile.Dark.growth, scheme.primary)
        assertEquals(SoftTactile.Dark.textPrimary, scheme.onBackground)
    }

    @Test
    fun `light bridge keeps AA text contrast`() {
        val scheme = softColorScheme(SoftTactile.Light, dark = false)
        assertEquals(SoftTactile.Light.canvas, scheme.background)
        assertTrue(SoftContrast.ratio(scheme.onSurface, scheme.surface) >= 4.5)
        assertTrue(SoftContrast.ratio(scheme.primary, scheme.surface) >= 4.5)
    }
}
