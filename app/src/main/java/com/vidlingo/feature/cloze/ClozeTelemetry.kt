package com.vidlingo.feature.cloze

/**
 * In-memory, process-local record of which blanks were offered and which were
 * revealed. Never leaves the device; debug build exports it to crash-logs for
 * offline weight calibration.
 */
object ClozeTelemetry {
    private const val MAX_ITEMS = 500
    private val lock = Any()
    private val items = mutableListOf<ClozeObservation>()

    fun record(
        word: String,
        difficulty: Float,
        userGap: Float,
        posWeight: Float,
        predictability: Float,
    ) = synchronized(lock) {
        items += ClozeObservation(
            word = word.lowercase(),
            difficulty = difficulty,
            userGap = userGap,
            posWeight = posWeight,
            predictability = predictability,
            revealed = false,
        )
        if (items.size > MAX_ITEMS) items.removeAt(0)
    }

    /** Reveal is the only implicit failure signal available in the current UI. */
    fun markRevealed(word: String) = synchronized(lock) {
        val index = items.indexOfLast { it.word == word.lowercase() && !it.revealed }
        if (index >= 0) items[index] = items[index].copy(revealed = true)
    }

    fun snapshot(): List<ClozeObservation> = synchronized(lock) { items.toList() }

    fun clear() = synchronized(lock) { items.clear() }
}

/** One scored blank candidate plus its implicit outcome. */
data class ClozeObservation(
    val word: String,
    val difficulty: Float,
    val userGap: Float,
    val posWeight: Float,
    val predictability: Float,
    val revealed: Boolean,
) {
    fun toCsvLine(): String = listOf(
        word, difficulty, userGap, posWeight, predictability, if (revealed) "1" else "0",
    ).joinToString(",")

    companion object {
        fun fromCsv(line: String): ClozeObservation? {
            val parts = line.split(',')
            if (parts.size != 6) return null
            val values = parts.subList(1, 6).map { it.toFloatOrNull() ?: return null }
            return ClozeObservation(
                word = parts[0],
                difficulty = values[0],
                userGap = values[1],
                posWeight = values[2],
                predictability = values[3],
                revealed = values[4] != 0f,
            )
        }
    }
}
