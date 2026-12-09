package com.vidlingo.feature.backup

import com.vidlingo.core.database.AnalysisStatus
import com.vidlingo.core.database.CardState
import com.vidlingo.core.database.CardType
import com.vidlingo.core.database.ListeningBlindSpot
import com.vidlingo.core.database.ReviewCard
import com.vidlingo.core.database.SentenceAnalysis
import com.vidlingo.core.database.WordEntry
import org.json.JSONArray
import org.json.JSONObject

/** 纯 JSON 编解码；不依赖 Android framework，便于 JVM 单测。 */
object BackupJsonCodec {
    fun encode(payload: BackupPayload): String {
        val root = JSONObject()
        root.put("schemaVersion", BackupPayload.SCHEMA_VERSION)
        root.put("exportedAt", payload.exportedAt)

        root.put("media", JSONArray().apply {
            payload.media.forEach { item ->
                put(
                    JSONObject()
                        .put("id", item.id)
                        .put("uri", item.uri)
                        .put("displayName", item.displayName)
                        .put("durationMs", item.durationMs)
                        .put("lastPositionMs", item.lastPositionMs)
                        .put("importedAt", item.importedAt)
                        .put("width", item.width)
                        .put("height", item.height)
                        .put("subtitleTrackId", item.subtitleTrackId ?: JSONObject.NULL),
                )
            }
        })

        root.put("words", JSONArray().apply {
            payload.words.forEach { word ->
                put(
                    JSONObject()
                        .put("word", word.word)
                        .put("mediaItemId", word.mediaItemId)
                        .put("count", word.count)
                        .put("tokenizerVersion", word.tokenizerVersion)
                        .put("firstStartMs", word.firstStartMs)
                        .put("lastStartMs", word.lastStartMs)
                        .put("touchedAt", word.touchedAt),
                )
            }
        })

        root.put("cards", JSONArray().apply {
            payload.cards.forEach { card ->
                put(
                    JSONObject()
                        .put("id", card.id)
                        .put("type", card.type.name)
                        .put("front", card.front)
                        .put("back", card.back)
                        .put("mediaItemId", card.mediaItemId)
                        .put("clipStartMs", card.clipStartMs)
                        .put("clipEndMs", card.clipEndMs)
                        .put("contextSentence", card.contextSentence)
                        .put("easeFactor", card.easeFactor.toDouble())
                        .put("interval", card.interval)
                        .put("repetitions", card.repetitions)
                        .put("dueAt", card.dueAt)
                        .put("lapses", card.lapses)
                        .put("state", card.state.name)
                        .put("source", card.source)
                        .put("stability", card.stability)
                        .put("difficulty", card.difficulty)
                        .put("reps", card.reps)
                        .put("lastReviewAt", card.lastReviewAt),
                )
            }
        })

        root.put("blindSpots", JSONArray().apply {
            payload.blindSpots.forEach { spot ->
                put(
                    JSONObject()
                        .put("id", spot.id)
                        .put("confusionType", spot.confusionType)
                        .put("wrong", spot.wrong)
                        .put("correct", spot.correct)
                        .put("count", spot.count)
                        .put("lastAt", spot.lastAt)
                        .put("mediaItemId", spot.mediaItemId)
                        .put("contextSentence", spot.contextSentence)
                        .put("clipStartMs", spot.clipStartMs)
                        .put("clipEndMs", spot.clipEndMs),
                )
            }
        })

        root.put("analysis", JSONArray().apply {
            payload.analysis.forEach { item ->
                put(
                    JSONObject()
                        .put("sentenceHash", item.sentenceHash)
                        .put("sentence", item.sentence)
                        .put("json", item.json)
                        .put("createdAt", item.createdAt)
                        .put("status", item.status.name),
                )
            }
        })

        root.put(
            "settings",
            JSONObject()
                .put("cefrLevel", payload.settings.cefrLevel)
                .put("desiredRetention", payload.settings.desiredRetention.toDouble())
                .put("themeMode", payload.settings.themeMode),
        )
        root.put("notes", JSONArray().apply { payload.notes.forEach { put(it) } })
        root.put("cues", JSONArray().apply {
            payload.cues.forEach { cue ->
                put(
                    JSONObject()
                        .put("mediaItemId", cue.mediaItemId)
                        .put("startMs", cue.startMs)
                        .put("endMs", cue.endMs)
                        .put("en", cue.en)
                        .put("source", cue.source),
                )
            }
        })
        return root.toString()
    }

    fun decode(raw: String): BackupPayload {
        val root = JSONObject(raw)
        val version = root.optInt("schemaVersion", BackupPayload.SCHEMA_VERSION)
        require(version == BackupPayload.SCHEMA_VERSION) { "Unsupported backup schema: $version" }
        val settingsObject = root.optJSONObject("settings") ?: JSONObject()
        return BackupPayload(
            schemaVersion = version,
            exportedAt = root.optLong("exportedAt", 0L),
            media = readArray(root, "media") { item ->
                MediaBackup(
                    id = item.optString("id"),
                    uri = item.optString("uri"),
                    displayName = item.optString("displayName"),
                    durationMs = item.optLong("durationMs", 0L),
                    lastPositionMs = item.optLong("lastPositionMs", 0L),
                    importedAt = item.optLong("importedAt", 0L),
                    width = item.optInt("width", 0),
                    height = item.optInt("height", 0),
                    subtitleTrackId = if (item.isNull("subtitleTrackId")) null else item.optString("subtitleTrackId").ifBlank { null },
                )
            },
            words = readArray(root, "words") { item ->
                WordEntry(
                    word = item.optString("word"),
                    mediaItemId = item.optString("mediaItemId"),
                    count = item.optInt("count", 0),
                    tokenizerVersion = item.optInt("tokenizerVersion", 0),
                    firstStartMs = item.optLong("firstStartMs", 0L),
                    lastStartMs = item.optLong("lastStartMs", 0L),
                    touchedAt = item.optLong("touchedAt", 0L),
                )
            },
            cards = readArray(root, "cards") { item ->
                ReviewCard(
                    id = item.optString("id"),
                    type = enumOrDefault<CardType>(item.optString("type"), CardType.WORD),
                    front = item.optString("front"),
                    back = item.optString("back"),
                    mediaItemId = item.optString("mediaItemId"),
                    clipStartMs = item.optLong("clipStartMs", 0L),
                    clipEndMs = item.optLong("clipEndMs", 0L),
                    contextSentence = item.optString("contextSentence"),
                    easeFactor = item.optDouble("easeFactor", 2.5).toFloat(),
                    interval = item.optInt("interval", 0),
                    repetitions = item.optInt("repetitions", 0),
                    dueAt = item.optLong("dueAt", 0L),
                    lapses = item.optInt("lapses", 0),
                    state = enumOrDefault<CardState>(item.optString("state"), CardState.NEW),
                    source = item.optString("source"),
                    stability = item.optDouble("stability", 0.0),
                    difficulty = item.optDouble("difficulty", 0.0),
                    reps = item.optInt("reps", 0),
                    lastReviewAt = item.optLong("lastReviewAt", 0L),
                )
            },
            blindSpots = readArray(root, "blindSpots") { item ->
                ListeningBlindSpot(
                    id = item.optString("id"),
                    confusionType = item.optString("confusionType"),
                    wrong = item.optString("wrong"),
                    correct = item.optString("correct"),
                    count = item.optInt("count", 0),
                    lastAt = item.optLong("lastAt", 0L),
                    mediaItemId = item.optString("mediaItemId"),
                    contextSentence = item.optString("contextSentence"),
                    clipStartMs = item.optLong("clipStartMs", 0L),
                    clipEndMs = item.optLong("clipEndMs", 0L),
                )
            },
            analysis = readArray(root, "analysis") { item ->
                SentenceAnalysis(
                    sentenceHash = item.optString("sentenceHash"),
                    sentence = item.optString("sentence"),
                    json = item.optString("json"),
                    createdAt = item.optLong("createdAt", 0L),
                    status = enumOrDefault<AnalysisStatus>(item.optString("status"), AnalysisStatus.SUCCESS),
                )
            },
            settings = SettingsBackup(
                cefrLevel = settingsObject.optString("cefrLevel", "B1"),
                desiredRetention = settingsObject.optDouble("desiredRetention", 0.9).toFloat(),
                themeMode = settingsObject.optString("themeMode", "SYSTEM"),
            ),
            notes = (0 until (root.optJSONArray("notes")?.length() ?: 0)).mapNotNull { index ->
                root.getJSONArray("notes").optString(index).takeIf { it.isNotBlank() }
            },
            cues = readArray(root, "cues") { item ->
                CueBackup(
                    mediaItemId = item.optString("mediaItemId"),
                    startMs = item.optLong("startMs", 0L),
                    endMs = item.optLong("endMs", 0L),
                    en = item.optString("en"),
                    source = item.optString("source"),
                )
            },
        )
    }

    private fun <T> readArray(root: JSONObject, name: String, map: (JSONObject) -> T): List<T> =
        (0 until (root.optJSONArray(name)?.length() ?: 0)).mapNotNull { index ->
            runCatching { map(root.getJSONArray(name).getJSONObject(index)) }.getOrNull()
        }

    private inline fun <reified T : Enum<T>> enumOrDefault(value: String, fallback: T): T =
        runCatching { enumValueOf<T>(value) }.getOrDefault(fallback)
}
