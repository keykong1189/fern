package com.vidlingo.feature.vocabulary

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vidlingo.core.database.CardState
import com.vidlingo.core.ui.VidLingoTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordDetailSheet(
    detail: WordDetailUi,
    onPlay: (mediaItemId: String, startMs: Long) -> Unit,
    onForget: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        WordDetailContent(
            detail = detail,
            onPlay = onPlay,
            onForget = onForget,
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun WordDetailContent(
    detail: WordDetailUi,
    onPlay: (String, Long) -> Unit,
    onForget: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Text(detail.word, style = MaterialTheme.typography.headlineSmall)
        Text(
            listOf(detail.ipa, detail.meaning)
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .ifBlank { "暂无音标 / 释义" },
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            "出现 ${detail.mediaCount} 集 · 共 ${detail.totalCount} 次",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "所有出现过的句子（${detail.occurrences.size}）",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
        )
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
            items(detail.occurrences, key = { "${it.mediaItemId}:${it.cueStartMs}" }) { occurrence ->
                Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            "${occurrence.mediaName} · ${formatTime(occurrence.cueStartMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(occurrence.zh, style = MaterialTheme.typography.bodySmall)
                        Text(occurrence.en, style = MaterialTheme.typography.bodyMedium)
                        Button(
                            onClick = { onPlay(occurrence.mediaItemId, occurrence.clipStartMs) },
                            modifier = Modifier,
                        ) { Text("播放片段") }
                    }
                }
            }
        }

        Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("SRS 状态", style = MaterialTheme.typography.titleSmall)
                val srs = detail.srs
                Text(
                    if (!srs.hasCard) {
                        "尚未加入复习"
                    } else {
                        "下次复习 ${formatDue(srs.dueAt!!)} · 稳定度 %.1f 天 · 复习 ${srs.reps} 次 · state=${srs.state?.name.orEmpty()}"
                            .format(srs.stability)
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onForget(detail.word) },
                        enabled = srs.hasCard,
                        modifier = Modifier,
                    ) { Text("忘记这个词") }
                    Button(onClick = onDismiss, modifier = Modifier) { Text("关闭") }
                }
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 720, showBackground = true)
@Composable
private fun WordDetailPreview() {
    VidLingoTheme {
        WordDetailContent(
            detail = WordDetailUi(
                word = "think",
                meaning = "认为，思考",
                ipa = "/θɪŋk/",
                mediaCount = 3,
                totalCount = 7,
                occurrences = listOf(
                    WordOccurrence("m1", "lecture_01.mp4", "I think so.", "我也这么想。", 12_000, 12_300, 13_100),
                    WordOccurrence("m2", "lecture_02.mp4", "Think before you speak.", "三思而后言。", 45_000, 45_200, 46_000),
                ),
                srs = SrsStateUi(1_760_000_000_000L, 8.5, 4, CardState.REVIEW),
            ),
            onPlay = { _, _ -> },
            onForget = {},
            onDismiss = {},
        )
    }
}
