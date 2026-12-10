package com.vidlingo.core.ui.soft

import com.vidlingo.core.ui.WindowSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoftLayoutPolicyTest {
    @Test
    fun `compact uses bottom bar and two bento columns`() {
        assertEquals(SoftLayout.BOTTOM_BAR, SoftLayoutPolicy.forWindowSize(WindowSize.COMPACT))
        assertFalse(SoftLayoutPolicy.showRail(WindowSize.COMPACT))
        assertEquals(2, SoftLayoutPolicy.columns(WindowSize.COMPACT))
    }

    @Test
    fun `medium uses rail with two columns`() {
        assertEquals(SoftLayout.RAIL_SINGLE, SoftLayoutPolicy.forWindowSize(WindowSize.MEDIUM))
        assertTrue(SoftLayoutPolicy.showRail(WindowSize.MEDIUM))
        assertEquals(2, SoftLayoutPolicy.columns(WindowSize.MEDIUM))
    }

    @Test
    fun `expanded uses rail with three columns`() {
        assertEquals(SoftLayout.RAIL_TWO_COLUMN, SoftLayoutPolicy.forWindowSize(WindowSize.EXPANDED))
        assertTrue(SoftLayoutPolicy.showRail(WindowSize.EXPANDED))
        assertEquals(3, SoftLayoutPolicy.columns(WindowSize.EXPANDED))
    }
}
