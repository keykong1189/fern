package com.vidlingo.feature.backup

import com.vidlingo.core.database.AnalysisStatus
import com.vidlingo.core.database.CardState
import com.vidlingo.core.database.CardType
import com.vidlingo.core.database.ListeningBlindSpot
import com.vidlingo.core.database.MediaItem
import com.vidlingo.core.database.ReviewCard
import com.vidlingo.core.database.SentenceAnalysis
import com.vidlingo.core.database.WordEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupJsonCodecTest {
    private fun samplePayload() = BackupPayload(
        exportedAt = 1_700_000_000_000L,
        media = listOf(
            MediaBackup("m1", "content://media/1", "a.mp4", 60_000L, 12_345L),
        ),
        words = listOf(WordEntry("think", "m1", 4, 1, 1_000L, 2_000L, 1_500L)),
        cards = listOf(
            ReviewCard(
                id = "word:m1:think", type = CardType.WORD, front = "think", back = "认为",
                mediaItemId = "m1", clipStartMs = 1_000L, clipEndMs = 2_000L,
                contextSentence = "I think so.", dueAt = 1_700_100_000_000L,
                stability = 8.5, difficulty = 4.2, reps = 3, lastReviewAt = 1_699_000_000_000L,
                state = CardState.REVIEW, source = "analysis",
            ),
        ),
        blindSpots = listOf(
            ListeningBlindSpot(
                id = "TH_S:think", confusionType = "TH_S", wrong = "sink", correct = "think",
                count = 2, lastAt = 1_699_000_000_000L, mediaItemId = "m1",
                contextSentence = "I think so.", clipStartMs = 1_000L, clipEndMs = 2_000L,
            ),
        ),
        analysis = listOf(
            SentenceAnalysis("hash", "I think so.", "{\"words\":[]}", 1_699_000_000_000L, AnalysisStatus.SUCCESS),
        ),
        settings = SettingsBackup("B2", 0.94f, "DARK"),
        notes = emptyList(),
    )

    @Test
    fun `round trip restores FSRS fields settings and counts`() {
        val decoded = BackupJsonCodec.decode(BackupJsonCodec.encode(samplePayload()))

        assertEquals(1, decoded.schemaVersion)
        assertEquals(1_700_000_000_000L, decoded.exportedAt)
        assertEquals(12_345L, decoded.media.single().lastPositionMs)
        assertEquals(1, decoded.words.single().tokenizerVersion)
        assertEquals(3, decoded.cards.single().reps)
        assertEquals(8.5, decoded.cards.single().stability, 1e-9)
        assertEquals(CardState.REVIEW, decoded.cards.single().state)
        assertEquals(2, decoded.blindSpots.single().count)
        assertEquals(AnalysisStatus.SUCCESS, decoded.analysis.single().status)
        assertEquals("B2", decoded.settings.cefrLevel)
        assertEquals(0.94f, decoded.settings.desiredRetention, 1e-6f)
        assertEquals("DARK", decoded.settings.themeMode)
    }

    @Test
    fun `backup never contains API key fields or secret values`() {
        val json = BackupJsonCodec.encode(samplePayload())
        assertFalse(json.contains("apiKey", ignoreCase = true))
        assertFalse(json.contains("api_key", ignoreCase = true))
        assertFalse(json.contains("skTEST"))
    }

    @Test
    fun `empty analysis list produces empty cache after decode`() {
        val payload = samplePayload().copy(analysis = emptyList())
        assertTrue(BackupJsonCodec.decode(BackupJsonCodec.encode(payload)).analysis.isEmpty())
    }
}
