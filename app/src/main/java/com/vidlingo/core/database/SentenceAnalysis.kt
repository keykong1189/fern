package com.vidlingo.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class AnalysisStatus { SUCCESS, PENDING, FAILED }

@Entity(tableName = "sentence_analysis")
data class SentenceAnalysis(
    @PrimaryKey val sentenceHash: String,
    val sentence: String,
    /** 成功时存结构化 JSON；失败时存原始返回，便于排查。 */
    val json: String,
    val createdAt: Long,
    val status: AnalysisStatus,
)
