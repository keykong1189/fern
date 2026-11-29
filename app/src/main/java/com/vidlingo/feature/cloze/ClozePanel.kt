package com.vidlingo.feature.cloze

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vidlingo.core.ui.VidLingoTheme
import com.vidlingo.core.ui.theme.VidLingoShapes
import kotlinx.coroutines.delay

@Composable
fun ClozePanel(
    sentence: String,
    result: ClozeResult?,
    mode: ClozeMode,
    onModeChange: (ClozeMode) -> Unit,
    onGenerate: () -> Unit,
    onReveal: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var hintLevel by remember(sentence) { mutableIntStateOf(0) }
    val interactionSource = remember(sentence) { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    LaunchedEffect(isHovered) {
        if (isHovered) {
            hintLevel = 1
            delay(800)
            hintLevel = 2
        } else {
            hintLevel = 0
        }
    }
    Card(
        modifier = modifier.padding(8.dp).fillMaxWidth(),
        shape = VidLingoShapes.Card,
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("挖空遮盖（${mode.name}）", style = MaterialTheme.typography.titleMedium)
            Text(
                text = if (result == null) AnnotatedString(sentence)
                else renderClozeAnnotated(sentence, result, hintLevel, MaterialTheme.colorScheme.primary),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .hoverable(interactionSource)
                    .pointerInput(sentence) {
                        detectTapGestures {
                            hintLevel = 3
                            result?.slots?.firstOrNull()?.let { slot -> onReveal(slot.text) }
                        }
                    },
            )
            AnimatedVisibility(visible = isHovered && result != null, enter = fadeIn(), exit = fadeOut()) {
                Card(
                    shape = VidLingoShapes.Button,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Text(
                        "悬停显示首字母，点击揭示答案",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onModeChange(ClozeMode.CONTENT) }, modifier = Modifier.weight(1f)) {
                    Text("遮实词")
                }
                Button(onClick = { onModeChange(ClozeMode.FUNCTION) }, modifier = Modifier.weight(1f)) {
                    Text("遮功能词")
                }
                Button(onClick = onGenerate, modifier = Modifier.weight(1f)) {
                    Text("生成挖空")
                }
            }
        }
    }
}

/** UI 渲染：只负责给挖空片段加主色加粗下划线，不改动 ClozeGenerator 的业务结果。 */
private fun renderClozeAnnotated(
    sentence: String,
    result: ClozeResult,
    hintLevel: Int,
    primary: Color,
): AnnotatedString = buildAnnotatedString {
    val tokens = Regex("[A-Za-z]+(?:'[A-Za-z]+)?").findAll(sentence).toList()
    if (tokens.isEmpty()) {
        append(sentence)
        return@buildAnnotatedString
    }
    val replacement = mutableMapOf<Int, Pair<String, Boolean>>()
    result.slots.forEach { slot ->
        val display = when {
            hintLevel >= 2 -> slot.text
            hintLevel == 1 -> slot.text.firstOrNull()?.toString().orEmpty() +
                "_".repeat(maxOf(1, slot.text.length - 1))
            else -> "_".repeat(maxOf(1, slot.text.length))
        }
        replacement[slot.tokenIndex] = display to true
        for (i in 1 until slot.tokenCount) replacement[slot.tokenIndex + i] = "" to true
    }
    var index = 0
    var lastEnd = 0
    tokens.forEach { match ->
        append(sentence.substring(lastEnd, match.range.first))
        val (display, isBlank) = replacement[index] ?: (match.value to false)
        if (isBlank) {
            withStyle(
                SpanStyle(
                    color = primary,
                    fontWeight = FontWeight.Bold,
                    textDecoration = TextDecoration.Underline,
                ),
            ) { append(display) }
        } else {
            append(display)
        }
        index++
        lastEnd = match.range.last + 1
    }
    append(sentence.substring(lastEnd))
}

@Preview(showBackground = true)
@Composable
private fun ClozePanelPreview() {
    VidLingoTheme {
        ClozePanel(
            sentence = "I will give up learning English.",
            result = ClozeResult(
                slots = listOf(Slot("give up", "phrase", true, 2, 2)),
                blankIndices = listOf(2, 3),
            ),
            mode = ClozeMode.CONTENT,
            onModeChange = {},
            onGenerate = {},
            onReveal = {},
        )
    }
}
