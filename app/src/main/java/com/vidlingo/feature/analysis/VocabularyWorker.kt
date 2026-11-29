package com.vidlingo.feature.analysis

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.vidlingo.core.database.CueDao
import com.vidlingo.core.database.DensityBucket
import com.vidlingo.core.database.DensityBucketDao
import com.vidlingo.core.database.WordEntry
import com.vidlingo.core.database.WordEntryDao
import com.vidlingo.core.mastery.CefrLevel
import com.vidlingo.core.mastery.CefrLexicon
import com.vidlingo.core.mastery.WordLists
import com.vidlingo.core.text.EnglishTokenizer
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlin.math.roundToInt

/**
 * 导入字幕后计算：跨集词频 WordEntry + 每 30 秒难度桶 DensityBucket。
 * 静态难度口径（CEFR/词频），不绑 SRS 掌握度；规则变更靠 TOKENIZER_VERSION 重算。
 */
class VocabularyWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface VocabEntryPoint {
        fun cueDao(): CueDao
        fun wordEntryDao(): WordEntryDao
        fun densityBucketDao(): DensityBucketDao
        fun cefrLexicon(): CefrLexicon
    }

    override suspend fun doWork(): Result {
        val ep = EntryPointAccessors.fromApplication(applicationContext, VocabEntryPoint::class.java)
        val mediaId = inputData.getString(KEY_MEDIA_ID) ?: return Result.failure()
        val cues = ep.cueDao().getForMedia(mediaId)
        if (cues.isEmpty()) return Result.success()

        val version = EnglishTokenizer.TOKENIZER_VERSION
        val touchedAt = System.currentTimeMillis()
        val counts = LinkedHashMap<String, Int>()
        val firstStart = LinkedHashMap<String, Long>()
        val lastStart = LinkedHashMap<String, Long>()
        val buckets = LinkedHashMap<Int, MutableList<Float>>()

        for (cue in cues) {
            val tokens = EnglishTokenizer.tokenize(cue.en.ifBlank { cue.raw })
            for (token in tokens) {
                val normalized = EnglishTokenizer.normalize(token)
                val count = (counts[normalized] ?: 0) + 1
                counts[normalized] = count
                if (count == 1) firstStart[normalized] = cue.startMs
                // cues 按 startMs 升序，最后一次赋值即本集最后出现位置。
                lastStart[normalized] = cue.startMs
            }
            // 静态难度分：该句归一化词中 CEFR 等级 > B1 的比例
            val hard = tokens.count { token ->
                val level = ep.cefrLexicon().levelOf(token)
                (level?.rank ?: 0) > CefrLevel.B1.rank ||
                    token !in WordLists.CEFR_BASIC && token !in WordLists.HIGH_FREQUENCY && level == null
            }
            val score = if (tokens.isEmpty()) 0f else hard.toFloat() / tokens.size
            val index = (cue.startMs / BUCKET_MS).toInt()
            buckets.getOrPut(index) { mutableListOf() }.add(score)
        }

        val entries = counts.map { (word, count) ->
            WordEntry(
                word = word,
                mediaItemId = mediaId,
                count = count,
                tokenizerVersion = version,
                firstStartMs = firstStart[word] ?: 0L,
                lastStartMs = lastStart[word] ?: firstStart[word] ?: 0L,
                touchedAt = touchedAt,
            )
        }
        val density = buckets.map { (index, scores) ->
            DensityBucket(
                mediaItemId = mediaId,
                bucketIndex = index,
                difficultyScore = scores.average().toFloat().coerceIn(0f, 1f),
                wordCount = scores.size,
                newWordCount = scores.count { it >= 0.5f },
                tokenizerVersion = version,
            )
        }
        ep.wordEntryDao().deleteForMedia(mediaId)
        ep.wordEntryDao().insertAll(entries)
        ep.densityBucketDao().deleteForMedia(mediaId)
        ep.densityBucketDao().insertAll(density)
        return Result.success()
    }

    companion object {
        const val KEY_MEDIA_ID = "media_id"
        const val BUCKET_MS = 30_000L
        fun tagFor(mediaId: String): String = "vocab_$mediaId"
    }
}
