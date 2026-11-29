package com.vidlingo.core.database

import androidx.room.Entity
import androidx.room.Index

/**
 * 进度条难度热力图：每 30 秒一个桶，导入字幕后由 WorkManager 预计算。
 * 使用静态难度口径（CEFR/词频），不绑 SRS 掌握度。
 */
@Entity(
    tableName = "density_bucket",
    primaryKeys = ["mediaItemId", "bucketIndex"],
    indices = [Index(name = "idx_density_media", value = ["mediaItemId"])],
)
data class DensityBucket(
    val mediaItemId: String,
    val bucketIndex: Int,
    /** 0..1，越高越难（红），越低越易（绿） */
    val difficultyScore: Float,
    val wordCount: Int,
    val newWordCount: Int,
    val tokenizerVersion: Int,
)
