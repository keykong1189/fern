package com.vidlingo.feature.vocabulary

import org.junit.Assert.assertEquals
import org.junit.Test

class WordSorterTest {
    private val now = 1_700_000_100_000L

    private fun item(
        word: String,
        touchedAt: Long = 0L,
        dueAt: Long? = null,
        totalCount: Int = 1,
        mediaCount: Int = 1,
    ) = VocabularyWordItem(
        word = word,
        mediaCount = mediaCount,
        totalCount = totalCount,
        touchedAt = touchedAt,
        lastStartMs = 0L,
        lastMediaItemId = "m1",
        lastMediaName = "a.mp4",
        dueAt = dueAt,
    )

    @Test
    fun `recent sort orders by touchedAt descending then word`() {
        val items = listOf(
            item("zebra", touchedAt = 200L),
            item("apple", touchedAt = 300L),
            item("pear", touchedAt = 300L),
            item("old", touchedAt = 100L),
        )
        assertEquals(
            listOf("apple", "pear", "zebra", "old"),
            WordSorter.sort(items, WordSortMode.RECENT, now).map { it.word },
        )
    }

    @Test
    fun `due sort puts overdue first then future then no card`() {
        val items = listOf(
            item("no-card"),
            item("future", dueAt = now + 5_000L),
            item("late", dueAt = now - 5_000L),
            item("soon", dueAt = now + 1_000L),
        )
        assertEquals(
            listOf("late", "soon", "future", "no-card"),
            WordSorter.sort(items, WordSortMode.DUE, now).map { it.word },
        )
    }

    @Test
    fun `alphabetical sort ignores case`() {
        val items = listOf(item("Zebra"), item("apple"), item("Pear"))
        assertEquals(
            listOf("apple", "Pear", "Zebra"),
            WordSorter.sort(items, WordSortMode.ALPHABETICAL, now).map { it.word },
        )
    }

    @Test
    fun `frequency sort uses total then media count then word`() {
        val items = listOf(
            item("apple", totalCount = 5, mediaCount = 2),
            item("zebra", totalCount = 5, mediaCount = 3),
            item("pear", totalCount = 9, mediaCount = 1),
            item("kiwi", totalCount = 5, mediaCount = 3),
        )
        assertEquals(
            listOf("pear", "kiwi", "zebra", "apple"),
            WordSorter.sort(items, WordSortMode.FREQUENCY, now).map { it.word },
        )
    }
}
