package com.vidlingo.feature.vocabulary

import com.vidlingo.core.database.CardState

/** 取自最近一次成功句子分析的词条， IPA 旧缓存可能为空。 */
data class WordDefinition(
    val word: String,
    val meaning: String,
    val ipa: String,
    val pos: String,
    val createdAt: Long,
)

/** 生词列表行：跨集统计 + 释义 + 最后出现位置 + 该词最优 SRS 卡状态。 */
data class VocabularyWordItem(
    val word: String,
    val meaning: String = "",
    val ipa: String = "",
    val pos: String = "",
    val mediaCount: Int,
    val totalCount: Int,
    val touchedAt: Long,
    val lastStartMs: Long,
    val lastMediaItemId: String,
    val lastMediaName: String,
    val dueAt: Long? = null,
    val stability: Double = 0.0,
    val reps: Int = 0,
) {
    val hasCard: Boolean get() = dueAt != null
}

/** 单词详情中的一次出现：句子 + 可播放的词级片段。 */
data class WordOccurrence(
    val mediaItemId: String,
    val mediaName: String,
    val en: String,
    val zh: String,
    val cueStartMs: Long,
    val clipStartMs: Long,
    val clipEndMs: Long,
)

data class SrsStateUi(
    val dueAt: Long? = null,
    val stability: Double = 0.0,
    val reps: Int = 0,
    val state: CardState? = null,
) {
    val hasCard: Boolean get() = dueAt != null
}

data class WordDetailUi(
    val word: String,
    val meaning: String = "",
    val ipa: String = "",
    val mediaCount: Int,
    val totalCount: Int,
    val occurrences: List<WordOccurrence>,
    val srs: SrsStateUi,
)

/** 听力盲区聚合行。 */
data class BlindSpotTypeUi(
    val type: String,
    val label: String,
    val totalCount: Int,
    val percent: Float,
    val topExample: String,
)

/** 点击类型后的具体错误记录；mediaItemId 为空表示旧数据不可回放。 */
data class BlindSpotRecordUi(
    val id: String,
    val confusionType: String,
    val wrong: String,
    val correct: String,
    val count: Int,
    val context: String,
    val mediaItemId: String,
    val clipStartMs: Long,
    val clipEndMs: Long,
    val mediaName: String,
) {
    val canReplay: Boolean get() = mediaItemId.isNotBlank() && clipEndMs > clipStartMs
}
