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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

// debug-only：ASR 模型测试面板纯 UI。先 Preview 后接逻辑。

data class AsrLabUiState(
    val selectedModelId: String = "moonshine-base",
    val selectedTests: Set<String> = setOf("accuracy40", "full1413"),
    val running: Boolean = false,
    val percent: Int = 0,
    val stage: String = "待开始",
    val chunkText: String = "0 / 0",
    val elapsedText: String = "0s",
    val etaText: String = "—",
    val rtfText: String = "—",
    val recentLines: List<String> = emptyList(),
    val logLines: List<String> = emptyList(),
    val resultText: String? = null,
    val abMode: Boolean = false,
    val abResult: String = "",
)

@Composable
fun AsrModelLabScreen(
    state: AsrLabUiState,
    onSelectModel: (String) -> Unit,
    onToggleTest: (String) -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onToggleAb: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(16.dp),
    ) {
        Text("ASR 模型测试台", style = MaterialTheme.typography.titleLarge)
        Text("debug-only · 多引擎对照", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)

        Spacer(Modifier.height(16.dp))
        Text(
            text = "${if (state.abMode) "☑" else "☐"} A/B 对照：Parakeet v2 vs v3（同测试同口径，选优者接入）",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .selectable(selected = state.abMode, onClick = onToggleAb),
        )

        Spacer(Modifier.height(8.dp))
        Text("1. 选择模型", style = MaterialTheme.typography.titleMedium)
        AsrLabPolicy.MODELS.forEach { model ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .selectable(
                        selected = state.selectedModelId == model.id,
                        onClick = { onSelectModel(model.id) },
                    ),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        "${if (state.selectedModelId == model.id) "● " else "○ "}${model.label}",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text("${model.sizeMb} MB · ${model.note}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("2. 测试项", style = MaterialTheme.typography.titleMedium)
        AsrLabPolicy.TEST_ITEMS.forEach { item ->
            val checked = item.id in state.selectedTests
            Text(
                text = "${if (checked) "☑" else "☐"} ${item.label} — ${item.note}",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .selectable(selected = checked, onClick = { onToggleTest(item.id) }),
            )
        }

        Spacer(Modifier.height(16.dp))
        Text("3. 运行", style = MaterialTheme.typography.titleMedium)
        Row {
            Button(onClick = onStart, enabled = !state.running && state.selectedTests.isNotEmpty()) {
                Text("开始测试")
            }
            Spacer(Modifier.padding(horizontal = 8.dp))
            Button(onClick = onStop, enabled = state.running) { Text("停止") }
        }

        Spacer(Modifier.height(12.dp))
        Text("阶段：${state.stage}", style = MaterialTheme.typography.bodyMedium)
        LinearProgressIndicator(
            progress = { state.percent / 100f },
            modifier = Modifier.fillMaxWidth(),
        )
        Text("${state.percent}% · 块 ${state.chunkText}", style = MaterialTheme.typography.bodySmall)
        Text("已用 ${state.elapsedText} · 预计剩余 ${state.etaText} · RTF ${state.rtfText}",
            style = MaterialTheme.typography.bodySmall)

        Spacer(Modifier.height(12.dp))
        Text("最近识别句", style = MaterialTheme.typography.titleMedium)
        Column(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(8.dp)
                .height(120.dp),
        ) {
            state.recentLines.takeLast(6).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }

        Spacer(Modifier.height(12.dp))
        Text("实时日志", style = MaterialTheme.typography.titleMedium)
        Column(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(8.dp)
                .height(140.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            state.logLines.takeLast(40).forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            }
        }

        state.resultText?.let {
            Spacer(Modifier.height(12.dp))
            Text("结果", style = MaterialTheme.typography.titleMedium)
            Text(it, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
        }

        if (state.abResult.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("A/B 对照", style = MaterialTheme.typography.titleMedium)
            Text(state.abResult, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
        }
    }
}

@Preview(widthDp = 360, showBackground = true)
@Composable
private fun AsrModelLabIdlePreview() = MaterialTheme {
    AsrModelLabScreen(
        state = AsrLabUiState(),
        onSelectModel = {},
        onToggleTest = {},
        onStart = {},
        onStop = {},
        onToggleAb = {},
    )
}

@Preview(widthDp = 360, showBackground = true)
@Composable
private fun AsrModelLabRunningPreview() = MaterialTheme {
    AsrModelLabScreen(
        state = AsrLabUiState(
            selectedModelId = "parakeet-v2-int8",
            running = true,
            percent = 42,
            stage = "识别",
            chunkText = "42 / 100",
            elapsedText = "5m20s",
            etaText = "7m30s",
            rtfText = "14.4×",
            recentLines = listOf("dr morrison a dress shirt", "follow the instructions on the wall"),
            logLines = listOf("[12:30] chunk 42 done", "[12:31] loadMs=3050"),
            abMode = true,
            abResult = "v2 准确率 68.1% / RTF 12.2×\nv3 准确率 69.4% / RTF 11.8×\n胜出：v3",
        ),
        onSelectModel = {},
        onToggleTest = {},
        onStart = {},
        onStop = {},
        onToggleAb = {},
    )
}
