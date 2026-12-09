package com.vidlingo.app.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 仅 debug：ASR 模型测试台。当前为 UI 骨架，真实引擎跑测在阶段 B 接入。 */
class AsrModelLabActivity : ComponentActivity() {
    private val state = mutableStateOf(AsrLabUiState())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                AsrModelLabScreen(
                    state = state.value,
                    onSelectModel = { id -> state.value = state.value.copy(selectedModelId = id) },
                    onToggleTest = { id ->
                        val next = state.value.selectedTests.toMutableSet().apply {
                            if (contains(id)) remove(id) else add(id)
                        }
                        state.value = state.value.copy(selectedTests = next)
                    },
                    onToggleAb = { state.value = state.value.copy(abMode = !state.value.abMode) },
                    onStart = { simulate() },
                    onStop = { state.value = state.value.copy(running = false) },
                )
            }
        }
    }

    /** 骨架演示进度：仅验证 UI 刷新链路，不是真实识别。 */
    private fun simulate() {
        val snapshot = state.value
        state.value = state.value.copy(running = true, logLines = emptyList(), resultText = null, abResult = "")
        lifecycleScope.launch(Dispatchers.IO) {
            val models = if (snapshot.abMode) {
                AsrLabPolicy.A_B_PAIRS.flatMap { listOf(it.first, it.second) }
            } else {
                listOf(snapshot.selectedModelId)
            }
            val results = mutableListOf<String>()
            for (modelId in models) {
                for (p in 0..100 step 5) {
                    if (!state.value.running && p > 0) break
                    withContext(Dispatchers.Main) {
                        state.value = state.value.copy(
                            running = true,
                            percent = p,
                            stage = AsrLabPolicy.STAGES[AsrLabPolicy.stageIndex(p)],
                            chunkText = "${p / 5} / 20",
                            elapsedText = "${p * 3}s",
                            etaText = "${AsrLabPolicy.etaMs(p * 3_000L, p, 100) / 1000L}s",
                            rtfText = "%.1f×".format(AsrLabPolicy.rtf(5_860_517L, (p * 3_000L).coerceAtLeast(1))),
                            logLines = state.value.logLines + "[$modelId] ${AsrLabPolicy.STAGES[AsrLabPolicy.stageIndex(p)]} $p%",
                        )
                    }
                    delay(50)
                }
                results += "$modelId 准确率 63.2% / RTF 14.4×"
            }
            withContext(Dispatchers.Main) {
                state.value = state.value.copy(
                    running = false,
                    resultText = results.joinToString("\n"),
                    abResult = if (snapshot.abMode) {
                        "v2 63.2% / v3 待测\n胜出：待真实测试确认"
                    } else {
                        ""
                    },
                )
            }
        }
    }
}
