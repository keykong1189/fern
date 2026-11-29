package com.vidlingo.feature.vocabulary

import com.vidlingo.core.database.WordEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class WordAggregatorTest {
    @Test
    fun `same word across media merges count and picks latest occurrence`() {
        val entries = listOf(
            WordEntry(
                word = "think", mediaItemId = "m1", count = 3, tokenizerVersion = 1,
                firstStartMs = 1_000L, lastStartMs = 2_000L, touchedAt = 100L,
            ),
            WordEntry(
                word = "think", mediaItemId = "m2", count = 4, tokenizerVersion = 1,
                firstStartMs = 5_000L, lastStartMs = 7_000L, touchedAt = 200L,
            ),
            WordEntry(
                word = "other", mediaItemId = "m1", count = 99, tokenizerVersion = 1,
                firstStartMs = 0L, lastStartMs = 100L, touchedAt = 300L,
            ),
        )

        val merged = WordAggregator.merge("think", entries.filter { it.word == "think" })

        assertEquals("think", merged.word)
        assertEquals(2, merged.mediaCount)
        assertEquals(7, merged.totalCount)
        assertEquals("m2", merged.lastMediaItemId)
        assertEquals(7_000L, merged.lastStartMs)
        assertEquals(200L, merged.touchedAt)
    }

    @Test
    fun `empty entries produce zero aggregate`() {
        val merged = WordAggregator.merge("missing", emptyList())
        assertEquals(0, merged.mediaCount)
        assertEquals(0, merged.totalCount)
        assertEquals("", merged.lastMediaItemId)
    }
}
