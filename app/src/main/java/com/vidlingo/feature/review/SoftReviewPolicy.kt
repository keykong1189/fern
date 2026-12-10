package com.vidlingo.feature.review

import com.vidlingo.core.database.Rating

/** v3.9 复习页纯策略，供 JVM 单测。 */
object SoftReviewPolicy {
    /** 进度分母至少为 1，避免 0/0。 */
    fun progress(reviewedToday: Int, dueCount: Int): Float =
        reviewedToday.toFloat() / (dueCount + reviewedToday).coerceAtLeast(1)

    fun ratingLabel(rating: Rating): String =
        rating.name.lowercase().replaceFirstChar { it.uppercase() }

    fun finished(cardPresent: Boolean, dueCount: Int): Boolean = !cardPresent && dueCount == 0
}
