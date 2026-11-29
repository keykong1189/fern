package com.vidlingo.core.mastery

import com.vidlingo.core.database.CardState
import com.vidlingo.core.database.CardType
import com.vidlingo.core.database.ReviewCard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MasteryPolicyTest {

    private fun card(reps: Int, stability: Double, state: CardState = CardState.REVIEW) = ReviewCard(
        id = "word:m:$reps", type = CardType.WORD, front = "w", back = "",
        mediaItemId = "m", clipStartMs = 0L, clipEndMs = 1000L, contextSentence = "",
        repetitions = reps, reps = reps, stability = stability, state = state, dueAt = 0L,
    )

    @Test
    fun `mastered requires review state reps at least 3 and stability at least 7 days`() {
        assertTrue(MasteryPolicy.isMastered(card(3, 7.0)))
        assertTrue(MasteryPolicy.isMastered(card(5, 30.0)))
        assertFalse(MasteryPolicy.isMastered(card(3, 6.9)))
        assertFalse(MasteryPolicy.isMastered(card(2, 30.0)))
        assertFalse(MasteryPolicy.isMastered(card(5, 30.0, CardState.LEARNING)))
        assertFalse(MasteryPolicy.isMastered(null))
    }

    @Test
    fun `basic words are known without SRS but require review does not use gap`() {
        assertTrue(MasteryPolicy.isKnownWithoutReview("hello"))
        assertTrue(MasteryPolicy.isKnownWithoutReview("the"))
        assertFalse(MasteryPolicy.isKnownWithoutReview("astronomer"))
        assertFalse(MasteryPolicy.isKnownWithoutReview("government"))
    }
}
