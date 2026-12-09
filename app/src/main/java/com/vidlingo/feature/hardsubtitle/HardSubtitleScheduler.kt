package com.vidlingo.feature.hardsubtitle

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HardSubtitleScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun enqueue(mediaId: String, forceMmr: Boolean = true) {
        val request = OneTimeWorkRequestBuilder<HardSubtitleWorker>()
            .setInputData(
                Data.Builder()
                    .putString(HardSubtitleWorker.KEY_MEDIA_ID, mediaId)
                    .putInt(HardSubtitleWorker.KEY_CHUNK_INDEX, 0)
                    .putBoolean(HardSubtitleWorker.KEY_FORCE_MMR, forceMmr)
                    .build(),
            )
            .addTag(HardSubtitleWorker.tagFor(mediaId))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "${HardSubtitleWorker.WORK_NAME_PREFIX}${mediaId}_0",
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    /** 取消该媒体全部分块任务（离开页面 / 超时守护调用）。 */
    fun cancel(mediaId: String) {
        WorkManager.getInstance(context).cancelAllWorkByTag(HardSubtitleWorker.tagFor(mediaId))
    }
}
