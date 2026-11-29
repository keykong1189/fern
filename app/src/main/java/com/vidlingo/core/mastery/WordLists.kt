package com.vidlingo.core.mastery

/** 离线内置 CEFR 基础词与高频词，用于无 SRS 记录时的 userGap 估算。 */
object WordLists {
    val CEFR_BASIC = setOf(
        "hello", "world", "book", "house", "car", "water", "food", "friend", "family", "school",
        "teacher", "student", "work", "time", "day", "night", "year", "good", "bad", "happy",
        "sad", "big", "small", "new", "old", "learn", "study", "speak", "read", "write",
        "listen", "understand", "question", "answer", "problem", "story", "movie", "video",
        "love", "like", "want", "need", "make", "take", "give", "come", "go", "see", "know",
    )

    val HIGH_FREQUENCY = setOf(
        "the", "a", "an", "and", "or", "but", "if", "of", "to", "in", "on", "at", "for", "with",
        "is", "am", "are", "was", "were", "be", "been", "do", "does", "did", "have", "has", "had",
        "i", "you", "he", "she", "it", "we", "they", "this", "that", "these", "those", "not",
    )
}
