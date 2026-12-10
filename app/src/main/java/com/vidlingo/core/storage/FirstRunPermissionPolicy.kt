package com.vidlingo.core.storage

import android.Manifest
import android.os.Build

/** v3.9：安装/更新后首次启动的权限自检策略，纯函数便于 JVM 单测。 */
object FirstRunPermissionPolicy {
    /** 新装或版本变化时需要重新自检；版本回退同样视为变化。 */
    fun shouldCheck(lastCheckedVersion: Int, currentVersion: Int): Boolean =
        lastCheckedVersion != currentVersion

    /** 仅请求应用已声明、且导入/后台任务确实需要的权限；全部本机处理。 */
    fun requiredPermissions(sdkInt: Int): List<String> = buildList {
        if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.READ_MEDIA_VIDEO)
            add(Manifest.permission.READ_MEDIA_AUDIO)
            add(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun missingPermissions(granted: Map<String, Boolean>, sdkInt: Int): List<String> =
        requiredPermissions(sdkInt).filterNot { granted[it] == true }
}
