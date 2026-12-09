package com.vidlingo.feature.asr

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vidlingo.core.ui.VidLingoTheme

/**
 * 无外挂字幕时的生成入口。开始生成后对话框保持打开，进度/结果都在这里收口，
 * 避免出现「点完就没了、不知道有没有成功」的断点。
 */
@Composable
fun AsrDialog(
    progress: AsrProgress?,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onViewSubtitles: () -> Unit,
    onUseHardSubtitleOcr: () -> Unit,
    hint: String? = null,
    translationAvailable: Boolean = true,
    keyterms: String = "",
    onKeytermsChange: (String) -> Unit = {},
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("生成字幕") },
        text = {
            Column {
                Text(
                    "画面已有文字字幕请选「识别画面字幕」；只有声音没有文字时用本机语音识别。本地处理、不传云。",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "语音引擎：Moonshine Base（随包内置，无需下载）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
                AsrDialogText.translationHint(translationAvailable)?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                hint?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                OutlinedTextField(
                    value = keyterms,
                    onValueChange = onKeytermsChange,
                    label = { Text("专名（可选，逗号分隔）") },
                    placeholder = { Text("Morris, Arthur, Paddy") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                when {
                    progress == null -> Text(
                        "尚未开始生成。Moonshine 已内置，点「开始生成」即可；可随时取消。",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    progress.cancelled -> Text(
                        "已取消。可点「重新生成」再试一次；画面有文字字幕时改用「识别画面字幕」更准确。",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    progress.failed -> Text(
                        AsrDialogText.failure(progress.stage),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    progress.done -> Text(
                        if (progress.cueCount > 0) {
                            "已生成 ${progress.cueCount} 句字幕，点「查看字幕」跳转到列表。"
                        } else {
                            "未识别到语音。可点「重新生成」重试；画面里有文字字幕的话，改用「识别画面字幕」更准确。"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    else -> {
                        Text(
                            "${progress.stage} ${progress.percent}%",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                        LinearProgressIndicator(
                            progress = { progress.percent / 100f },
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            when (AsrDialogActions.primary(progress)) {
                AsrDialogAction.RETRY ->
                    TextButton(onClick = onStart) { Text("重新生成") }
                AsrDialogAction.VIEW_SUBTITLES ->
                    TextButton(onClick = onViewSubtitles) { Text("查看字幕") }
                AsrDialogAction.NONE ->
                    TextButton(onClick = {}, enabled = false) { Text("生成中…") }
                AsrDialogAction.HARD_OCR ->
                    TextButton(onClick = onUseHardSubtitleOcr) { Text("识别画面字幕") }
                AsrDialogAction.START ->
                    TextButton(onClick = onStart) { Text("开始生成") }
            }
        },
        dismissButton = {
            Row {
                if (progress?.running == true) TextButton(onClick = onCancel) { Text("取消") }
                when (AsrDialogActions.secondary(progress)) {
                    AsrDialogAction.HARD_OCR ->
                        TextButton(onClick = onUseHardSubtitleOcr) { Text("识别画面字幕") }
                    AsrDialogAction.RETRY ->
                        TextButton(onClick = onStart) { Text("重新生成") }
                    else -> {}
                }
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
        },
    )
}

@Preview(widthDp = 360, showBackground = true)
@Composable
private fun AsrDialogPreview() = VidLingoTheme {
    AsrDialog(
        progress = null,
        onStart = {},
        onCancel = {},
        onDismiss = {},
        onViewSubtitles = {},
        onUseHardSubtitleOcr = {},
    )
}

@Preview(widthDp = 360, showBackground = true)
@Composable
private fun AsrDialogNoTranslationPreview() = VidLingoTheme {
    AsrDialog(
        progress = null,
        onStart = {},
        onCancel = {},
        onDismiss = {},
        onViewSubtitles = {},
        onUseHardSubtitleOcr = {},
        translationAvailable = false,
    )
}

@Preview(widthDp = 360, showBackground = true)
@Composable
private fun AsrDialogKeytermsPreview() = VidLingoTheme {
    AsrDialog(
        progress = null,
        onStart = {},
        onCancel = {},
        onDismiss = {},
        onViewSubtitles = {},
        onUseHardSubtitleOcr = {},
        translationAvailable = false,
        keyterms = "Morris, Arthur, Paddy",
    )
}
