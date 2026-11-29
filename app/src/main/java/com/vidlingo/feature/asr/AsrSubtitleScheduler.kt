package com.vidlingo.feature.asr

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AsrSubtitleScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun enqueue(mediaId: String) {
        val request = OneTimeWorkRequestBuilder<AsrSubtitleWorker>()
            .setInputData(Data.Builder().putString(AsrSubtitleWorker.KEY_MEDIA_ID, mediaId).build())
            .addTag(AsrSubtitleWorker.tagFor(mediaId))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "${AsrSubtitleWorker.WORK_NAME_PREFIX}$mediaId",
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun cancel(mediaId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(
            "${AsrSubtitleWorker.WORK_NAME_PREFIX}$mediaId",
        )
    }
}
