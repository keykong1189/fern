package com.vidlingo.feature.asr

import android.app.DownloadManager
import android.content.Context
import android.database.Cursor
import android.net.Uri
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class AsrDownloadState(
    val model: AsrModel,
    val downloaded: Boolean,
    val running: Boolean,
    val progress: Int,
    /** v3.1：中文可读阶段，供 UI 直接显示，杜绝枚举名泄漏。 */
    val phaseLabel: String = "未下载",
    val errorReason: String? = null,
    val phase: AsrDownloadPhase = AsrDownloadPhase.IDLE,
)

@Singleton
class AsrModelManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val downloadManager: DownloadManager =
        context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    /** 每个模型上次「状态或进度发生变化」的时刻；用于连接/下载卡死超时。 */
    private val lastChangeAt = mutableMapOf<AsrModel, Long>()
    private val lastObserved = mutableMapOf<AsrModel, Pair<Int, Int>>() // progress to status
    private val activeDownloads = mutableMapOf<AsrModel, Long>() // model to downloadId

    fun modelsDir(): File {
        val dir = File(context.getExternalFilesDir(null), "asr_models")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun modelPath(model: AsrModel): File = File(modelsDir(), model.fileName)

    private fun internalModelPath(model: AsrModel): File = File(File(context.filesDir, "asr_models"), model.fileName)

    /**
     * DownloadManager 会先把目标文件创建出来再写入，单看文件存在会把「下载中」误报成「已下载」。
     * 必须结合任务状态：只有 SUCCESS（或没有下载任务时的预置文件）才算可用。
     */
    fun isDownloaded(model: AsrModel): Boolean {
        val status = when (downloadStatus(model)) {
            DownloadManager.STATUS_PENDING, DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PAUSED ->
                AsrDownloadStatus.ACTIVE
            DownloadManager.STATUS_SUCCESSFUL -> AsrDownloadStatus.SUCCESS
            DownloadManager.STATUS_FAILED -> AsrDownloadStatus.FAILED
            else -> AsrDownloadStatus.NONE
        }
        return AsrDownloadAvailability.isDownloaded(
            status = status,
            externalReady = modelPath(model).let { it.exists() && it.length() > 0L },
            internalReady = internalModelPath(model).let { it.exists() && it.length() > 0L },
        )
    }

    /** 下载走外部 files；自动化验收可把模型预置到内部 files，两者都能加载。 */
    fun resolveModelPath(model: AsrModel): File {
        val external = modelPath(model)
        if (isDownloaded(model) && external.exists() && external.length() > 0L) return external
        return internalModelPath(model)
    }

    private fun downloadStatus(model: AsrModel): Int? {
        val cursor = downloadManager.query(DownloadManager.Query()) ?: return null
        cursor.use { c ->
            val titleIndex = c.getColumnIndex(DownloadManager.COLUMN_TITLE)
            val statusIndex = c.getColumnIndex(DownloadManager.COLUMN_STATUS)
            if (titleIndex < 0 || statusIndex < 0) return null
            while (c.moveToNext()) {
                if (c.getString(titleIndex) != model.fileName) continue
                return c.getInt(statusIndex)
            }
        }
        return null
    }

    fun requestDownload(model: AsrModel): Long {
        // v3.1：重试前先移除卡死的旧任务，避免多个同名下载互相干扰。
        activeDownloads[model]?.let { runCatching { downloadManager.remove(it) } }
        val request = DownloadManager.Request(model.url.toUri())
            .setTitle(model.fileName)
            .setDescription("下载 ${model.label} 本地语音模型")
            .setDestinationUri(Uri.fromFile(modelPath(model)))
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        val id = downloadManager.enqueue(request)
        activeDownloads[model] = id
        val now = System.currentTimeMillis()
        lastChangeAt[model] = now
        lastObserved[model] = -1 to -1
        return id
    }

    fun observeDownloads(): Flow<List<AsrDownloadState>> = flow {
        while (true) {
            emit(AsrModel.entries.map(::queryState))
            delay(1_000L)
        }
    }

    private fun queryState(model: AsrModel): AsrDownloadState {
        val downloaded = isDownloaded(model)
        val cursor: Cursor? = downloadManager.query(DownloadManager.Query())
        var status: Int? = null
        var soFar = 0L
        var total = 0L
        var reason: String? = null
        cursor?.use { c ->
            val titleIndex = c.getColumnIndex(DownloadManager.COLUMN_TITLE)
            val statusIndex = c.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val soFarIndex = c.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val totalIndex = c.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            val reasonIndex = c.getColumnIndex(DownloadManager.COLUMN_REASON)
            while (c.moveToNext()) {
                if (titleIndex >= 0 && c.getString(titleIndex) != model.fileName) continue
                status = if (statusIndex >= 0) c.getInt(statusIndex) else null
                if (soFarIndex >= 0) soFar = c.getLong(soFarIndex)
                if (totalIndex >= 0) total = c.getLong(totalIndex)
                if (reasonIndex >= 0) reason = readableReason(c.getInt(reasonIndex))
            }
        }
        val now = System.currentTimeMillis()
        val snapshot = AsrDownloadPolicy.resolve(
            downloaded = downloaded,
            managerStatus = status,
            soFar = soFar,
            total = total,
            errorReason = reason,
            lastChangeAtMs = lastChangeAt[model] ?: now,
            nowMs = now,
            pendingStatus = DownloadManager.STATUS_PENDING,
            runningStatus = DownloadManager.STATUS_RUNNING,
            pausedStatus = DownloadManager.STATUS_PAUSED,
            successStatus = DownloadManager.STATUS_SUCCESSFUL,
            failedStatus = DownloadManager.STATUS_FAILED,
        )
        // 进度或状态变化即刷新时间戳；长时间不变交给策略判定超时。
        val observedKey = snapshot.progress to (status ?: -1)
        if (lastObserved[model] != observedKey) {
            lastObserved[model] = observedKey
            lastChangeAt[model] = now
        }
        return AsrDownloadState(
            model = model,
            downloaded = snapshot.phase == AsrDownloadPhase.SUCCESS,
            running = snapshot.phase in setOf(
                AsrDownloadPhase.CONNECTING, AsrDownloadPhase.DOWNLOADING, AsrDownloadPhase.PAUSED,
            ),
            progress = snapshot.progress,
            phase = snapshot.phase,
            phaseLabel = snapshot.phase.displayLabel(snapshot.errorReason),
            errorReason = snapshot.errorReason,
        )
    }

    private fun readableReason(code: Int): String? = when (code) {
        DownloadManager.ERROR_CANNOT_RESUME -> "无法续传"
        DownloadManager.ERROR_DEVICE_NOT_FOUND -> "存储不可用"
        DownloadManager.ERROR_FILE_ALREADY_EXISTS -> "文件已存在"
        DownloadManager.ERROR_FILE_ERROR -> "文件写入错误"
        DownloadManager.ERROR_HTTP_DATA_ERROR -> "网络数据错误"
        DownloadManager.ERROR_INSUFFICIENT_SPACE -> "存储空间不足"
        DownloadManager.ERROR_TOO_MANY_REDIRECTS -> "重定向过多"
        DownloadManager.ERROR_UNHANDLED_HTTP_CODE -> "服务器返回错误"
        DownloadManager.ERROR_UNKNOWN -> "未知网络错误"
        else -> if (code != 0) "网络错误 $code" else null
    }
}
