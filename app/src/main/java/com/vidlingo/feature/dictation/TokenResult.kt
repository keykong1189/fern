package com.vidlingo.feature.dictation

enum class TokenStatus { CORRECT, SPELLING, PHONETIC, MISSING, EXTRA, WRONG }

data class TokenResult(
    val expected: String,
    val actual: String?,
    val status: TokenStatus,
    val note: String = "",
    val ipa: String = "",
)
