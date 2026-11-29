package com.vidlingo.core.sync

import com.vidlingo.core.database.CardType
import com.vidlingo.core.database.Folder
import com.vidlingo.core.database.ReviewCard
import com.vidlingo.core.database.WordEntry
import com.vidlingo.core.storage.XpState
import org.junit.Assert.assertEquals
import org.junit.Test

class SyncMergerTest {
    private fun card(id: String, lastReviewAt: Long, front: String) = ReviewCard(
        id = id, type = CardType.WORD, front = front, back = front,
        mediaItemId = "m", clipStartMs = 0, clipEndMs = 1000,
        contextSentence = "", dueAt = 0, lastReviewAt = lastReviewAt,
    )

    @Test
    fun `conflict 1 card keeps newer lastReviewAt`() {
        val local = SyncPayload(cards = listOf(card("c1", 100L, "local")))
        val remote = SyncPayload(cards = listOf(card("c1", 200L, "remote")))
        val merged = SyncMerger.merge(local, remote)
        assertEquals(1, merged.cards.size)
        assertEquals("remote", merged.cards.single().front)
    }

    @Test
    fun `conflict 2 word keeps newer touchedAt and same-time keeps local`() {
        val older = WordEntry("world", "m1", 3, 1, touchedAt = 100L)
        val newer = WordEntry("world", "m1", 5, 1, touchedAt = 200L)
        val merged = SyncMerger.merge(
            SyncPayload(words = listOf(older)),
            SyncPayload(words = listOf(newer)),
        )
        assertEquals(5, merged.words.single().count)

        val sameTimeLocal = WordEntry("world", "m1", 7, 1, touchedAt = 200L)
        val tie = SyncMerger.merge(
            SyncPayload(words = listOf(sameTimeLocal)),
            SyncPayload(words = listOf(newer)),
        )
        assertEquals(7, tie.words.single().count)
    }

    @Test
    fun `conflict 3 xp and folders keep newer dates`() {
        val local = SyncPayload(
            folders = listOf(Folder("f1", "local", 100L)),
            xp = XpState(5, 2, "2026-11-25"),
            updatedAt = 100L,
        )
        val remote = SyncPayload(
            folders = listOf(Folder("f1", "remote", 200L)),
            xp = XpState(12, 5, "2026-11-27"),
            updatedAt = 300L,
        )
        val merged = SyncMerger.merge(local, remote)
        assertEquals("remote", merged.folders.single().name)
        assertEquals(12, merged.xp.todayXp)
        assertEquals(5, merged.xp.streakDays)
        assertEquals(300L, merged.updatedAt)
    }

    @Test
    fun `json round trip keeps all data`() {
        val payload = SyncPayload(
            cards = listOf(card("c1", 123L, "world")),
            words = listOf(WordEntry("world", "m", 2, 1, touchedAt = 9L)),
            xp = XpState(7, 3, "2026-11-27"),
        )
        val decoded = SyncJson.decode(SyncJson.encode(payload))
        assertEquals(payload.cards.single().id, decoded.cards.single().id)
        assertEquals(payload.words.single().count, decoded.words.single().count)
        assertEquals(payload.xp, decoded.xp)
    }
}
