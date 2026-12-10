package com.vidlingo.feature.vocabulary

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Eco
import com.vidlingo.core.ui.LocalIsDarkTheme
import com.vidlingo.core.ui.VidLingoTheme
import com.vidlingo.core.ui.compactHit
import com.vidlingo.core.ui.pressScale
import com.vidlingo.core.ui.soft.LocalSoftPalette
import com.vidlingo.core.ui.soft.SoftPill
import com.vidlingo.core.ui.soft.SoftTheme
import com.vidlingo.core.ui.theme.SoftTactile

/** v3.9 Soft Tactile 生词本；盲区 Tab 用 slot 复用 BlindSpotScreen。 */
@Composable
fun SoftVocabularyScreen(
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
    blindContent: (@Composable () -> Unit)? = null,
) {
    SoftTheme(isDark = LocalIsDarkTheme.current) {
        val palette = LocalSoftPalette.current
        var tab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab) }
        LaunchedEffect(tab) { onRefresh() }

        Column(
            modifier
                .fillMaxSize()
                .background(palette.canvas)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SoftTab("生词本", tab == 0, Modifier.weight(1f)) { tab = 0 }
                SoftTab("听力盲区", tab == 1, Modifier.weight(1f)) { tab = 1 }
            }

            if (tab == 0) {
                Text(summary, color = palette.textSecondary, fontSize = 12.sp)
                var sortOpen by remember { mutableStateOf(false) }
                Box {
                    SoftPill(
                        text = "排序：${sort.label}",
                        modifier = Modifier
                            .compactHit()
                            .clickable { sortOpen = true }
                            .pressScale(),
                    )
                    DropdownMenu(
                        expanded = sortOpen,
                        onDismissRequest = { sortOpen = false },
                        containerColor = palette.card,
                    ) {
                        WordSortMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text(mode.label, color = palette.textPrimary, fontSize = 12.sp) },
                                onClick = { onSortChange(mode); sortOpen = false },
                            )
                        }
                    }
                }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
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
                                        .background(palette.card),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Eco, null, tint = palette.growth, modifier = Modifier.size(44.dp))
                                }
                                Text("还没有生词，去视频里点句收藏吧", color = palette.textSecondary, fontSize = 13.sp)
                            }
                        }
                    }
                    items(words, key = { it.word }) { word ->
                        SoftWordCard(
                            word = word,
                            onClick = { onWordClick(word.word) },
                            onJump = { onJump(word.lastMediaItemId, word.lastStartMs) },
                        )
                    }
                }
            } else if (blindContent != null) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { blindContent() }
            } else {
                Text(headline, color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SoftTab(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val palette = LocalSoftPalette.current
    val shape = RoundedCornerShape(SoftTactile.RadiusButton)
    Box(
        modifier
            .height(40.dp)
            .shadow(
                if (selected) 0.dp else 6.dp,
                shape,
                ambientColor = if (selected) palette.pressedAmbient else palette.raisedAmbient,
                spotColor = if (selected) palette.pressedSpot else palette.raisedSpot,
            )
            .clip(shape)
            .background(palette.card)
            .clickable(onClick = onClick)
            .pressScale(),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (selected) palette.growth else palette.textSecondary, fontSize = 13.sp)
    }
}

@Composable
private fun SoftWordCard(
    word: VocabularyWordItem,
    onClick: () -> Unit,
    onJump: () -> Unit,
) {
    val palette = LocalSoftPalette.current
    val shape = RoundedCornerShape(SoftTactile.RadiusCard)
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .shadow(
                8.dp,
                shape,
                ambientColor = palette.raisedAmbient,
                spotColor = palette.raisedSpot,
            )
            .clip(shape)
            .background(palette.card)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(palette.canvas),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    word.word.firstOrNull()?.uppercaseChar()?.toString().orEmpty(),
                    style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                    color = palette.growth,
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .clickable { onClick() },
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(word.word, style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold), color = palette.textPrimary)
                Text(
                    SoftVocabularyPolicy.meaningLine(word.ipa, word.meaning),
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    SoftVocabularyPolicy.occurrenceLine(word.mediaCount, word.totalCount),
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                )
                Text(
                    SoftVocabularyPolicy.reviewLine(word.hasCard, word.reps, formatDueShort(word.dueAt ?: 0L)),
                    color = if (word.hasCard) palette.growth else palette.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "最后：${word.lastMediaName} ${formatTime(word.lastStartMs)}",
                    color = palette.textSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "跳转",
                        color = palette.growth,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .compactHit()
                            .clickable(enabled = word.lastMediaItemId.isNotBlank()) { onJump() }
                            .pressScale(),
                    )
                    Text(
                        "详情",
                        color = palette.textSecondary,
                        fontSize = 11.sp,
                        modifier = Modifier.compactHit().clickable { onClick() }.pressScale(),
                    )
                }
            }
        }
    }
}

private fun sampleWord() = VocabularyWordItem(
    word = "resilient",
    meaning = "有韧性的；能快速恢复的",
    ipa = "/rɪˈzɪliənt/",
    pos = "adj.",
    mediaCount = 3,
    totalCount = 7,
    touchedAt = 0L,
    lastStartMs = 12_000L,
    lastMediaItemId = "m1",
    lastMediaName = "TED · How to learn",
    dueAt = 0L,
    reps = 2,
)

@Preview(name = "Soft Vocabulary Dark", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun SoftVocabularyDarkPreview() {
    VidLingoTheme {
        SoftTheme(isDark = true) {
            SoftVocabularyScreen(
                words = listOf(sampleWord(), sampleWord().copy(word = "nuanced", meaning = "细腻的")),
                summary = "128 词 · 盲区 12",
                sort = WordSortMode.FREQUENCY,
                headline = "听力盲区",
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
    }
}

@Preview(name = "Soft Vocabulary Light", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun SoftVocabularyLightPreview() {
    VidLingoTheme {
        SoftTheme(isDark = false) {
            SoftVocabularyScreen(
                words = listOf(sampleWord()),
                summary = "128 词 · 盲区 12",
                sort = WordSortMode.FREQUENCY,
                headline = "听力盲区",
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
    }
}
