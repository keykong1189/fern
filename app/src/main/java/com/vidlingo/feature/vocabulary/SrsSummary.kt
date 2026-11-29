package com.vidlingo.feature.vocabulary

import com.vidlingo.core.database.ReviewCard

/** 同一个词可能来自多集；选复习进度最靠后的那张卡展示 SRS 状态。 */
object SrsSummary {
    fun pick(cards: List<ReviewCard>): ReviewCard? = cards.maxWithOrNull(
        compareBy<ReviewCard> { it.lastReviewAt }
            .thenBy { it.reps }
            .thenBy { it.dueAt },
    )
}
