package com.vidlingo.feature.cloze

data class Slot(
    val text: String,
    val pos: String,
    val isPhrase: Boolean,
    val tokenIndex: Int,
    val tokenCount: Int = 1,
)

data class ClozeResult(
    val slots: List<Slot>,
    val blankIndices: List<Int>,
)

enum class ClozeMode { CONTENT, FUNCTION }
