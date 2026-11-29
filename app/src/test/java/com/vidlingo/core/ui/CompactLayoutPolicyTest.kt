package com.vidlingo.core.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v3.5.2：锁定"视觉紧凑 + 热区达标"的不变量，防止再次全局放大回退。 */
class CompactLayoutPolicyTest {
    @Test
    fun `hit target stays at 48dp`() {
        assertTrue(CompactLayoutPolicy.HitTargetDp == 48)
        assertTrue(UxAccessibilityPolicy.isTouchTargetCompliant(
            CompactLayoutPolicy.HitTargetDp,
            CompactLayoutPolicy.HitTargetDp,
        ))
    }

    @Test
    fun `all visual baselines are smaller than hit target`() {
        val visuals = listOf(
            CompactLayoutPolicy.BottomNavIconDp,
            CompactLayoutPolicy.DeckIconDp,
            CompactLayoutPolicy.DeckToolIconDp,
            CompactLayoutPolicy.CategoryChipIconDp,
        )
        assertTrue(visuals.all(CompactLayoutPolicy::visualFitsHit))
        assertFalse(CompactLayoutPolicy.visualFitsHit(48))
        assertFalse(CompactLayoutPolicy.visualFitsHit(52))
    }

    @Test
    fun `bottom bar text stays at 10sp`() {
        assertTrue(CompactLayoutPolicy.BottomNavTextSp == 10)
        assertTrue(CompactLayoutPolicy.CategoryChipTextSp <= 12)
        assertTrue(CompactLayoutPolicy.CategoryChipPadVerticalDp <= 6)
    }
}
