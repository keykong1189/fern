package com.vidlingo.core.mastery

import com.vidlingo.core.database.CardState
import com.vidlingo.core.database.ReviewCard

/**
 * 「已掌握」显式判据（不复用挖空打分的 gap 先验）：
 *   有 SRS 卡且 state == REVIEW && reps >= 3 && stability >= 7 天
 * 无卡但属 CEFR_BASIC / HIGH_FREQUENCY 的词归为「认识（未复习）」，不算未掌握。
 */
object MasteryPolicy {
    const val MIN_REPS = 3
    const val MIN_STABILITY_DAYS = 7f

    fun isMastered(card: ReviewCard?): Boolean = card != null &&
        card.state == CardState.REVIEW &&
        card.reps >= MIN_REPS &&
        card.stability >= MIN_STABILITY_DAYS

    fun isKnownWithoutReview(word: String): Boolean {
        val w = word.lowercase().trim()
        return w in WordLists.CEFR_BASIC || w in WordLists.HIGH_FREQUENCY
    }
}
