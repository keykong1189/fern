package com.vidlingo.feature.vocabulary

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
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

@Composable
fun BlindSpotScreen(
    headline: String,
    types: List<BlindSpotTypeUi>,
    selectedType: String?,
    records: List<BlindSpotRecordUi>,
    onTypeClick: (String?) -> Unit,
    onReplay: (mediaItemId: String, startMs: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
    ) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("听力盲区", style = MaterialTheme.typography.titleMedium)
                    Text(headline, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp))
                    types.firstOrNull()?.let { top ->
                        LinearProgressIndicator(
                            progress = { top.percent.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        )
                    }
                }
            }
        }
        if (types.isEmpty()) {
            item {
                Text(
                    "做几次听写后，这里会按混淆类型告诉你最常听错的音。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        items(types, key = { it.type }) { type ->
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onTypeClick(if (selectedType == type.type) null else type.type) }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${type.label} · ${type.totalCount} 次", style = MaterialTheme.typography.titleSmall)
                        if (type.topExample.isNotBlank()) {
                            Text(
                                type.topExample,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            "占比 ${(type.percent * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LinearProgressIndicator(
                            progress = { type.percent.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        )
                    }
                    Text(if (selectedType == type.type) "收起" else "查看", style = MaterialTheme.typography.labelMedium)
                }
                if (selectedType == type.type) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        records.forEach { record ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text("${record.wrong} → ${record.correct} ×${record.count}")
                                    Text(
                                        "${record.mediaName} ${formatTime(record.clipStartMs)} · ${record.context}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(
                                    onClick = { onReplay(record.mediaItemId, record.clipStartMs) },
                                    enabled = record.canReplay,
                                    modifier = Modifier,
                                ) { Text("重播") }
                            }
                        }
                        if (records.isEmpty()) {
                            Text("暂无可显示的记录", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 720, showBackground = true)
@Composable
private fun BlindSpotScreenPreview() {
    VidLingoTheme {
        BlindSpotScreen(
            headline = "你最常听错的是 th 音（占比 64%）",
            types = listOf(
                BlindSpotTypeUi("TH_S", "th 音", 7, 0.64f, "sink → think"),
                BlindSpotTypeUi("V_W", "v/w", 4, 0.36f, "wery → very"),
            ),
            selectedType = "TH_S",
            records = listOf(
                BlindSpotRecordUi(
                    id = "t1", confusionType = "TH_S", wrong = "sink", correct = "think",
                    count = 5, context = "I think so.", mediaItemId = "m1",
                    clipStartMs = 12_300, clipEndMs = 13_100, mediaName = "lecture_01.mp4",
                ),
                BlindSpotRecordUi(
                    id = "t2", confusionType = "TH_S", wrong = "sree", correct = "three",
                    count = 2, context = "Three cats.", mediaItemId = "",
                    clipStartMs = 0, clipEndMs = 0, mediaName = "旧数据",
                ),
            ),
            onTypeClick = {},
            onReplay = { _, _ -> },
        )
    }
}

@Preview(widthDp = 390, heightDp = 720, showBackground = true)
@Composable
private fun BlindSpotEmptyPreview() = VidLingoTheme {
    BlindSpotScreen(
        headline = "还没有听力盲区记录",
        types = emptyList(),
        selectedType = null,
        records = emptyList(),
        onTypeClick = {},
        onReplay = { _, _ -> },
    )
}
