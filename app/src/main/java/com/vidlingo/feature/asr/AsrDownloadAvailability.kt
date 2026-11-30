package com.vidlingo.feature.asr

enum class AsrDownloadStatus { NONE, ACTIVE, SUCCESS, FAILED }

/** 下载中的模型文件虽然已创建，但不能当作「已下载」。 */
object AsrDownloadAvailability {
    fun isDownloaded(
        status: AsrDownloadStatus,
        externalReady: Boolean,
        internalReady: Boolean,
    ): Boolean = when (status) {
        AsrDownloadStatus.ACTIVE, AsrDownloadStatus.FAILED -> false
        AsrDownloadStatus.SUCCESS -> externalReady
        AsrDownloadStatus.NONE -> externalReady || internalReady
    }
}
