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

    /**
     * 删除已生成字幕时同步清掉该视频的 Work 历史：旧 SUCCEEDED 记录会让
     * AsrDialogActions 判成「查看字幕」，用户找不到重新生成的入口。
     * pruneWork 清理的是全部已完成 Work（本地工具，无保留价值）。
     */
    fun clearHistory(mediaId: String) {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork("${AsrSubtitleWorker.WORK_NAME_PREFIX}$mediaId")
        workManager.pruneWork()
    }
}
