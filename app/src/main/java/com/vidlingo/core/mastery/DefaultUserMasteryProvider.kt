package com.vidlingo.core.mastery

import javax.inject.Inject

/** 默认实现：CEFR 基础词/高频词视为学过，其余视为没学过。模块 7 落地后由 Hilt 绑定替换。 */
class DefaultUserMasteryProvider @Inject constructor() : UserMasteryProvider {
    override suspend fun gap(word: String): Float {
        val normalized = word.lowercase().trim()
        return if (normalized in WordLists.CEFR_BASIC || normalized in WordLists.HIGH_FREQUENCY) {
            GAP_SEEN_NO_SRS
        } else {
            GAP_UNSEEN
        }
    }
}
