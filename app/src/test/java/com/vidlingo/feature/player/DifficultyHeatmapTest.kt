package com.vidlingo.feature.player

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class DifficultyHeatmapTest {
    @Test
    fun `difficulty score maps to green yellow red thresholds`() {
        assertEquals(Color(0xFF43A047), heatmapColor(0f))
        assertEquals(Color(0xFF43A047), heatmapColor(0.32f))
        assertEquals(Color(0xFFFB8C00), heatmapColor(0.33f))
        assertEquals(Color(0xFFFB8C00), heatmapColor(0.65f))
        assertEquals(Color(0xFFE53935), heatmapColor(0.66f))
        assertEquals(Color(0xFFE53935), heatmapColor(1f))
    }
}
