package com.vidlingo.feature.dictation

import android.view.KeyEvent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vidlingo.app.R
import com.vidlingo.core.subtitle.Cue
import com.vidlingo.core.ui.VidLingoTheme
import com.vidlingo.feature.cloze.ClozeGenerator

@Composable
fun DictationScreen(
    mediaItemId: String,
    cues: List<Cue>,
    initialCue: Cue,
    onDismiss: () -> Unit,
    onXpGained: (Int) -> Unit = {},
    /**
     * v3.5：每轮听写提交后回调错词数量。
     * 播放页据此弹出「数据流向」提示；[onGoToReview] 可选，用于跳到复习页。
     */
    onRoundCompleted: (wrongCount: Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: DictationViewModel = viewModel()
    val phase by viewModel.phase.collectAsState()
    val mode by viewModel.mode.collectAsState()
    val passes by viewModel.passes.collectAsState()
    val speed by viewModel.speed.collectAsState()
    val input by viewModel.input.collectAsState()
    val results by viewModel.results.collectAsState()
    val cue by viewModel.currentCue.collectAsState()
    val blankResult by viewModel.blankResult.collectAsState()
    val includeSentence by viewModel.includeSentence.collectAsState()
    val streak by viewModel.streak.collectAsState()
    var answerVisible by remember { mutableStateOf(false) }

    LaunchedEffect(mediaItemId) { viewModel.setup(mediaItemId, cues) }
    LaunchedEffect(initialCue.startMs) { viewModel.start(initialCue) }
    LaunchedEffect(Unit) { viewModel.xpGained.collect { onXpGained(it) } }
    LaunchedEffect(Unit) { viewModel.roundCompleted.collect { onRoundCompleted(it) } }

    Surface(modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.onPreviewKeyEvent { event ->
                val native = event.nativeKeyEvent
                when (phase) {
                    DictationPhase.INPUT -> when {
                        native.keyCode == KeyEvent.KEYCODE_SPACE && native.isCtrlPressed -> {
                            viewModel.replay(slow = false); true
                        }
                        native.keyCode == KeyEvent.KEYCODE_SPACE && native.isShiftPressed -> {
                            viewModel.replay(slow = true); true
                        }
                        event.key == Key.Tab -> {
                            answerVisible = !answerVisible; true
                        }
                        native.keyCode == KeyEvent.KEYCODE_ENTER -> {
                            viewModel.submit(); true
                        }
                        native.keyCode == KeyEvent.KEYCODE_ESCAPE -> {
                            onDismiss(); true
                        }
                        else -> false // 输入中不拦截空格
                    }
                    else -> when {
                        native.keyCode == KeyEvent.KEYCODE_SPACE && native.isShiftPressed -> {
                            viewModel.replay(slow = true); true
                        }
                        native.keyCode == KeyEvent.KEYCODE_SPACE -> {
                            viewModel.replay(slow = false); true
                        }
                        native.keyCode == KeyEvent.KEYCODE_ENTER && phase == DictationPhase.RESULT -> {
                            viewModel.next(); true
                        }
                        native.keyCode == KeyEvent.KEYCODE_ESCAPE -> {
                            onDismiss(); true
                        }
                        else -> false
                    }
                }
            },
        ) {
            Text("听写 · ${phase.name}", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = mode == DictationMode.BLANK,
                    onClick = { viewModel.setMode(DictationMode.BLANK) },
                    label = { Text("填空听写") },
                )
                FilterChip(
                    selected = mode == DictationMode.FULL,
                    onClick = { viewModel.setMode(DictationMode.FULL) },
                    label = { Text("整句听写") },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) { count ->
                    FilterChip(
                        selected = passes == count + 1,
                        onClick = { viewModel.setPasses(count + 1) },
                        label = { Text("${count + 1}遍") },
                    )
                }
                FilterChip(
                    selected = includeSentence,
                    onClick = viewModel::toggleSentenceOption,
                    label = { Text("整句入 SRS") },
                )
            }
            Text("速度 ${speed}x", style = MaterialTheme.typography.bodySmall)

            if (phase == DictationPhase.INPUT && cue != null) {
                if (mode == DictationMode.BLANK) {
                    Text(
                        ClozeGenerator.render(cue!!.en, blankResult ?: com.vidlingo.feature.cloze.ClozeResult(emptyList(), emptyList()), 0),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                } else {
                    Text("（整句听写：不显示原文）", color = Color.Gray)
                }
                if (answerVisible) Text(cue!!.en, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = input,
                    onValueChange = viewModel::onInputChange,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
                    label = { Text(stringResource(R.string.dictation_input_hint)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    colors = com.vidlingo.core.ui.warmOutlinedFieldColors(),
                )
                Button(onClick = viewModel::submit, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.dictation_submit))
                }
            }

            if (phase == DictationPhase.PLAYING) {
                Text(stringResource(R.string.dictation_playing))
                Button(onClick = { viewModel.replay(false) }, modifier = Modifier) {
                    Text(stringResource(R.string.replay))
                }
            }

            if (phase == DictationPhase.RESULT && cue != null) {
                Text("连续全对：$streak / 3")
                results.forEach { token ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = token.actual ?: "（漏）",
                            color = statusColor(token.status),
                            style = TextStyle(
                                fontSize = 16.sp,
                                textDecoration = when (token.status) {
                                    TokenStatus.EXTRA -> TextDecoration.LineThrough
                                    TokenStatus.MISSING -> TextDecoration.Underline
                                    else -> null
                                },
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        if (token.status != TokenStatus.CORRECT) {
                            Text("→ ${token.expected}", color = statusColor(token.status))
                            Button(
                                onClick = { viewModel.playWord(token.expected, cue!!) },
                                modifier = Modifier,
                            ) {
                                Text("🔊")
                            }
                            Text(
                                listOfNotNull(token.note, token.ipa.takeIf { it.isNotBlank() }.let { "音标:$it" })
                                    .joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(2f),
                            )
                        }
                    }
                }
                Button(onClick = viewModel::next, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.dictation_next))
                }
            }
        }
    }
}

private fun statusColor(status: TokenStatus): Color = when (status) {
    TokenStatus.CORRECT -> Color(0xFF2E7D32)
    TokenStatus.SPELLING -> Color(0xFFB26A00)
    TokenStatus.PHONETIC -> Color(0xFFD85A30)
    TokenStatus.MISSING, TokenStatus.WRONG -> Color(0xFFC62828)
    TokenStatus.EXTRA -> Color(0xFF888780)
}

@Preview(showBackground = true)
@Composable
private fun DictationPreview() {
    VidLingoTheme {
        DictationScreen(
            mediaItemId = "preview",
            cues = listOf(Cue(0, 2000, "我想", "I think so", "raw")),
            initialCue = Cue(0, 2000, "我想", "I think so", "raw"),
            onDismiss = {},
        )
    }
}
