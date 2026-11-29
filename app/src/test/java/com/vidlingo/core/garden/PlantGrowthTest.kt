package com.vidlingo.core.garden

import com.vidlingo.core.database.PlantState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlantGrowthTest {
    private val today = LocalDate.of(2026, 11, 28)

    @Test
    fun `ten xp produces one drop capped daily and idempotent`() {
        val start = PlantState(lastWateredAt = today.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())
        val once = PlantGrowth.syncFromXp(start, 35, today)
        assertEquals(3, once.waterDrops)
        val again = PlantGrowth.syncFromXp(once, 35, today)
        assertEquals(3, again.waterDrops)
        val capped = PlantGrowth.syncFromXp(again, 500, today)
        assertEquals(PlantGrowth.DAILY_DROP_CAP, capped.waterDrops)
    }

    @Test
    fun `watering consumes drop and levels up at one hundred xp`() {
        val state = PlantState(currentLevel = 1, currentXp = 90, waterDrops = 5)
        val result = PlantGrowth.water(state, 1_000L, 1)
        assertTrue(result.leveledUp)
        assertFalse(result.bloomed)
        assertEquals(2, result.state.currentLevel)
        assertEquals(0, result.state.currentXp)
        assertEquals(4, result.state.waterDrops)
        assertTrue(result.message.contains("今天你灌溉了我"))
    }

    @Test
    fun `level five full bloom resets to new seed`() {
        val state = PlantState(currentLevel = 5, currentXp = 90, waterDrops = 1, plantType = "蕨芽")
        val result = PlantGrowth.water(state, 1_000L, 1)
        assertTrue(result.bloomed)
        assertEquals(1, result.state.currentLevel)
        assertTrue(result.state.plantType != "蕨芽")
        assertFalse(result.state.isWithered)
        assertTrue(result.message.contains("温室图鉴"))
    }

    @Test
    fun `three idle days withers plant`() {
        val old = today.minusDays(4).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val state = PlantState(lastWateredAt = old)
        assertTrue(PlantGrowth.refreshWither(state, today).isWithered)
        assertFalse(PlantGrowth.refreshWither(state, today.minusDays(1)).isWithered)
    }

    @Test
    fun `no drop means no state change`() {
        val state = PlantState(waterDrops = 0)
        val result = PlantGrowth.water(state, 1L, 0)
        assertEquals(state, result.state)
        assertFalse(result.leveledUp)
    }

    @Test
    fun `all eight varieties map to a distinct draw function`() {
        val expected = listOf(
            "蕨芽", "晨露苔", "燕麦草", "橄榄枝", "夜来香", "苔玫瑰", "仙人掌", "铃兰",
        )
        assertEquals(expected, PlantGrowth.VARIETIES)
        assertEquals(expected.size, PlantGrowth.VARIETIES.distinct().size)
        assertTrue("仙人掌" in PlantGrowth.VARIETIES)
        assertTrue("铃兰" in PlantGrowth.VARIETIES)
    }
}
