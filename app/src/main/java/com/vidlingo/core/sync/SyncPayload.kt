package com.vidlingo.core.sync

import com.vidlingo.core.database.CardState
import com.vidlingo.core.database.CardType
import com.vidlingo.core.database.Folder
import com.vidlingo.core.database.ReviewCard
import com.vidlingo.core.database.Rating
import com.vidlingo.core.database.WordEntry
import com.vidlingo.core.storage.XpState
import org.json.JSONArray
import org.json.JSONObject

/** v1.6 跨端同步载荷：只含学习数据（SRS/生词/XP/分类），绝不含视频文件。 */
data class SyncPayload(
    val schema: Int = 1,
    val updatedAt: Long = 0L,
    val folders: List<Folder> = emptyList(),
    val cards: List<ReviewCard> = emptyList(),
    val words: List<WordEntry> = emptyList(),
    val xp: XpState = XpState(),
)

/** 纯函数合并：同 ID 保留较新一方；时间相同保留本地，避免云端抖动。 */
object SyncMerger {
    fun merge(local: SyncPayload, remote: SyncPayload): SyncPayload {
        val cards = (local.cards + remote.cards)
            .groupBy { it.id }
            .mapValues { (_, list) ->
                list.reduce { a, b -> if (b.lastReviewAt > a.lastReviewAt) b else a }
            }
            .values.toList()

        val words = (local.words + remote.words)
            .groupBy { it.word to it.mediaItemId }
            .mapValues { (_, list) ->
                list.reduce { a, b -> if (b.touchedAt > a.touchedAt) b else a }
            }
            .values.toList()

        val folders = (local.folders + remote.folders)
            .groupBy { it.id }
            .mapValues { (_, list) ->
                list.reduce { a, b -> if (b.createdAt > a.createdAt) b else a }
            }
            .values.toList()

        val xp = when {
            remote.xp.lastStudyDate == null -> local.xp
            local.xp.lastStudyDate == null -> remote.xp
            remote.xp.lastStudyDate > local.xp.lastStudyDate -> remote.xp
            remote.xp.lastStudyDate < local.xp.lastStudyDate -> local.xp
            else -> XpState(
                todayXp = maxOf(local.xp.todayXp, remote.xp.todayXp),
                streakDays = maxOf(local.xp.streakDays, remote.xp.streakDays),
                lastStudyDate = local.xp.lastStudyDate,
            )
        }

        return SyncPayload(
            schema = 1,
            updatedAt = maxOf(local.updatedAt, remote.updatedAt),
            folders = folders,
            cards = cards,
            words = words,
            xp = xp,
        )
    }
}

object SyncJson {
    fun encode(payload: SyncPayload): String = JSONObject().apply {
        put("schema", payload.schema)
        put("updatedAt", payload.updatedAt)
        put("folders", JSONArray().apply {
            payload.folders.forEach { f ->
                put(JSONObject().apply {
                    put("id", f.id); put("name", f.name); put("createdAt", f.createdAt)
                })
            }
        })
        put("cards", JSONArray().apply {
            payload.cards.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("type", c.type.name); put("front", c.front); put("back", c.back)
                    put("mediaItemId", c.mediaItemId); put("clipStartMs", c.clipStartMs); put("clipEndMs", c.clipEndMs)
                    put("contextSentence", c.contextSentence); put("easeFactor", c.easeFactor.toDouble())
                    put("interval", c.interval); put("repetitions", c.repetitions); put("dueAt", c.dueAt)
                    put("lapses", c.lapses); put("state", c.state.name); put("source", c.source)
                    put("stability", c.stability); put("difficulty", c.difficulty); put("reps", c.reps)
                    put("lastReviewAt", c.lastReviewAt)
                })
            }
        })
        put("words", JSONArray().apply {
            payload.words.forEach { w ->
                put(JSONObject().apply {
                    put("word", w.word); put("mediaItemId", w.mediaItemId); put("count", w.count)
                    put("tokenizerVersion", w.tokenizerVersion); put("firstStartMs", w.firstStartMs)
                    put("lastStartMs", w.lastStartMs); put("touchedAt", w.touchedAt)
                })
            }
        })
        put("xp", JSONObject().apply {
            put("todayXp", payload.xp.todayXp)
            put("streakDays", payload.xp.streakDays)
            put("lastStudyDate", payload.xp.lastStudyDate ?: JSONObject.NULL)
        })
    }.toString()

    fun decode(json: String): SyncPayload {
        val root = JSONObject(json)
        val xpObj = root.optJSONObject("xp")
        val last = xpObj?.opt("lastStudyDate")
        return SyncPayload(
            schema = root.optInt("schema", 1),
            updatedAt = root.optLong("updatedAt", 0L),
            folders = array(root.optJSONArray("folders")).map { o ->
                Folder(id = o.getString("id"), name = o.getString("name"), createdAt = o.optLong("createdAt", 0L))
            },
            cards = array(root.optJSONArray("cards")).map { o ->
                ReviewCard(
                    id = o.getString("id"),
                    type = runCatching { CardType.valueOf(o.getString("type")) }.getOrDefault(CardType.WORD),
                    front = o.getString("front"),
                    back = o.getString("back"),
                    mediaItemId = o.getString("mediaItemId"),
                    clipStartMs = o.optLong("clipStartMs", 0L),
                    clipEndMs = o.optLong("clipEndMs", 0L),
                    contextSentence = o.optString("contextSentence", ""),
                    easeFactor = o.optDouble("easeFactor", 2.5).toFloat(),
                    interval = o.optInt("interval", 0),
                    repetitions = o.optInt("repetitions", 0),
                    dueAt = o.optLong("dueAt", 0L),
                    lapses = o.optInt("lapses", 0),
                    state = runCatching { CardState.valueOf(o.getString("state")) }.getOrDefault(CardState.NEW),
                    source = o.optString("source", ""),
                    stability = o.optDouble("stability", 0.0),
                    difficulty = o.optDouble("difficulty", 0.0),
                    reps = o.optInt("reps", 0),
                    lastReviewAt = o.optLong("lastReviewAt", 0L),
                )
            },
            words = array(root.optJSONArray("words")).map { o ->
                WordEntry(
                    word = o.getString("word"),
                    mediaItemId = o.getString("mediaItemId"),
                    count = o.optInt("count", 0),
                    tokenizerVersion = o.optInt("tokenizerVersion", 1),
                    firstStartMs = o.optLong("firstStartMs", 0L),
                    lastStartMs = o.optLong("lastStartMs", 0L),
                    touchedAt = o.optLong("touchedAt", 0L),
                )
            },
            xp = XpState(
                todayXp = xpObj?.optInt("todayXp", 0) ?: 0,
                streakDays = xpObj?.optInt("streakDays", 0) ?: 0,
                lastStudyDate = if (last == null || last == JSONObject.NULL) null else last.toString(),
            ),
        )
    }

    private fun array(value: JSONArray?): List<JSONObject> =
        (0 until (value?.length() ?: 0)).map { value!!.getJSONObject(it) }
}
