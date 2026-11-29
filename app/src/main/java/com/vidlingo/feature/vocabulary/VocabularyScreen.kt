package com.vidlingo.feature.vocabulary

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidlingo.core.ui.VidLingoTheme
import com.vidlingo.core.ui.compactHit
import com.vidlingo.core.ui.pressScale
import com.vidlingo.core.ui.theme.VidLingoShapes
import com.vidlingo.core.ui.theme.word

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VocabularyScreen(
    words: List<VocabularyWordItem>,
    summary: String,
    sort: WordSortMode,
    headline: String,
    blindTypes: List<BlindSpotTypeUi>,
    selectedType: String?,
    blindRecords: List<BlindSpotRecordUi>,
    onSortChange: (WordSortMode) -> Unit,
    onWordClick: (String) -> Unit,
    onJump: (mediaItemId: String, startMs: Long) -> Unit,
    onTypeClick: (String?) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    initialTab: Int = 0,
) {
    var tab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab) }
    LaunchedEffect(tab) { onRefresh() }

    Column(modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = tab == 0,
                onClick = { tab = 0 },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
                label = { Text("生词本") },
            )
            SegmentedButton(
                selected = tab == 1,
                onClick = { tab = 1 },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
                label = { Text("听力盲区") },
            )
        }

        if (tab == 0) {
            Text(
                summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
            )
            var sortMenuOpen by remember { mutableStateOf(false) }
            // v3.5.4：排序器改为浅色胶囊 + ▼，明确可点击，不再像一行普通文字。
            Box(
                Modifier
                    .clip(RoundedCornerShape(50.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .compactHit()
                    .clickable { sortMenuOpen = true }
                    .pressScale(),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    "排序：${sort.label}  ▼",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp),
                )
            }
            DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                WordSortMode.entries.forEach { mode ->
                    DropdownMenuItem(
                        text = { Text(mode.label) },
                        onClick = {
                            onSortChange(mode)
                            sortMenuOpen = false
                        },
                    )
                }
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (words.isEmpty()) {
                    item {
                        Column(
                            Modifier.fillMaxWidth().padding(top = 72.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(96.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.Eco,
                                    contentDescription = null,
                                    modifier = Modifier.size(44.dp),
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                                )
                            }
                            Text(
                                "还没有生词，去视频里点句收藏吧",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                items(words, key = { it.word }) { word ->
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(tween(260)),
                    ) {
                        Card(
                            Modifier.fillMaxWidth().heightIn(min = 76.dp),
                            shape = VidLingoShapes.Card,
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        word.word.firstOrNull()?.uppercaseChar()?.toString().orEmpty(),
                                        style = MaterialTheme.typography.word.copy(fontSize = 17.sp),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .padding(start = 12.dp)
                                        .clickable { onWordClick(word.word) },
                                ) {
                                    Text(word.word, style = MaterialTheme.typography.word)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (word.pos.isNotBlank()) {
                                            Text(
                                                word.pos,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            listOf(word.ipa, word.meaning)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" · ")
                                                .ifBlank { "点击查看详情获取释义" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                .let { if (word.meaning.isBlank()) it.copy(alpha = 0.5f) else it },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        "出现 ${word.mediaCount} 集 · 共 ${word.totalCount} 次",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Text(
                                        if (word.hasCard && word.dueAt != null) {
                                            "复习 ${word.reps} 次 · 下次：${formatDueShort(word.dueAt)}"
                                        } else {
                                            "未加入复习"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        "最后：${word.lastMediaName} ${formatTime(word.lastStartMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    // v3.5.4：次要操作降噪为浅灰小字，保留 48dp 透明热区与按压反馈。
                                    Row {
                                        Text(
                                            "跳转",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                            modifier = Modifier
                                                .compactHit()
                                                .clickable(enabled = word.lastMediaItemId.isNotBlank()) {
                                                    onJump(word.lastMediaItemId, word.lastStartMs)
                                                }
                                                .pressScale()
                                                .padding(horizontal = 2.dp),
                                        )
                                        Text(
                                            "详情",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                            modifier = Modifier
                                                .compactHit()
                                                .clickable { onWordClick(word.word) }
                                                .pressScale()
                                                .padding(horizontal = 2.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            BlindSpotScreen(
                headline = headline,
                types = blindTypes,
                selectedType = selectedType,
                records = blindRecords,
                onTypeClick = onTypeClick,
                onReplay = onJump,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

@Preview(widthDp = 390, heightDp = 720, showBackground = true)
@Composable
private fun VocabularyWordsPreview() = VidLingoTheme {
    VocabularyScreen(
        words = listOf(
            VocabularyWordItem(
                word = "think", meaning = "认为，思考", ipa = "/θɪŋk/", pos = "v", mediaCount = 3,
                totalCount = 8, touchedAt = 300L, lastStartMs = 12_300L,
                lastMediaItemId = "m1", lastMediaName = "lecture_01.mp4",
                dueAt = 1_760_000_000_000L, stability = 8.5, reps = 4,
            ),
            VocabularyWordItem(
                word = "flower", meaning = "花", ipa = "/ˈflaʊər/", pos = "n", mediaCount = 2,
                totalCount = 5, touchedAt = 200L, lastStartMs = 45_000L,
                lastMediaItemId = "m2", lastMediaName = "lecture_02.mp4",
            ),
            VocabularyWordItem(
                word = "astronomer", meaning = "天文学家", ipa = "", pos = "n", mediaCount = 1,
                totalCount = 2, touchedAt = 100L, lastStartMs = 8_000L,
                lastMediaItemId = "m3", lastMediaName = "lecture_03.mp4",
            ),
        ),
        summary = "收录 3 词 · 覆盖 3 集",
        sort = WordSortMode.RECENT,
        headline = "你最常听错的是 th 音（占比 40%）",
        blindTypes = emptyList(),
        selectedType = null,
        blindRecords = emptyList(),
        onSortChange = {},
        onWordClick = {},
        onJump = { _, _ -> },
        onTypeClick = {},
        onRefresh = {},
    )
}

@Preview(widthDp = 390, heightDp = 720, showBackground = true)
@Composable
private fun VocabularyBlindTabPreview() = VidLingoTheme {
    VocabularyScreen(
        words = emptyList(),
        summary = "",
        sort = WordSortMode.FREQUENCY,
        headline = "你最常听错的是 th 音（占比 40%）",
        blindTypes = listOf(BlindSpotTypeUi("TH_S", "th 音", 7, 0.4f, "sink → think")),
        selectedType = "TH_S",
        blindRecords = listOf(
            BlindSpotRecordUi(
                id = "t1", confusionType = "TH_S", wrong = "sink", correct = "think",
                count = 5, context = "I think so.", mediaItemId = "m1",
                clipStartMs = 12_300, clipEndMs = 13_100, mediaName = "lecture_01.mp4",
            ),
        ),
        onSortChange = {},
        onWordClick = {},
        onJump = { _, _ -> },
        onTypeClick = {},
        onRefresh = {},
        initialTab = 1,
    )
}
