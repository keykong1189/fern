package com.vidlingo.feature.media

import org.junit.Assert.assertEquals
import org.junit.Test

class SoftHomePolicyTest {
    @Test
    fun `two columns chunk videos and pad odd last row`() {
        val rows = SoftHomePolicy.rows(listOf(1, 2, 3), 2)
        assertEquals(2, rows.size)
        assertEquals(listOf(1, 2), rows[0])
        assertEquals(listOf(3), rows[1])
        assertEquals(1, SoftHomePolicy.missingInRow(rows[1].size, 2))
    }

    @Test
    fun `single column keeps all videos in one row`() {
        val rows = SoftHomePolicy.rows(listOf(1, 2, 3), 1)
        assertEquals(1, rows.size)
        assertEquals(listOf(1, 2, 3), rows[0])
        assertEquals(0, SoftHomePolicy.missingInRow(3, 1))
    }

    @Test
    fun `invalid column count falls back to one`() {
        assertEquals(listOf(listOf(1, 2)), SoftHomePolicy.rows(listOf(1, 2), 0))
    }

    @Test
    fun `empty list has no rows`() {
        assertEquals(emptyList<List<Int>>(), SoftHomePolicy.rows(emptyList<Int>(), 2))
    }

    @Test
    fun `goal remaining never goes negative`() {
        assertEquals(2, SoftHomePolicy.goalRemaining(3, 5))
        assertEquals(0, SoftHomePolicy.goalRemaining(6, 5))
    }

    @Test
    fun `video cards use one uniform height and radius`() {
        assertEquals(184, SoftHomePolicy.cardHeightDp())
        assertEquals(112, SoftHomePolicy.coverHeightDp())
        assertEquals(30, SoftHomePolicy.cardRadiusDp())
    }

    @Test
    fun `orientation labels describe imported video shape`() {
        assertEquals("16:9 横屏源", SoftHomePolicy.orientationLabel(true))
        assertEquals("9:16 竖屏源", SoftHomePolicy.orientationLabel(false))
    }
}
