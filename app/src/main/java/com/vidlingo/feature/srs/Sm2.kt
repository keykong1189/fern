package com.vidlingo.feature.srs

import com.vidlingo.core.database.CardState
import com.vidlingo.core.database.Rating
import com.vidlingo.core.database.ReviewCard
import kotlin.math.roundToInt

/** 基础 SM-2：Phase 3 可替换为 FSRS，接口保持不变。 */
object Sm2 {
    const val DAY_MS = 86_400_000L
    val MIN_EASE_FACTOR = 1.3f

    fun quality(rating: Rating): Int = when (rating) {
        Rating.AGAIN -> 0
        Rating.HARD -> 3
        Rating.GOOD -> 4
        Rating.EASY -> 5
    }

    fun schedule(card: ReviewCard, rating: Rating, nowMs: Long): ReviewCard {
        val q = quality(rating)
        val ef = (card.easeFactor + (0.1f - (5 - q) * (0.08f + (5 - q) * 0.02f)))
            .coerceAtLeast(MIN_EASE_FACTOR)
        if (q < 3) {
            return card.copy(
                easeFactor = ef,
                interval = 1,
                repetitions = 0,
                lapses = card.lapses + 1,
                state = CardState.LEARNING,
                dueAt = nowMs + DAY_MS,
            )
        }
        val repetitions = card.repetitions + 1
        val interval = when (repetitions) {
            1 -> 1
            2 -> 6
            else -> (card.interval * ef).roundToInt().coerceAtLeast(1)
        }
        return card.copy(
            easeFactor = ef,
            interval = interval,
            repetitions = repetitions,
            state = CardState.REVIEW,
            dueAt = nowMs + interval * DAY_MS,
        )
    }
}
