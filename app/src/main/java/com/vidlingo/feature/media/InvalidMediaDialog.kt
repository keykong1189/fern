package com.vidlingo.feature.media

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.vidlingo.core.database.MediaItem
import com.vidlingo.core.ui.VidLingoTheme

/**
 * 全局 SAF 授权失效提示：任意页面都可触发，不再只在媒体库 Tab 弹一次。
 * 重新选择文件后由调用方持久化权限并更新 URI，学习进度保留。
 */
@Composable
fun InvalidMediaDialog(
    invalidMedia: List<MediaItem>,
    onDismiss: () -> Unit,
    onRebind: (MediaItem, Uri) -> Unit,
) {
    if (invalidMedia.isEmpty()) return
    val target = invalidMedia.first()
    val rebindLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onRebind(target, uri)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("视频文件需要重新绑定") },
        text = {
            Text(
                "检测到 ${invalidMedia.size} 个视频无法访问（换机、换签名或授权失效）。" +
                    "重新选择「${target.displayName}」，学习进度会保留。"
            )
        },
        confirmButton = {
            TextButton(onClick = { rebindLauncher.launch(arrayOf("video/*")) }) { Text("重新绑定") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("稍后") } },
    )
}

@Preview(showBackground = true)
@Composable
private fun InvalidMediaDialogPreview() {
    VidLingoTheme {
        InvalidMediaDialog(
            invalidMedia = listOf(
                MediaItem(
                    id = "preview",
                    uri = "content://media/external/video/media/1",
                    displayName = "re.mp4",
                ),
            ),
            onDismiss = {},
            onRebind = { _, _ -> },
        )
    }
}
