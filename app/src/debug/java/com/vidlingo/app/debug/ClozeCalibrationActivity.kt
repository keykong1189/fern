package com.vidlingo.app.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.vidlingo.core.mastery.UserMasteryProvider
import com.vidlingo.core.ui.VidLingoTheme
import com.vidlingo.feature.cloze.ClozeGenerator
import com.vidlingo.feature.cloze.ClozeMode
import com.vidlingo.feature.cloze.ClozeResult
import com.vidlingo.feature.cloze.ClozeTelemetry
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Debug-only: collect real user judgments on real subtitle cues for userGap calibration. */
class ClozeCalibrationActivity : ComponentActivity() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface CalibrationEntryPoint {
        fun cueDao(): com.vidlingo.core.database.CueDao
        fun userMasteryProvider(): UserMasteryProvider
    }

    private data class UiState(
        val index: Int = 0,
        val total: Int = 0,
        val sentence: String = "loading…",
        val result: ClozeResult? = null,
        val done: Boolean = false,
    )

    private val state = mutableStateOf(UiState())
    private var cues: List<String> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            VidLingoTheme {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val ui = state.value
                    Text("userGap 校准采样", style = MaterialTheme.typography.headlineSmall)
                    Text("${ui.index}/${ui.total} · 看完句子后选择是否记得挖空词")
                    Spacer(Modifier.height(24.dp))
                    Text(
                        if (ui.done) "采样完成。请用 DEBUG_CLOZE_TELEMETRY 广播导出数据。"
                        else ClozeGenerator.render(ui.sentence, ui.result ?: ClozeResult(emptyList(), emptyList()), 0),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                    if (!ui.done) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(onClick = { advance(revealed = false) }, modifier = Modifier.weight(1f)) {
                                Text("记得")
                            }
                            Button(onClick = { advance(revealed = true) }, modifier = Modifier.weight(1f)) {
                                Text("揭示 / 不记得")
                            }
                        }
                    }
                }
            }
        }
        loadCues()
    }

    private fun loadCues() {
        val ep = EntryPointAccessors.fromApplication(applicationContext, CalibrationEntryPoint::class.java)
        lifecycleScope.launch(Dispatchers.IO) {
            cues = ep.cueDao().all()
                .map { it.en.trim() }
                .filter { it.length in 20..180 && it.contains(Regex("[A-Za-z]{4,}")) }
                .distinct()
                .take(120)
            ClozeTelemetry.clear()
            show(0, ep.userMasteryProvider())
        }
    }

    private fun advance(revealed: Boolean) {
        val ui = state.value
        if (revealed) {
            ui.result?.slots?.forEach { slot -> ClozeTelemetry.markRevealed(slot.text) }
        }
        val ep = EntryPointAccessors.fromApplication(applicationContext, CalibrationEntryPoint::class.java)
        lifecycleScope.launch(Dispatchers.IO) { show(ui.index + 1, ep.userMasteryProvider()) }
    }

    private suspend fun show(index: Int, mastery: UserMasteryProvider) {
        if (index >= cues.size) {
            withContext(Dispatchers.Main) {
                state.value = state.value.copy(done = true, index = cues.size)
            }
            return
        }
        val sentence = cues[index]
        val result = ClozeGenerator.generate(sentence, emptyList(), mastery, ClozeMode.CONTENT)
        withContext(Dispatchers.Main) {
            state.value = UiState(index = index, total = cues.size, sentence = sentence, result = result)
        }
    }
}
