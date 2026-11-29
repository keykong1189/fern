package com.vidlingo.core.media

import java.net.URI

/** v3.4.2：网络直链校验，纯 JVM 逻辑，UI 只负责 Toast + 输入框红色警示态。 */
object NetworkUrlPolicy {
    sealed interface Result {
        data object Valid : Result
        data object InvalidScheme : Result
        data object BlockedHost : Result
    }

    /** 常见网盘分享页：不是视频直链，导入后播放器无法播放。 */
    val DEFAULT_BLOCKED_HOSTS = listOf(
        "pan.baidu.com", "yun.baidu.com", "pan.xunlei.com", "cloud.189.cn",
        "www.aliyundrive.com", "drive.google.com", "dropbox.com",
    )

    fun validate(raw: String, blockedHosts: List<String> = DEFAULT_BLOCKED_HOSTS): Result {
        val parsed = runCatching { URI(raw.trim()) }.getOrNull() ?: return Result.InvalidScheme
        val scheme = parsed.scheme?.lowercase().orEmpty()
        val host = parsed.host?.lowercase().orEmpty()
        return when {
            scheme !in setOf("http", "https") || host.isBlank() -> Result.InvalidScheme
            blockedHosts.any { host.contains(it.lowercase()) } -> Result.BlockedHost
            else -> Result.Valid
        }
    }
}
