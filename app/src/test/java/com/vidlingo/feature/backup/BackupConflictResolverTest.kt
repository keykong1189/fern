package com.vidlingo.feature.backup

import com.vidlingo.core.database.CardState
import com.vidlingo.core.database.CardType
import com.vidlingo.core.database.ListeningBlindSpot
import com.vidlingo.core.database.MediaItem
import com.vidlingo.core.database.ReviewCard
import com.vidlingo.core.database.WordEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupConflictResolverTest {
    private fun card(id: String, lastReviewAt: Long, reps: Int) = ReviewCard(
        id = id,
        type = CardType.WORD,
        front = "think",
        back = "",
        mediaItemId = "m1",
        clipStartMs = 0L,
        clipEndMs = 1_000L,
        contextSentence = "I think so.",
        dueAt = lastReviewAt + 1_000L,
        state = CardState.REVIEW,
        stability = 4.0,
        difficulty = 5.0,
        reps = reps,
        lastReviewAt = lastReviewAt,
    )

    @Test
    fun `same card id keeps the one with newer lastReviewAt`() {
        val merged = BackupConflictResolver.mergeCards(
            local = listOf(card("c1", 100L, 1)),
            incoming = listOf(card("c1", 200L, 7)),
        )
        assertEquals(1, merged.size)
        assertEquals(200L, merged.single().lastReviewAt)
        assertEquals(7, merged.single().reps)
    }

    @Test
    fun `same card id with older lastReviewAt is skipped`() {
        val merged = BackupConflictResolver.mergeCards(
            local = listOf(card("c1", 200L, 7)),
            incoming = listOf(card("c1", 100L, 1)),
        )
        assertEquals(1, merged.size)
        assertEquals(200L, merged.single().lastReviewAt)
        assertEquals(7, merged.single().reps)
    }

    @Test
    fun `new card id is inserted directly`() {
        val merged = BackupConflictResolver.mergeCards(
            local = listOf(card("c1", 100L, 1)),
            incoming = listOf(card("c2", 50L, 2)),
        )
        assertEquals(2, merged.size)
        assertTrue(merged.any { it.id == "c2" && it.reps == 2 })
    }

    @Test
    fun `same media id keeps local but adopts newer playback position`() {
        val local = MediaItem(
            id = "m1", uri = "content://local/m1", displayName = "a.mp4",
            durationMs = 60_000L, lastPositionMs = 1_000L, importedAt = 100L,
        )
        val older = MediaBackup(
            id = "m1", uri = "content://backup/m1", displayName = "a.mp4",
            durationMs = 60_000L, lastPositionMs = 500L, importedAt = 100L,
        )
        val newer = older.copy(lastPositionMs = 9_000L)

        val unchanged = BackupConflictResolver.mergeMedia(listOf(local), listOf(older)).single()
        assertEquals("content://local/m1", unchanged.uri)
        assertEquals(1_000L, unchanged.lastPositionMs)

        val advanced = BackupConflictResolver.mergeMedia(listOf(local), listOf(newer)).single()
        assertEquals("content://local/m1", advanced.uri)
        assertEquals(9_000L, advanced.lastPositionMs)
    }

    @Test
    fun `word entry with newer tokenizer version overwrites old version`() {
        val old = WordEntry("think", "m1", 3, 1, 100L, 200L, 10L)
        val newer = old.copy(count = 8, tokenizerVersion = 2, lastStartMs = 900L, touchedAt = 20L)
        val stale = old.copy(count = 99, tokenizerVersion = 0)

        assertEquals(
            8,
            BackupConflictResolver.mergeWords(listOf(old), listOf(newer)).single().count,
        )
        assertEquals(
            3,
            BackupConflictResolver.mergeWords(listOf(old), listOf(stale)).single().count,
        )
    }

    @Test
    fun `blind spots restore from empty local data`() {
        val spot = ListeningBlindSpot(
            id = "TH_S:think", confusionType = "TH_S", wrong = "sink", correct = "think",
            count = 4, lastAt = 123L, mediaItemId = "m1",
            contextSentence = "I think so.", clipStartMs = 100L, clipEndMs = 900L,
        )
        assertEquals(spot, BackupConflictResolver.mergeBlindSpots(emptyList(), listOf(spot)).single())
    }
}
