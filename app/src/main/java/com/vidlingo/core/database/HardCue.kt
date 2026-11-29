package com.vidlingo.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** 硬字幕 OCR 结果：bbox 为整帧归一化坐标，播放时经 projectBox 映射到带黑边的显示区域。 */
@Entity(
    tableName = "hard_cue",
    indices = [
        Index(name = "idx_hard_cue_media", value = ["mediaItemId"]),
        Index(name = "idx_hard_cue_media_time", value = ["mediaItemId", "startMs"]),
    ],
)
data class HardCue(
    @PrimaryKey val id: String,
    val mediaItemId: String,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val bboxX: Float,
    val bboxY: Float,
    val bboxW: Float,
    val bboxH: Float,
)
