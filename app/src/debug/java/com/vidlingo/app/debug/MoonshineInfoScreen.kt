package com.vidlingo.app.debug

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

// debug-only：Moonshine 模型信息页的纯 UI。先 Preview 后接加载逻辑。

data class MoonshineFileUi(
    val name: String,
    val assetBytes: Long,
    val copiedBytes: Long,
)

data class MoonshineInfoUiState(
    val copiedDir: String = "filesDir/moonshine/base-en",
    val files: List<MoonshineFileUi> = emptyList(),
    val status: String = "未加载",
    val loadMs: Long? = null,
    val busy: Boolean = false,
    val error: String? = null,
)

@Composable
fun MoonshineInfoScreen(
    state: MoonshineInfoUiState,
    onLoad: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(16.dp),
    ) {
        Text("Moonshine 模型信息", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text("引擎：ai.moonshine:moonshine-voice:0.1.6")
        Text("架构：MOONSHINE_MODEL_ARCH_BASE / base-en")
        Text("内置路径：assets/base-en（随 APK 打包，不在下载列表）")
        Text("复制路径：${state.copiedDir}")

        Spacer(Modifier.height(12.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("模型文件", style = MaterialTheme.typography.titleMedium)
                state.files.forEach { file ->
                    Spacer(Modifier.height(8.dp))
                    Text(file.name, fontFamily = FontFamily.Monospace)
                    Row {
                        Text(
                            if (file.assetBytes > 0) "APK  ${formatBytes(file.assetBytes)}" else "APK  已内置",
                            color = Color(0xFF1B5E20),
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (file.copiedBytes > 0) "已复制 ${formatBytes(file.copiedBytes)}" else "未复制",
                            color = if (file.copiedBytes > 0) Color(0xFF1B5E20) else Color(0xFFB71C1C),
                        )
                    }
                }
                if (state.files.isEmpty()) Text("未读取到模型文件")
            }
        }

        Spacer(Modifier.height(12.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("加载状态", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(state.status)
                state.loadMs?.let { Text("耗时：$it ms") }
                state.error?.let { Text("错误：$it", color = Color(0xFFB71C1C)) }
                Spacer(Modifier.height(10.dp))
                Button(onClick = onLoad, enabled = !state.busy) {
                    Text(if (state.busy) "加载中…" else "加载模型到内存")
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            "说明：本页仅 debug 包可见；模型随 APK 内置，首次 load 后复制到内部 filesDir。" +
                "本页只检查正式 ASR 使用的 Moonshine 引擎。",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes <= 0 -> "—"
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    else -> "%.1f KB".format(bytes / 1024.0)
}

@Preview(widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun MoonshineInfoScreenPreview() {
    MaterialTheme {
        MoonshineInfoScreen(
            state = MoonshineInfoUiState(
                files = listOf(
                    MoonshineFileUi("encoder_model.ort", 31_326_816L, 31_326_816L),
                    MoonshineFileUi("decoder_model_merged.ort", 109_424_400L, 0L),
                    MoonshineFileUi("tokenizer.bin", 249_974L, 249_974L),
                ),
                status = "模型已载入",
                loadMs = 463L,
            ),
            onLoad = {},
        )
    }
}
