package com.vidlingo.feature.analysis

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * 100 句一批：每批一个 OneTimeWorkRequest，完成后入队下一批。
 * 已 SUCCESS 的句子由 AnalysisRepository.analyze() 缓存命中跳过，天然断点续跑。
 */
class AnalysisWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface AnalysisEntryPoint {
        fun analysisRepository(): AnalysisRepository
    }

    override suspend fun doWork(): Result {
        val repository = EntryPointAccessors.fromApplication(
            applicationContext,
            AnalysisEntryPoint::class.java,
        ).analysisRepository()

        val mediaId = inputData.getString(KEY_MEDIA_ID) ?: return Result.failure()
        val chunkIndex = inputData.getInt(KEY_CHUNK_INDEX, 0)
        val chunks = repository.cuesForMedia(mediaId).chunked(CHUNK_SIZE)
        val chunk = chunks.getOrNull(chunkIndex) ?: return Result.success()
        val sentences = chunk.map { it.en.ifBlank { it.raw } }

        repository.analyzeBatch(sentences) { done, total ->
            setProgressAsync(
                Data.Builder()
                    .putInt(PROGRESS, if (total == 0) 100 else done * 100 / total)
                    .putInt(DONE, done)
                    .putInt(TOTAL, total)
                    .putInt(CHUNK, chunkIndex + 1)
                    .putInt(CHUNKS, chunks.size)
                    .build(),
            )
        }

        if (chunkIndex + 1 >= chunks.size) {
            // 分析链最后一环后接词频/热度桶预计算（chain 到现有分析 worker 之后）
            val vocab = OneTimeWorkRequestBuilder<VocabularyWorker>()
                .setInputData(Data.Builder().putString(VocabularyWorker.KEY_MEDIA_ID, mediaId).build())
                .addTag(VocabularyWorker.tagFor(mediaId))
                .build()
            WorkManager.getInstance(applicationContext).enqueueUniqueWork(
                "vocab_$mediaId", ExistingWorkPolicy.REPLACE, vocab,
            )
        }

        if (chunkIndex + 1 < chunks.size) {
            val next = OneTimeWorkRequestBuilder<AnalysisWorker>()
                .setInputData(
                    Data.Builder()
                        .putString(KEY_MEDIA_ID, mediaId)
                        .putInt(KEY_CHUNK_INDEX, chunkIndex + 1)
                        .build(),
                )
                .addTag(tagFor(mediaId))
                .build()
            WorkManager.getInstance(applicationContext).enqueueUniqueWork(
                "analysis_${mediaId}_${chunkIndex + 1}",
                ExistingWorkPolicy.KEEP,
                next,
            )
        }
        return Result.success()
    }

    companion object {
        const val KEY_MEDIA_ID = "media_id"
        const val KEY_CHUNK_INDEX = "chunk_index"
        const val PROGRESS = "progress"
        const val DONE = "done"
        const val TOTAL = "total"
        const val CHUNK = "chunk"
        const val CHUNKS = "chunks"
        const val CHUNK_SIZE = 100

        fun tagFor(mediaId: String): String = "analysis_$mediaId"
    }
}
