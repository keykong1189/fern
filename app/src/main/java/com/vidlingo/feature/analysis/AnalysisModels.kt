package com.vidlingo.feature.analysis

data class WordInfo(
    val word: String,
    val pos: String,
    val meaning: String,
    val example: String,
    /** 音标；旧缓存没有该字段时为空串。 */
    val ipa: String = "",
)

data class PhraseInfo(val phrase: String, val meaning: String, val note: String)

data class GrammarInfo(val point: String, val explain: String)

data class Pronunciation(val liaison: String, val stress: String)

data class AnalysisResult(
    val translation: String,
    val level: String,
    val words: List<WordInfo>,
    val phrases: List<PhraseInfo>,
    val grammar: List<GrammarInfo>,
    val pron: Pronunciation,
    val note: String,
)

data class Occurrence(
    val mediaItemId: String,
    val startMs: Long,
    val endMs: Long,
    val en: String,
    val zh: String,
)

data class WordLookup(
    val word: String,
    val meaning: String,
    val pos: String,
    val example: String,
    val otherOccurrences: List<Occurrence>,
)

sealed interface AnalysisOutcome {
    data class CacheHit(val result: AnalysisResult) : AnalysisOutcome
    data class NetworkHit(val result: AnalysisResult) : AnalysisOutcome
    data object Offline : AnalysisOutcome
    /** v2.5：离线/无 Key 时的本地 CEFR 基础释义，UI 需标注「离线基础模式」。 */
    data class LocalFallback(val result: AnalysisResult) : AnalysisOutcome
    data class Failed(val reason: String, val retryable: Boolean, val raw: String) : AnalysisOutcome
}
