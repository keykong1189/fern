package com.vidlingo.feature.review

import com.vidlingo.core.database.Rating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoftReviewPolicyTest {
    @Test
    fun `progress is zero when nothing reviewed`() {
        assertEquals(0f, SoftReviewPolicy.progress(0, 5), 0.0001f)
    }

    @Test
    fun `progress uses reviewed plus due as denominator`() {
        assertEquals(0.4f, SoftReviewPolicy.progress(2, 3), 0.0001f)
    }

    @Test
    fun `zero total does not divide by zero`() {
        assertEquals(0f, SoftReviewPolicy.progress(0, 0), 0.0001f)
    }

    @Test
    fun `rating labels are human readable`() {
        assertEquals("Again", SoftReviewPolicy.ratingLabel(Rating.AGAIN))
        assertEquals("Easy", SoftReviewPolicy.ratingLabel(Rating.EASY))
    }

    @Test
    fun `finished only when no card and no due`() {
        assertTrue(SoftReviewPolicy.finished(false, 0))
        assertFalse(SoftReviewPolicy.finished(false, 1))
        assertFalse(SoftReviewPolicy.finished(true, 0))
    }
}
