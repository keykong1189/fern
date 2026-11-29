package com.vidlingo.feature.review

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewClipPolicyTest {
    @Test
    fun `valid clip uses video`() {
        assertFalse(ReviewClipPolicy.useAudioFallback("m1", "content://video", 1_000, 2_000))
    }

    @Test
    fun `missing media or uri falls back to audio`() {
        assertTrue(ReviewClipPolicy.useAudioFallback("", "content://video", 1_000, 2_000))
        assertTrue(ReviewClipPolicy.useAudioFallback("m1", "", 1_000, 2_000))
    }

    @Test
    fun `invalid clip range falls back to audio`() {
        assertTrue(ReviewClipPolicy.useAudioFallback("m1", "content://video", 2_000, 2_000))
        assertTrue(ReviewClipPolicy.useAudioFallback("m1", "content://video", 3_000, 1_000))
    }
}
