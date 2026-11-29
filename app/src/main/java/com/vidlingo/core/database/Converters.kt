package com.vidlingo.core.database

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun fromAnalysisStatus(value: AnalysisStatus): String = value.name

    @TypeConverter
    fun toAnalysisStatus(value: String): AnalysisStatus =
        runCatching { AnalysisStatus.valueOf(value) }.getOrDefault(AnalysisStatus.FAILED)

    @TypeConverter
    fun fromCardType(value: CardType): String = value.name

    @TypeConverter
    fun toCardType(value: String): CardType =
        runCatching { CardType.valueOf(value) }.getOrDefault(CardType.WORD)

    @TypeConverter
    fun fromCardState(value: CardState): String = value.name

    @TypeConverter
    fun toCardState(value: String): CardState =
        runCatching { CardState.valueOf(value) }.getOrDefault(CardState.NEW)
}
