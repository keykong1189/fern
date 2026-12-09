package com.vidlingo.feature.asr

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.ForegroundInfo
import androidx.work.WorkManager

/** ASR 前台服务通知文案策略：纯逻辑，供 JVM 单测。 */
object AsrForegroundText {
    const val CHANNEL_ID = "asr_subtitle_progress"
    const val CHANNEL_NAME = "字幕生成进度"
    const val TITLE = "Fern 字幕生成"

    fun content(stage: String, percent: Int): String =
        if (stage.contains('%')) stage else "$stage · ${percent.coerceIn(0, 100)}%"
}

/** Android 14+ 前台服务类型：本地文件处理归 dataSync。 */
object AsrForegroundServiceTypePolicy {
    fun forApi(apiLevel: Int): Int =
        if (apiLevel >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
}

/** 长任务前台服务通知：Worker 内 setForeground() 使用。 */
object AsrForegroundNotification {
    const val NOTIFICATION_ID = 20261202

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(AsrForegroundText.CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            AsrForegroundText.CHANNEL_ID,
            AsrForegroundText.CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "本地语音识别生成字幕的进度"
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun build(context: Context, workerId: java.util.UUID, stage: String, percent: Int): Notification {
        ensureChannel(context)
        val cancel = WorkManager.getInstance(context).createCancelPendingIntent(workerId)
        return NotificationCompat.Builder(context, AsrForegroundText.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(AsrForegroundText.TITLE)
            .setContentText(AsrForegroundText.content(stage, percent))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(100, percent.coerceIn(0, 100), false)
            .addAction(android.R.drawable.ic_delete, "取消", cancel)
            .build()
    }

    fun foregroundInfo(
        context: Context,
        workerId: java.util.UUID,
        stage: String,
        percent: Int,
    ): ForegroundInfo = ForegroundInfo(
        NOTIFICATION_ID,
        build(context, workerId, stage, percent),
        AsrForegroundServiceTypePolicy.forApi(Build.VERSION.SDK_INT),
    )
}
