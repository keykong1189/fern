package com.vidlingo.feature.media

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidlingo.core.ui.VidLingoTheme
import com.vidlingo.core.ui.WindowSize
import com.vidlingo.core.ui.compactHit
import com.vidlingo.core.ui.rememberWindowSize
import com.vidlingo.core.ui.soft.LocalSoftPalette
import com.vidlingo.core.ui.soft.SoftCard
import com.vidlingo.core.ui.soft.SoftLayoutPolicy
import com.vidlingo.core.ui.soft.SoftLeafMark
import com.vidlingo.core.ui.soft.SoftPill
import com.vidlingo.core.ui.soft.SoftTheme
import com.vidlingo.core.ui.theme.SoftTactile

/** Phase 2 预览数据；接线时由 ViewModel 状态转换而来。 */
data class SoftVideoItem(
    val id: String,
    val title: String,
    val detail: String,
    val progress: Float = 0f,
    val landscape: Boolean = true,
    val coverStart: Color = Color.Unspecified,
    val coverEnd: Color = Color.Unspecified,
    /** 由调用方提供真实缩略图（含 SAF 授权与共享转场）；null 时用色板渐变占位。 */
    val thumbnail: (@Composable (Modifier) -> Unit)? = null,
)

data class SoftFolderItem(val id: String?, val name: String)

data class SoftHomeUiState(
    val greeting: String = "早上好，继续生长",
    val day: Int? = 12,
    val learnedWords: Int? = 38,
    val goalDone: Int = 3,
    val goalTotal: Int = 5,
    /** 非空时替换默认「再做 N 次复习」副文（接线时传 XP 文案）。 */
    val goalLabel: String = "",
    val streak: Int = 12,
    val drops: Int = 240,
    val folders: List<SoftFolderItem> = emptyList(),
    val selectedFolderId: String? = null,
    val recent: SoftVideoItem? = null,
    val videos: List<SoftVideoItem> = emptyList(),
)

/**
 * v3.9 Soft Tactile 首页内容区。
 *
 * 导航由外层 ResponsiveScaffold 负责，本组件只渲染内容。
 * 所有弹层仍由调用方持有状态，保证接线后原功能不丢。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SoftHomeScreen(
    state: SoftHomeUiState,
    modifier: Modifier = Modifier,
    windowSize: WindowSize = rememberWindowSize(),
    onOpen: (String) -> Unit = {},
    onImport: () -> Unit = {},
    onImportDirect: () -> Unit = onImport,
    onGoal: () -> Unit = {},
    onPlant: () -> Unit = {},
    onSelectFolder: (String?) -> Unit = {},
    onCreateFolder: () -> Unit = {},
    onDeleteFolder: (String) -> Unit = {},
    onLongVideo: (String) -> Unit = {},
) {
    val palette = LocalSoftPalette.current
    val columns = SoftLayoutPolicy.columns(windowSize)
    val remaining = SoftHomePolicy.goalRemaining(state.goalDone, state.goalTotal)

    Box(modifier.fillMaxSize().background(palette.canvas)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SoftTactile.ScreenPadding)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Spacer(Modifier.height(12.dp))

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SoftLeafMark(size = 46.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        state.greeting,
                        color = palette.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val details = listOfNotNull(
                        state.day?.let { "第 $it 天" },
                        state.learnedWords?.let { "已学会 $it 词" },
                    ).joinToString(" · ")
                    if (details.isNotBlank()) {
                        Text(details, color = palette.textSecondary, fontSize = 12.sp)
                    }
                }
                Box(
                    Modifier.compactHit().clickable { onPlant() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.LocalFlorist,
                        contentDescription = "我的花园",
                        tint = palette.growth,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Box(
                    Modifier
                        .size(44.dp)
                        .shadow(
                            8.dp,
                            CircleShape,
                            ambientColor = palette.raisedAmbient,
                            spotColor = palette.raisedSpot,
                        )
                        .clip(CircleShape)
                        .background(palette.card)
                        .clickable { onImport() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = "导入视频",
                        tint = palette.growth,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            SoftCard(
                title = "今日目标  ${state.goalDone} / ${state.goalTotal}",
                subtitle = state.goalLabel.ifBlank {
                    if (remaining > 0) "再做 $remaining 次复习即可达标" else "今日目标已完成"
                },
                modifier = Modifier.clickable { onGoal() },
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SoftPill("连胜 ${state.streak} 天", palette.bloom)
                SoftPill("水滴 ${state.drops}")
            }

            if (state.recent != null) {
                Text(
                    "继续学习",
                    color = palette.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                SoftVideoCard(
                    item = state.recent,
                    onClick = { onOpen(state.recent.id) },
                    onLongClick = { onLongVideo(state.recent.id) },
                )
            } else if (state.videos.isEmpty()) {
                SoftCard(
                    title = "欢迎来到 Fern",
                    subtitle = "导入第一个视频，开始沉浸式学习",
                    modifier = Modifier.clickable { onImportDirect() },
                )
            }

            Text(
                "全部视频",
                color = palette.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            SoftCategoryRow(
                folders = state.folders,
                selectedId = state.selectedFolderId,
                onSelect = onSelectFolder,
                onCreate = onCreateFolder,
                onDelete = onDeleteFolder,
            )

            SoftHomeGrid(state.videos, columns, onOpen, onLongVideo)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SoftCategoryRow(
    folders: List<SoftFolderItem>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    onCreate: () -> Unit,
    onDelete: (String) -> Unit,
) {
    val palette = LocalSoftPalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SoftCategoryChip("全部", selectedId == null, onClick = { onSelect(null) })
            SoftCategoryChip(
                "未分类",
                selectedId == FOLDER_UNCATEGORIZED,
                onClick = { onSelect(FOLDER_UNCATEGORIZED) },
            )
            folders.forEach { folder ->
                SoftCategoryChip(
                    label = folder.name,
                    selected = selectedId == folder.id,
                    onClick = { onSelect(folder.id) },
                    onLongClick = folder.id?.let { id -> { onDelete(id) } },
                )
            }
        }
        Spacer(Modifier.size(8.dp))
        Box(Modifier.compactHit().clickable { onCreate() }, contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(palette.card)
                    .clickable { onCreate() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Add, null, tint = palette.growth, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SoftCategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val palette = LocalSoftPalette.current
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                } else {
                    Modifier.clickable(onClick = onClick)
                }
            )
            .compactHit(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .shadow(
                    if (selected) 0.dp else 4.dp,
                    shape,
                    ambientColor = if (selected) palette.pressedAmbient else palette.raisedAmbient,
                    spotColor = if (selected) palette.pressedSpot else palette.raisedSpot,
                )
                .clip(shape)
                .background(palette.card)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(
                label,
                color = if (selected) palette.growth else palette.textSecondary,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SoftHomeGrid(
    items: List<SoftVideoItem>,
    columns: Int,
    onOpen: (String) -> Unit,
    onLongVideo: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SoftHomePolicy.rows(items, columns).forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                row.forEach { item ->
                    Box(Modifier.weight(1f)) {
                        SoftVideoCard(
                            item = item,
                            onClick = { onOpen(item.id) },
                            onLongClick = { onLongVideo(item.id) },
                        )
                    }
                }
                repeat(SoftHomePolicy.missingInRow(row.size, columns)) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SoftVideoCard(
    item: SoftVideoItem,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSoftPalette.current
    val radius = SoftHomePolicy.cardRadiusDp().dp
    val shape = RoundedCornerShape(radius)
    val coverShape = RoundedCornerShape(topStart = radius, topEnd = radius, bottomStart = 0.dp, bottomEnd = 0.dp)
    val coverModifier = Modifier
        .fillMaxWidth()
        .height(SoftHomePolicy.coverHeightDp().dp)
        .clip(coverShape)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(SoftHomePolicy.cardHeightDp().dp)
            .shadow(
                10.dp,
                shape,
                ambientColor = palette.raisedAmbient,
                spotColor = palette.raisedSpot,
            )
            .clip(shape)
            .background(palette.card)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        val thumb = item.thumbnail
        if (thumb != null) {
            thumb(coverModifier)
        } else {
            Box(
                coverModifier.background(
                    Brush.verticalGradient(
                        listOf(
                            if (item.coverStart == Color.Unspecified) palette.coverStart else item.coverStart,
                            if (item.coverEnd == Color.Unspecified) palette.coverEnd else item.coverEnd,
                        ),
                    ),
                ),
            ) {
                SoftPill(
                    text = SoftHomePolicy.orientationLabel(item.landscape),
                    tone = if (item.landscape) palette.growth else palette.bloom,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
        Column(
            Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                item.title,
                color = palette.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                item.detail,
                color = palette.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.progress > 0f) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(palette.card),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(item.progress.coerceIn(0f, 1f))
                            .fillMaxSize()
                            .clip(RoundedCornerShape(50))
                            .background(palette.growth),
                    )
                }
            }
        }
    }
}

private fun sampleHomeState() = SoftHomeUiState(
    folders = listOf(SoftFolderItem("f1", "演讲"), SoftFolderItem("f2", "剧集")),
    videos = listOf(
        SoftVideoItem(
            id = "1",
            title = "TED · How to learn",
            detail = "已学 62% · 18 词",
            progress = 0.62f,
            landscape = true,
        ),
        SoftVideoItem(
            id = "2",
            title = "Friends · S1E03",
            detail = "新视频 · 待生成字幕",
            landscape = false,
        ),
        SoftVideoItem(
            id = "3",
            title = "BBC · Ocean",
            detail = "已学 21% · 7 词",
            progress = 0.21f,
            landscape = true,
        ),
    ),
)

@Preview(name = "Soft Home Phone Dark", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun SoftHomePhoneDarkPreview() {
    VidLingoTheme {
        SoftTheme(isDark = true) { SoftHomeScreen(sampleHomeState(), windowSize = WindowSize.COMPACT) }
    }
}

@Preview(name = "Soft Home Phone Light", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun SoftHomePhoneLightPreview() {
    VidLingoTheme {
        SoftTheme(isDark = false) { SoftHomeScreen(sampleHomeState(), windowSize = WindowSize.COMPACT) }
    }
}

@Preview(name = "Soft Home Tablet", showBackground = true, widthDp = 1180, heightDp = 820)
@Composable
private fun SoftHomeTabletPreview() {
    VidLingoTheme {
        SoftTheme(isDark = true) { SoftHomeScreen(sampleHomeState(), windowSize = WindowSize.EXPANDED) }
    }
}

@Preview(name = "Soft Home Phone Landscape", showBackground = true, widthDp = 852, heightDp = 393)
@Composable
private fun SoftHomePhoneLandscapePreview() {
    VidLingoTheme {
        SoftTheme(isDark = true) { SoftHomeScreen(sampleHomeState(), windowSize = WindowSize.EXPANDED) }
    }
}
