package com.vidlingo.feature.srs

import com.vidlingo.core.database.CardState
import com.vidlingo.core.database.ReviewCardDao
import com.vidlingo.core.mastery.GAP_SEEN_NO_SRS
import com.vidlingo.core.mastery.GAP_UNSEEN
import com.vidlingo.core.mastery.UserMasteryProvider
import javax.inject.Inject
import javax.inject.Singleton

/** 模块 7 对 UserMasteryProvider 的实现：从 ReviewCard 的 SRS 状态估算掌握度。 */
@Singleton
class SrsUserMasteryProvider @Inject constructor(
    private val dao: ReviewCardDao,
) : UserMasteryProvider {
    override suspend fun gap(word: String): Float {
        val cards = dao.findByFront(word.lowercase())
        if (cards.isEmpty()) return GAP_UNSEEN
        val mastery = cards.map { card ->
            when (card.state) {
                CardState.NEW -> 0f
                CardState.LEARNING -> 0.3f
                // FSRS 的 reps 承接 SM-2 repetitions；迁移前老卡 reps 为 0 时回退旧字段。
                CardState.REVIEW -> (0.5f + (card.reps.takeIf { it > 0 } ?: card.repetitions) * 0.1f)
                    .coerceAtMost(1f)
            }
        }.maxOrNull() ?: 0f
        return (1f - mastery).coerceIn(0f, 1f).coerceAtLeast(GAP_SEEN_NO_SRS * 0.2f)
    }
}
