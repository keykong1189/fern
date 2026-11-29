package com.vidlingo.feature.vocabulary

enum class WordSortMode(val label: String) {
    RECENT("最近添加"),
    DUE("到期复习"),
    ALPHABETICAL("字母序"),
    FREQUENCY("出现次数"),
}

/** 纯排序逻辑，便于 JVM 单测；到期排序把已到期的卡排在最前。 */
object WordSorter {
    fun sort(
        items: List<VocabularyWordItem>,
        mode: WordSortMode,
        nowMs: Long,
    ): List<VocabularyWordItem> = when (mode) {
        WordSortMode.RECENT -> items.sortedWith(
            compareByDescending<VocabularyWordItem> { it.touchedAt }.thenBy { it.word.lowercase() },
        )

        WordSortMode.DUE -> items.sortedWith(
            compareBy<VocabularyWordItem> { word ->
                when {
                    word.dueAt == null -> 2
                    word.dueAt!! <= nowMs -> 0
                    else -> 1
                }
            }
                .thenBy { it.dueAt ?: Long.MAX_VALUE }
                .thenBy { it.word.lowercase() },
        )

        WordSortMode.ALPHABETICAL -> items.sortedWith(compareBy<VocabularyWordItem> { it.word.lowercase() })

        WordSortMode.FREQUENCY -> items.sortedWith(
            compareByDescending<VocabularyWordItem> { it.totalCount }
                .thenByDescending { it.mediaCount }
                .thenBy { it.word.lowercase() },
        )
    }
}
