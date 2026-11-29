package com.vidlingo.feature.analysis

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidlingo.core.ui.VidLingoTheme
import com.vidlingo.core.ui.theme.VidLingoShapes

@Composable
fun AnalysisCard(
    result: AnalysisResult?,
    state: AnalysisUiState,
    onRetry: () -> Unit,
    onWordClick: (String) -> Unit,
    onClearCache: () -> Unit,
    onFavoriteWord: (WordInfo) -> Unit,
    onFavoriteSentence: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CompositionLocalProvider(LocalContentColor provides Color.White) {
    Box(modifier.fillMaxWidth().padding(8.dp)) {
        Box(
            Modifier
                .matchParentSize()
                .background(Color.Black.copy(alpha = 0.38f), VidLingoShapes.Card)
                .blur(10.dp),
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = VidLingoShapes.Card,
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = Color.White),
        ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (state) {
                AnalysisUiState.Idle -> Text("点击字幕或「分析」查看句子解析")
                AnalysisUiState.Loading -> Text("分析中…")
                AnalysisUiState.Offline -> {
                    Text("离线，联网后重试", color = MaterialTheme.colorScheme.error)
                    Button(onClick = onRetry, modifier = Modifier) { Text("重试") }
                }
                AnalysisUiState.OfflineBasic -> {
                    Text("离线基础模式：仅显示本地 CEFR 词级标注", color = MaterialTheme.colorScheme.primary)
                }
                is AnalysisUiState.Failed -> {
                    Text(state.reason, color = MaterialTheme.colorScheme.error)
                    Button(onClick = onRetry, modifier = Modifier) { Text("重试") }
                }
                AnalysisUiState.Done -> Unit
            }
            if (com.vidlingo.app.BuildConfig.DEBUG) {
                Button(
                    onClick = onClearCache,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("清除本句缓存（debug）")
                }
            }
            if (result != null) {
                Text("翻译：${result.translation}")
                Text("等级：${result.level}")
                Text("词汇（点击查词）", style = MaterialTheme.typography.titleSmall)
                Button(onClick = onFavoriteSentence, modifier = Modifier.fillMaxWidth()) {
                    Text("收藏整句")
                }
                result.words.forEach { word ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onWordClick(word.word) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("${word.word} · ${word.pos}", maxLines = 1)
                        }
                        Button(
                            onClick = { onFavoriteWord(word) },
                            modifier = Modifier,
                        ) {
                            Text("收藏")
                        }
                    }
                }
                result.phrases.forEach { Text("${it.phrase}：${it.meaning} ${it.note}") }
                result.grammar.forEach { Text("${it.point}：${it.explain}") }
                Text("连读：${result.pron.liaison} · 重音：${result.pron.stress}")
                if (result.note.isNotBlank()) Text("背景：${result.note}")
            }
        }
    }
    }
    }
}

@Composable
fun WordLookupDialog(
    lookup: WordLookup,
    onDismiss: () -> Unit,
    onJump: (Occurrence) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(lookup.word) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("释义：${lookup.meaning}")
                if (lookup.meaning.contains("失败") || lookup.meaning.contains("离线")) {
                    // v3.2 P1：失败态必须告诉用户下一步，而不是只显示冷冰冰的「查词失败」。
                    Text(
                        "当前没有联网释义。可先用下方「其他出现」看本地用法；联网或配置 API Key 后重试查词。",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text("词性：${lookup.pos}")
                Text("例句：${lookup.example}")
                if (lookup.otherOccurrences.isNotEmpty()) {
                    Text("其他出现（${lookup.otherOccurrences.size}）", style = MaterialTheme.typography.titleSmall)
                    lookup.otherOccurrences.forEach { occurrence ->
                        Button(
                            onClick = { onJump(occurrence) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(occurrence.en, maxLines = 1)
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("关闭") } },
    )
}

@Preview(showBackground = true)
@Composable
private fun AnalysisCardPreview() {
    VidLingoTheme {
        AnalysisCard(
            result = AnalysisResult(
                translation = "你好，世界",
                level = "A1",
                words = listOf(WordInfo("world", "noun", "世界", "Hello world")),
                phrases = emptyList(),
                grammar = emptyList(),
                pron = Pronunciation("连读提示", "重音提示"),
                note = "",
            ),
            state = AnalysisUiState.Done,
            onRetry = {},
            onWordClick = {},
            onClearCache = {},
            onFavoriteWord = {},
            onFavoriteSentence = {},
        )
    }
}
