package com.vidlingo.feature.asr

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
    states: List<AsrDownloadState>,
    selected: AsrModel,
    progress: AsrProgress?,
    onSelect: (AsrModel) -> Unit,
    onDownload: (AsrModel) -> Unit,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onViewSubtitles: () -> Unit,
    onUseHardSubtitleOcr: () -> Unit,
    hint: String? = null,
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
                hint?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                AsrModel.entries.forEach { model ->
                    val state = states.firstOrNull { it.model == model }
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = model == selected,
                            onClick = { onSelect(model) },
                            label = { Text(model.label) },
                            modifier = Modifier,
                        )
                        val failed = state?.phase in setOf(
                            AsrDownloadPhase.FAILED, AsrDownloadPhase.TIMED_OUT,
                        )
                        val labelText = when {
                            state?.phase == AsrDownloadPhase.DOWNLOADING -> " ${state.phaseLabel} ${state.progress}%"
                            state != null -> " ${state.phaseLabel}"
                            else -> " 未下载"
                        }
                        Text(
                            labelText,
                            color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        if (state?.downloaded != true) {
                            TextButton(onClick = { onDownload(model) }) {
                                Text(if (failed) "重试" else if (state?.running == true) "重新下载" else "下载")
                            }
                        }
                    }
                }
                when {
                    progress == null -> Text(
                        "尚未开始生成。下载模型后点「开始生成」，可随时取消。",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    progress.cancelled -> Text(
                        "已取消。可点「重新生成」再试一次；画面有文字字幕时改用「识别画面字幕」更准确。",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    progress.done -> Text(
                        if (progress.cueCount > 0) {
                            "已生成 ${progress.cueCount} 句字幕，点「查看字幕」跳转到列表。"
                        } else {
                            "${progress.stage}。画面里有文字字幕的话，改用「识别画面字幕」更准确。"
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
            when {
                progress?.cancelled == true ->
                    TextButton(onClick = onStart) { Text("重新生成") }
                progress?.done == true && progress.cueCount > 0 ->
                    TextButton(onClick = onViewSubtitles) { Text("查看字幕") }
                progress?.done == true ->
                    TextButton(onClick = onUseHardSubtitleOcr) { Text("识别画面字幕") }
                progress?.running == true ->
                    TextButton(onClick = {}, enabled = false) { Text("生成中…") }
                else ->
                    TextButton(onClick = onStart) { Text("开始生成") }
            }
        },
        dismissButton = {
            Row {
                if (progress?.running == true) TextButton(onClick = onCancel) { Text("取消") }
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
        },
    )
}

@Preview(widthDp = 360, showBackground = true)
@Composable
private fun AsrDialogPreview() = VidLingoTheme {
    AsrDialog(
        states = listOf(
            AsrDownloadState(AsrModel.TINY, true, false, 100, "已下载", phase = AsrDownloadPhase.SUCCESS),
            AsrDownloadState(AsrModel.BASE, false, true, 42, "下载中", phase = AsrDownloadPhase.DOWNLOADING),
            AsrDownloadState(AsrModel.SMALL, false, false, 0, "下载超时：服务器无响应，请重试", "服务器无响应", AsrDownloadPhase.TIMED_OUT),
        ),
        selected = AsrModel.BASE,
        progress = AsrProgress(38, "语音识别", true),
        onSelect = {},
        onDownload = {},
        onStart = {},
        onCancel = {},
        onDismiss = {},
        onViewSubtitles = {},
        onUseHardSubtitleOcr = {},
    )
}
