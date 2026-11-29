package com.vidlingo.feature.vocabulary

import com.vidlingo.core.database.CardState
import com.vidlingo.core.database.CardType
import com.vidlingo.core.database.ReviewCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SrsSummaryTest {
    private fun card(id: String, lastReviewAt: Long, reps: Int, dueAt: Long) = ReviewCard(
        id = id,
        type = CardType.WORD,
        front = "think",
        back = "",
        mediaItemId = "m1",
        clipStartMs = 0L,
        clipEndMs = 1_000L,
        contextSentence = "",
        dueAt = dueAt,
        state = CardState.REVIEW,
        lastReviewAt = lastReviewAt,
        reps = reps,
        stability = reps * 1.5,
    )

    @Test
    fun `pick uses last review then reps then due time as tie breakers`() {
        val cards = listOf(
            card("old", lastReviewAt = 100L, reps = 9, dueAt = 100L),
            card("tie-low-reps", lastReviewAt = 200L, reps = 2, dueAt = 300L),
            card("tie-high-reps", lastReviewAt = 200L, reps = 4, dueAt = 200L),
            card("tie-same-reps", lastReviewAt = 200L, reps = 4, dueAt = 400L),
        )
        assertEquals("tie-same-reps", SrsSummary.pick(cards)?.id)
    }

    @Test
    fun `pick returns null without card`() {
        assertNull(SrsSummary.pick(emptyList()))
    }
}
