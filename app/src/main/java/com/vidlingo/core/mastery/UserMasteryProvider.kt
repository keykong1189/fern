package com.vidlingo.core.mastery

/** 返回 1 - mastery，范围 0..1；数值越大越该优先挖空。 */
interface UserMasteryProvider {
    suspend fun gap(word: String): Float
}

const val GAP_UNSEEN = 0.8f // 没学过，经验值
const val GAP_SEEN_NO_SRS = 0.5f // 学过但无 SRS 记录，经验值，Phase 3 校准
