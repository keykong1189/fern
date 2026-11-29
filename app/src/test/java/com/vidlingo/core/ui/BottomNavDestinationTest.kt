package com.vidlingo.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class BottomNavDestinationTest {
    @Test
    fun `bottom nav contains four tabs in order`() {
        assertEquals(
            listOf("MEDIA", "REVIEW", "VOCABULARY", "SETTINGS"),
            BottomNavDestination.entries.map { it.name },
        )
    }
}
