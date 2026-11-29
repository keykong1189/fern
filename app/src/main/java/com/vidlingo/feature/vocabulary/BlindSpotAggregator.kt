package com.vidlingo.feature.vocabulary

import com.vidlingo.core.database.ListeningBlindSpot

/** 盲区按 confusionType 聚合；percent 是该类型占全部错误次数的比例。 */
data class BlindSpotAggregate(
    val type: String,
    val count: Int,
    val percent: Float,
    val topExample: String,
)

object BlindSpotAggregator {
    fun aggregate(spots: List<ListeningBlindSpot>): List<BlindSpotAggregate> {
        val total = spots.sumOf { it.count }
        if (total <= 0) return emptyList()
        return spots.groupBy { it.confusionType }
            .map { (type, rows) ->
                val count = rows.sumOf { it.count }
                val top = rows.maxByOrNull { it.count }
                BlindSpotAggregate(
                    type = type,
                    count = count,
                    percent = count.toFloat() / total.toFloat(),
                    topExample = if (top == null) "" else BlindSpotInsight.example(top.wrong, top.correct),
                )
            }
            .sortedByDescending { it.count }
    }
}
