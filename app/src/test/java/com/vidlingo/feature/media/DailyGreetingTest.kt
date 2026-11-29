package com.vidlingo.feature.media

import org.junit.Assert.assertTrue
import org.junit.Test

class DailyGreetingTest {
    @Test
    fun `greeting matches day parts`() {
        assertTrue(DailyGreeting.forHour(7).contains("早安"))
        assertTrue(DailyGreeting.forHour(12).contains("午安"))
        assertTrue(DailyGreeting.forHour(16).contains("下午好"))
        assertTrue(DailyGreeting.forHour(21).contains("晚安"))
        assertTrue(DailyGreeting.forHour(2).contains("夜深"))
    }
}
