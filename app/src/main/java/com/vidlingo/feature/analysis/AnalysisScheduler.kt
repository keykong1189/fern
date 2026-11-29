package com.vidlingo.feature.analysis

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AnalysisScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun enqueue(mediaItemId: String) {
        val request = OneTimeWorkRequestBuilder<AnalysisWorker>()
            .setInputData(
                Data.Builder()
                    .putString(AnalysisWorker.KEY_MEDIA_ID, mediaItemId)
                    .putInt(AnalysisWorker.KEY_CHUNK_INDEX, 0)
                    .build(),
            )
            .addTag(AnalysisWorker.tagFor(mediaItemId))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "analysis_${mediaItemId}_0",
            ExistingWorkPolicy.KEEP,
            request,
        )
    }
}
