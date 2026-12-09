package com.vidlingo.feature.hardsubtitle

import com.vidlingo.core.model.NormalizedBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrCropPolicyTest {
    @Test
    fun `crop expands beyond user box to catch second subtitle line`() {
        val expanded = OcrCropPolicy.expand(NormalizedBox(0.2f, 0.7f, 0.6f, 0.1f))

        assertTrue(expanded.x < 0.2f)
        assertTrue(expanded.y < 0.7f)
        assertTrue(expanded.x + expanded.w > 0.8f)
        assertTrue(expanded.y + expanded.h > 0.8f)
    }

    @Test
    fun `narrow box expands to full subtitle band`() {
        val expanded = OcrCropPolicy.expand(NormalizedBox(0.4f, 0.75f, 0.15f, 0.05f))

        assertEquals(OcrCropPolicy.MIN_COVERAGE_W, expanded.w, 0.0001f)
        assertTrue(expanded.x < 0.4f)
        assertTrue(expanded.x + expanded.w > 0.55f)
        assertEquals(OcrCropPolicy.MIN_COVERAGE_H, expanded.h, 0.0001f)
    }

    @Test
    fun `crop stays inside full frame`() {
        val expanded = OcrCropPolicy.expand(NormalizedBox(0f, 0.9f, 1f, 0.1f))

        assertEquals(0f, expanded.x, 0.0001f)
        assertEquals(1f, expanded.x + expanded.w, 0.0001f)
        assertEquals(1f, expanded.y + expanded.h, 0.0001f)
    }
}
