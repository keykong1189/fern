package com.vidlingo.core.storage

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class XpCalculatorTest {
    private val today = LocalDate.of(2026, 11, 27)

    @Test
    fun `same day accumulates xp and keeps streak`() {
        val next = XpCalculator.next(
            XpState(todayXp = 12, streakDays = 5, lastStudyDate = "2026-11-27"),
            4,
            today,
        )
        assertEquals(16, next.todayXp)
        assertEquals(5, next.streakDays)
        assertEquals("2026-11-27", next.lastStudyDate)
    }

    @Test
    fun `yesterday continues streak but resets today xp`() {
        val next = XpCalculator.next(
            XpState(todayXp = 18, streakDays = 4, lastStudyDate = "2026-11-26"),
            10,
            today,
        )
        assertEquals(10, next.todayXp)
        assertEquals(5, next.streakDays)
    }

    @Test
    fun `gap or first study restarts streak at one`() {
        val gap = XpCalculator.next(
            XpState(todayXp = 9, streakDays = 12, lastStudyDate = "2026-11-20"),
            6,
            today,
        )
        assertEquals(6, gap.todayXp)
        assertEquals(1, gap.streakDays)

        val first = XpCalculator.next(XpState(), 3, today)
        assertEquals(3, first.todayXp)
        assertEquals(1, first.streakDays)
    }

    @Test
    fun `malformed stored date is treated as a new streak`() {
        val next = XpCalculator.next(
            XpState(todayXp = 30, streakDays = 8, lastStudyDate = "not-a-date"),
            2,
            today,
        )
        assertEquals(2, next.todayXp)
        assertEquals(1, next.streakDays)
    }
}
