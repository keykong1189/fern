package com.vidlingo.core.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChipLayoutPolicyTest {
    private val levels = listOf("A1", "A2", "B1", "B2", "C1", "C2")

    @Test
    fun `selected chip with check icon fits narrow 320dp screen`() {
        assertTrue(ChipLayoutPolicy.fits(320f, levels))
    }

    @Test
    fun `selected chip fits 280dp screen`() {
        assertTrue(ChipLayoutPolicy.fits(280f, levels))
    }

    @Test
    fun `no label is truncated with clip policy width budget`() {
        levels.forEach { label ->
            assertTrue(label, ChipLayoutPolicy.minChipWidthDp(label) <= ChipLayoutPolicy.availableChipWidthDp(320f))
        }
    }

    @Test
    fun `too narrow screen is reported as not fitting`() {
        assertFalse(ChipLayoutPolicy.fits(200f, levels))
    }
}
