package com.vidlingo.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "listening_blind_spots")
data class ListeningBlindSpot(
    @PrimaryKey val id: String,
    val confusionType: String,
    val wrong: String,
    val correct: String,
    val count: Int,
    val lastAt: Long,
    /** 最近一次错误所在视频；空串表示 v4 旧数据，无法回放。 */
    val mediaItemId: String = "",
    /** 最近一次错误对应的原句。 */
    val contextSentence: String = "",
    /** 词级片段边界，点击可重播原片。 */
    val clipStartMs: Long = 0L,
    val clipEndMs: Long = 0L,
)
