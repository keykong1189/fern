package com.vidlingo.feature.srs

import com.vidlingo.core.database.CardState
import com.vidlingo.core.database.Rating
import com.vidlingo.core.database.ReviewCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Sm2Test {
    private val now = 1_700_000_000_000L
    private val newCard = ReviewCard(
        id = "w1", type = com.vidlingo.core.database.CardType.WORD,
        front = "world", back = "世界", mediaItemId = "m1",
        clipStartMs = 0, clipEndMs = 1000, contextSentence = "Hello world",
        dueAt = now,
    )

    @Test
    fun `quality mapping follows spec`() {
        assertEquals(0, Sm2.quality(Rating.AGAIN))
        assertEquals(3, Sm2.quality(Rating.HARD))
        assertEquals(4, Sm2.quality(Rating.GOOD))
        assertEquals(5, Sm2.quality(Rating.EASY))
    }

    @Test
    fun `good path uses 1 then 6 days`() {
        val first = Sm2.schedule(newCard, Rating.GOOD, now)
        assertEquals(1, first.interval)
        assertEquals(1, first.repetitions)
        assertEquals(now + Sm2.DAY_MS, first.dueAt)
        val second = Sm2.schedule(first, Rating.GOOD, now + Sm2.DAY_MS)
        assertEquals(6, second.interval)
        assertEquals(2, second.repetitions)
        assertEquals(CardState.REVIEW, second.state)
    }

    @Test
    fun `easy path grows interval by ease factor`() {
        val easy = Sm2.schedule(newCard, Rating.EASY, now)
        assertEquals(1, easy.interval)
        assertTrue(easy.easeFactor > newCard.easeFactor)
        val later = easy.copy(interval = 6, repetitions = 2)
        val next = Sm2.schedule(later, Rating.EASY, now)
        assertEquals((6 * next.easeFactor).toInt(), next.interval)
    }

    @Test
    fun `hard path keeps growing but slower than good`() {
        val hard = Sm2.schedule(newCard, Rating.HARD, now)
        val good = Sm2.schedule(newCard, Rating.GOOD, now)
        assertEquals(1, hard.interval)
        assertTrue(hard.easeFactor < good.easeFactor)
    }

    @Test
    fun `again resets repetitions and schedules one day`() {
        val learned = newCard.copy(interval = 6, repetitions = 2, easeFactor = 2.5f, state = CardState.REVIEW)
        val again = Sm2.schedule(learned, Rating.AGAIN, now)
        assertEquals(0, again.repetitions)
        assertEquals(1, again.interval)
        assertEquals(learned.lapses + 1, again.lapses)
        assertEquals(CardState.LEARNING, again.state)
        assertEquals(now + Sm2.DAY_MS, again.dueAt)
    }

    @Test
    fun `ease factor never drops below 1_3`() {
        val exhausted = newCard.copy(easeFactor = 1.35f)
        val result = Sm2.schedule(exhausted, Rating.AGAIN, now)
        assertEquals(Sm2.MIN_EASE_FACTOR, result.easeFactor)
    }
}
