package com.vidlingo.feature.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.Log
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.vidlingo.core.database.Folder
import com.vidlingo.core.database.MediaItem
import com.vidlingo.core.database.PlantCollection
import com.vidlingo.core.database.PlantState
import com.vidlingo.core.database.MediaSourceType
import com.vidlingo.core.media.NetworkUrlPolicy
import com.vidlingo.core.storage.XpManager
import com.vidlingo.core.storage.XpState
import com.vidlingo.core.ui.CoverTransition.sharedCover
import com.vidlingo.core.ui.MorningMistBackground
import com.vidlingo.core.ui.theme.VidLingoColors
import com.vidlingo.core.ui.pressScale
import com.vidlingo.core.ui.compactHit
import com.vidlingo.feature.garden.GreenhouseDialog
import com.vidlingo.feature.garden.PlantCanvas
import com.vidlingo.feature.garden.PlantDialog
import com.vidlingo.core.ui.warmOutlinedFieldColors
import com.vidlingo.core.ui.VidLingoTheme
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext

/** v1.4 视觉语言 + 主题感知：浅/深由 VidLingoTheme 的 colorScheme 决定。 */
private object V14 {
    @Composable fun bg() = androidx.compose.material3.MaterialTheme.colorScheme.background
    @Composable fun surface() = androidx.compose.material3.MaterialTheme.colorScheme.surface
    @Composable fun text() = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
    @Composable fun sub() = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
    @Composable fun chip() = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant
    @Composable fun primary() = androidx.compose.material3.MaterialTheme.colorScheme.primary
    @Composable fun primarySoft() = androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer
    @Composable fun amber() = androidx.compose.material3.MaterialTheme.colorScheme.secondary
    @Composable fun leaf() = Color(0xFF8FBC8F)
    val Green = Color(0xFF6B8E23)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaLibraryScreen(
    items: List<MediaItem>,
    onImportClick: () -> Unit,
    onOpen: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    asrMediaIds: Set<String> = emptySet(),
    folders: List<Folder> = emptyList(),
    selectedFolderId: String? = null,
    visibleItems: List<MediaItem> = items,
    recentItem: MediaItem? = null,
    xpState: XpState = XpState(),
    plant: PlantState? = null,
    collection: List<PlantCollection> = emptyList(),
    gardenMessage: String = "今天你灌溉了我",
    onWaterPlant: () -> Unit = {},
    onSelectFolder: (String?) -> Unit = {},
    onCreateFolder: (String) -> Unit = {},
    onDeleteFolder: (Folder) -> Unit = {},
    onMoveToFolder: (MediaItem, String?) -> Unit = { _, _ -> },
    onDeleteMedia: (MediaItem) -> Unit = {},
    onImportNetwork: (String, String) -> Unit = { _, _ -> },
    invalidMedia: List<MediaItem> = emptyList(),
    onDismissInvalidMedia: () -> Unit = {},
    onRebindMedia: (MediaItem, Uri) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    var showGoalSheet by remember { mutableStateOf(false) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var showImportSheet by remember { mutableStateOf(false) }
    var showNetworkDialog by remember { mutableStateOf(false) }
    var networkUrl by remember { mutableStateOf("") }
    var networkName by remember { mutableStateOf("") }
    // v3.4.2：非法直链时输入框红色警示；点击输入框或改动文字即清除。
    var networkUrlInvalid by remember { mutableStateOf(false) }
    var longPressed by remember { mutableStateOf<MediaItem?>(null) }
    var folderToDelete by remember { mutableStateOf<Folder?>(null) }
    var moveTarget by remember { mutableStateOf<MediaItem?>(null) }
    var showPlantDialog by remember { mutableStateOf(false) }
    var showGreenhouse by remember { mutableStateOf(false) }

    Box(
        modifier
            .fillMaxSize()
            .background(V14.bg())
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        MorningMistBackground(Modifier.matchParentSize())
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("绿洲", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = V14.text(), modifier = Modifier.weight(1f))
                Box(
                    Modifier
                        .compactHit()
                        .clickable { showImportSheet = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(42.dp)
                            .shadow(8.dp, CircleShape, ambientColor = VidLingoColors.ShadowWarm, spotColor = VidLingoColors.ShadowCool)
                            .clip(CircleShape)
                            .background(V14.primary())
                            .pressScale(),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Add, contentDescription = "导入视频", tint = Color.White, modifier = Modifier.size(20.dp)) }
                }
            }

            Spacer(Modifier.height(16.dp))
            PlantGrowthCard(
                plant = plant,
                xpState = xpState,
                onPlantClick = { showPlantDialog = true },
                onGoalClick = { showGoalSheet = true },
            )

            // v3.5.2：顶部「绿洲」标题 + 今日目标卡片固定；下方内容单独滚动。
            Spacer(Modifier.height(12.dp))
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
            if (recentItem != null) {
                ContinueWatchingCard(recentItem, onClick = { onOpen(recentItem) })
            } else {
                WelcomeCard(onImportClick)
            }

            Spacer(Modifier.height(20.dp))
            Text("全部视频", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = V14.text())
            Spacer(Modifier.height(10.dp))
            CategoryRow(
                folders = folders,
                selectedId = selectedFolderId,
                onSelect = onSelectFolder,
                onCreate = { showCreateSheet = true },
                onDeleteFolder = { folderToDelete = it },
            )
            Spacer(Modifier.height(12.dp))

            // 视频网格：两列等宽；奇数行末位补位，避免单个视频被 weight(1f) 撑满整行。
            AnimatedVisibility(
                visible = true,
                enter = fadeIn(tween(220)),
            ) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    visibleItems.chunked(2).forEach { row ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            row.forEach { video ->
                                Box(Modifier.weight(1f)) {
                                    VideoGridCard(
                                        video = video,
                                        subtitleLabel = subtitleLabel(video, asrMediaIds),
                                        onClick = { onOpen(video) },
                                        onLongClick = { longPressed = video },
                                    )
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
            } // 滚动 Column
        }
    }

    if (showImportSheet) {
        ImportSheet(
            onDismiss = { showImportSheet = false },
            onLocal = { showImportSheet = false; onImportClick() },
            onNetwork = { showImportSheet = false; showNetworkDialog = true },
        )
    }
    if (showNetworkDialog) {
        NetworkImportDialog(
            url = networkUrl,
            name = networkName,
            urlInvalid = networkUrlInvalid,
            onUrlChange = { networkUrl = it; networkUrlInvalid = false },
            onNameChange = { networkName = it },
            onClearUrlError = { networkUrlInvalid = false },
            onDismiss = { showNetworkDialog = false; networkUrlInvalid = false },
            onConfirm = { url, name ->
                when (NetworkUrlPolicy.validate(url)) {
                    NetworkUrlPolicy.Result.InvalidScheme -> {
                        networkUrlInvalid = true
                        Toast.makeText(context, "请输入 http/https 视频直链", Toast.LENGTH_SHORT).show()
                    }
                    NetworkUrlPolicy.Result.BlockedHost -> {
                        networkUrlInvalid = true
                        Toast.makeText(context, "仅支持视频直链，请使用 Alist 等工具转换后填入。", Toast.LENGTH_SHORT).show()
                    }
                    NetworkUrlPolicy.Result.Valid -> {
                        onImportNetwork(url, name)
                        networkUrl = ""
                        networkName = ""
                        networkUrlInvalid = false
                        showNetworkDialog = false
                    }
                }
            },
        )
    }
    if (showPlantDialog && plant != null) {
        PlantDialog(
            plant = plant,
            todayXp = xpState.todayXp,
            message = gardenMessage,
            onDismiss = { showPlantDialog = false },
            onWater = onWaterPlant,
            onOpenCollection = { showPlantDialog = false; showGreenhouse = true },
        )
    }
    if (showGreenhouse) {
        GreenhouseDialog(collection = collection, onDismiss = { showGreenhouse = false })
    }
    if (showGoalSheet) GoalSheet(xpState, onDismiss = { showGoalSheet = false })
    if (showCreateSheet) {
        CreateFolderSheet(
            onDismiss = { showCreateSheet = false },
            onCreate = { name -> onCreateFolder(name); showCreateSheet = false },
        )
    }
    folderToDelete?.let { folder ->
        AlertDialog(
            onDismissRequest = { folderToDelete = null },
            title = { Text("删除分类") },
            text = { Text("删除「${folder.name}」？该分类下的视频会变为未分类，视频文件不会被删除。") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteFolder(folder)
                    folderToDelete = null
                }) { Text("删除", color = VidLingoColors.Amber) }
            },
            dismissButton = { TextButton(onClick = { folderToDelete = null }) { Text("取消") } },
        )
    }
    longPressed?.let { target ->
        ActionSheet(
            item = target,
            folders = folders,
            onDismiss = { longPressed = null },
            onMove = { moveTarget = target; longPressed = null },
            onDelete = { onDeleteMedia(target); longPressed = null },
        )
    }
    moveTarget?.let { target ->
        MoveSheet(
            item = target,
            folders = folders,
            onDismiss = { moveTarget = null },
            onPick = { folderId -> onMoveToFolder(target, folderId); moveTarget = null },
        )
    }
    if (invalidMedia.isNotEmpty()) {
        val rebindLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) onRebindMedia(invalidMedia.first(), uri)
        }
        AlertDialog(
            onDismissRequest = onDismissInvalidMedia,
            title = { Text("视频文件需要重新绑定") },
            text = {
                Text(
                    "检测到 ${invalidMedia.size} 个视频无法访问（换机或授权失效）。" +
                        "重新选择「${invalidMedia.first().displayName}」，学习进度会保留。"
                )
            },
            confirmButton = {
                TextButton(onClick = { rebindLauncher.launch(arrayOf("video/*")) }) { Text("重新绑定") }
            },
            dismissButton = { TextButton(onClick = onDismissInvalidMedia) { Text("稍后") } },
        )
    }
}

@Composable
private fun PlantGrowthCard(
    plant: PlantState?,
    xpState: XpState,
    onPlantClick: () -> Unit,
    onGoalClick: () -> Unit,
) {
    val progress = (xpState.todayXp.toFloat() / XpManager.DAILY_GOAL_XP).coerceIn(0f, 1f)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(V14.surface())
            .clickable(onClick = onGoalClick)
            .pressScale()
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // v3.5.3：按反馈恢复「花朵」图标（不用叶子代替）；48dp 透明命中区保留，视觉紧凑。
        Box(
            Modifier.compactHit().clickable(onClick = onPlantClick).pressScale(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.LocalFlorist,
                contentDescription = "我的花园",
                tint = V14.primary(),
                modifier = Modifier.size(30.dp),
            )
        }
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "今日目标：${xpState.todayXp} / ${XpManager.DAILY_GOAL_XP} XP",
                fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = V14.text(),
            )
            Spacer(Modifier.height(5.dp))
            Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(3.dp)).background(V14.chip())) {
                Box(Modifier.fillMaxWidth(progress).fillMaxHeight()) {
                    Box(
                        Modifier.fillMaxWidth().fillMaxHeight().clip(RoundedCornerShape(3.dp))
                            .background(Brush.horizontalGradient(listOf(V14.leaf(), V14.primary()))),
                    )
                    val dropColor = V14.primary()
                    if (progress > 0.01f) {
                        Canvas(Modifier.size(8.dp).align(Alignment.CenterEnd)) {
                            val canvasSize = this.size
                            drawCircle(
                                dropColor,
                                radius = canvasSize.minDimension * 0.38f,
                                center = Offset(canvasSize.width * 0.5f, canvasSize.height * 0.58f),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text("💧 ${plant?.waterDrops ?: 0}", fontSize = 11.sp, color = V14.primary())
            Text("🔥 ${xpState.streakDays} 天", fontSize = 10.sp, color = V14.amber())
        }
    }
}

@Composable
private fun ContinueWatchingCard(item: MediaItem, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(150.dp)
            .shadow(16.dp, RoundedCornerShape(24.dp), ambientColor = VidLingoColors.ShadowWarm, spotColor = VidLingoColors.ShadowCool)
            .clip(RoundedCornerShape(24.dp))
            .sharedCover(item.id)
            .clickable(onClick = onClick)
            .pressScale(),
    ) {
        Thumbnail(item, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000), Color(0xCC000000)))))
        Box(
            Modifier.align(Alignment.TopStart).padding(16.dp).clip(RoundedCornerShape(50))
                .background(Color.White.copy(0.18f)).padding(horizontal = 10.dp, vertical = 4.dp),
        ) { Text("继续学习", fontSize = 11.sp, color = Color.White) }
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
            Text(item.displayName, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            val remain = (item.durationMs - item.lastPositionMs).coerceAtLeast(0)
            Text("剩余 ${durationLabel(remain)}  ·  已学 ${progressPercent(item)}%", fontSize = 12.sp, color = Color.White.copy(0.78f))
        }
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(2.dp).background(Color.White.copy(0.28f))) {
            Box(Modifier.fillMaxWidth(progressPercent(item) / 100f).fillMaxHeight()
                .background(Brush.horizontalGradient(listOf(V14.leaf(), V14.primary()))))
        }
    }
}

@Composable
private fun WelcomeCard(onImportClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(V14.chip(), V14.surface()))),
    ) {
        Column(Modifier.align(Alignment.CenterStart).padding(20.dp)) {
            Text("欢迎来到 Fern", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = V14.text())
            Spacer(Modifier.height(8.dp))
            Text("导入第一个视频，开始沉浸式学习", fontSize = 13.sp, color = V14.sub())
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(V14.primary()).clickable(onClick = onImportClick)
                    .pressScale()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) { Text("导入视频", fontSize = 12.sp, color = Color.White) }
        }
        Icon(Icons.Rounded.PlayArrow, null, tint = V14.primary().copy(0.20f),
            modifier = Modifier.align(Alignment.TopEnd).size(96.dp).padding(12.dp))
    }
}

@Composable
private fun CategoryRow(
    folders: List<Folder>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    onCreate: () -> Unit,
    onDeleteFolder: (Folder) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { CategoryChip("全部", selectedId == null, onClick = { onSelect(null) }) }
            item {
                CategoryChip(
                    "未分类",
                    selectedId == FOLDER_UNCATEGORIZED,
                    onClick = { onSelect(FOLDER_UNCATEGORIZED) },
                )
            }
            lazyItems(folders, key = { it.id }) { folder ->
                CategoryChip(
                    label = folder.name,
                    selected = selectedId == folder.id,
                    onClick = { onSelect(folder.id) },
                    onLongClick = { onDeleteFolder(folder) },
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.compactHit().clickable(onClick = onCreate),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(V14.chip()).pressScale(),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Add, null, tint = V14.primary(), modifier = Modifier.size(18.dp)) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    // v3.5.2：透明命中区 48dp，视觉胶囊压到约 32dp 高。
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
                .clip(RoundedCornerShape(50))
                .background(if (selected) V14.primarySoft() else Color.Transparent)
                .pressScale()
                .padding(horizontal = 12.dp, vertical = 5.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (selected) Icons.Rounded.Check else Icons.Rounded.Eco,
                    contentDescription = if (selected) "已选中" else null,
                    tint = if (selected) V14.primary() else V14.sub().copy(alpha = 0.7f),
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(3.dp))
                Text(label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) V14.primary() else V14.sub().copy(alpha = 0.85f))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VideoGridCard(
    video: MediaItem,
    subtitleLabel: Pair<Color, String>,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(16.dp))
                .sharedCover(video.id)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick).pressScale(),
        ) {
            Thumbnail(video, Modifier.fillMaxSize())
            Box(
                Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(0.55f)).padding(horizontal = 7.dp, vertical = 3.dp),
            ) { Text(durationLabel(video.durationMs), fontSize = 10.sp, color = Color.White) }
        }
        Spacer(Modifier.height(8.dp))
        Text(video.displayName, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            color = V14.text(), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(7.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(5.dp).clip(CircleShape).background(subtitleLabel.first))
        }
    }
}

@Composable
private fun subtitleLabel(item: MediaItem, asrIds: Set<String>): Pair<Color, String> = when {
    item.subtitleTrackId != null -> V14.Green to "双语字幕"
    item.id in asrIds -> V14.amber() to "ASR生成"
    else -> V14.sub() to "无字幕"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportSheet(
    onDismiss: () -> Unit,
    onLocal: () -> Unit,
    onNetwork: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = V14.surface()) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp).navigationBarsPadding()) {
            Text("导入视频", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = V14.text())
            Spacer(Modifier.height(16.dp))
            SheetAction(Icons.Rounded.Movie, "导入本地视频", onLocal)
            SheetAction(Icons.Rounded.Link, "导入网络链接", onNetwork)
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun NetworkImportDialog(
    url: String,
    name: String,
    urlInvalid: Boolean,
    onUrlChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onClearUrlError: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    // v3.4.2：键盘弹起时弹窗整体上移，输入框与底部按钮始终可见。
    val urlFocus = remember { MutableInteractionSource() }
    LaunchedEffect(urlFocus) {
        urlFocus.interactions.collect { interaction ->
            // Press 覆盖「已聚焦时再次点击」；Focus 覆盖首次点击获焦。
            if (interaction is FocusInteraction.Focus || interaction is PressInteraction.Press) {
                onClearUrlError()
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.imePadding(),
        containerColor = V14.surface(),
        title = { Text("网络视频直链", color = V14.text()) },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { onUrlChange(it); onClearUrlError() },
                    label = { Text("视频 URL（.mp4 / .m3u8）") },
                    singleLine = true,
                    isError = urlInvalid,
                    supportingText = if (urlInvalid) {
                        { Text("链接无效：请输入 http/https 视频直链", fontSize = 11.sp) }
                    } else {
                        null
                    },
                    colors = warmOutlinedFieldColors(),
                    interactionSource = urlFocus,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    label = { Text("视频名称") },
                    singleLine = true,
                    colors = warmOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "仅支持公开 HTTP/HTTPS 直链；网盘链接请先用 Alist 转换。",
                    fontSize = 11.sp,
                    color = V14.sub(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(url, name) },
                enabled = url.isNotBlank(),
                modifier = Modifier.pressScale(),
            ) {
                Text("导入", color = V14.primary())
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.pressScale()) {
                Text("取消", color = V14.sub())
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoalSheet(xpState: XpState, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = V14.surface()) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp).navigationBarsPadding()) {
            Text("打卡日历", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = V14.text())
            Spacer(Modifier.height(6.dp))
            Text("🔥 连续学习 ${xpState.streakDays} 天", fontSize = 12.sp, color = V14.sub())
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("一", "二", "三", "四", "五", "六", "日").forEach { Text(it, fontSize = 11.sp, color = V14.sub()) }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                repeat(7) { index ->
                    val filled = index < xpState.streakDays.coerceAtMost(7)
                    LeafDay(filled, index, Modifier.size(34.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("今日 ${xpState.todayXp} / ${XpManager.DAILY_GOAL_XP} XP · 继续保持", fontSize = 12.sp, color = V14.text())
            Spacer(Modifier.height(28.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateFolderSheet(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = V14.surface()) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp).navigationBarsPadding()) {
            Text("新建分类", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = V14.text())
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("分类名称") },
                singleLine = true,
                colors = warmOutlinedFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = { onCreate(name) },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = V14.primary()),
            ) { Text("创建") }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActionSheet(
    item: MediaItem,
    folders: List<Folder>,
    onDismiss: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = V14.surface()) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp).navigationBarsPadding()) {
            Text(item.displayName, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = V14.text(),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(16.dp))
            SheetAction(Icons.Rounded.DriveFileMove, "移动到分类") { onMove() }
            SheetAction(Icons.Rounded.DeleteOutline, "删除视频") { onDelete() }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun SheetAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).pressScale().padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = V14.primary(), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, fontSize = 14.sp, color = V14.text())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoveSheet(
    item: MediaItem,
    folders: List<Folder>,
    onDismiss: () -> Unit,
    onPick: (String?) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = V14.surface()) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp).navigationBarsPadding()) {
            Text("移动到分类", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = V14.text())
            Spacer(Modifier.height(12.dp))
            SheetChoice("未分类", item.folderId == null) { onPick(null) }
            folders.forEach { folder ->
                SheetChoice(folder.name, item.folderId == folder.id) { onPick(folder.id) }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun SheetChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (selected) V14.primarySoft() else Color.Transparent)
            .clickable(onClick = onClick).pressScale().padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Text(label, fontSize = 14.sp, color = if (selected) V14.primary() else V14.text())
    }
}

@Composable
private fun Thumbnail(item: MediaItem, modifier: Modifier = Modifier) {
    if (item.sourceType == MediaSourceType.NETWORK) {
        // 网络视频不做首帧探测：直接给云端占位，避免「加载中」闪烁。
        Box(modifier.background(V14.chip()), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.CloudQueue, contentDescription = null, tint = V14.primary().copy(alpha = 0.55f), modifier = Modifier.size(40.dp))
        }
        return
    }
    val context = LocalContext.current
    var bitmap by remember(item.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.uri) {
        bitmap = withContext(Dispatchers.IO) { firstFrame(context, item.uri) }
    }
    if (bitmap != null) {
        Image(bitmap!!.asImageBitmap(), contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop)
    } else if (isAudioOnly(item.displayName)) {
        // 音符只给 wav/mp3 等纯音频；mp4 绝不再误降级成音符。
        Box(modifier.background(V14.chip()), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = V14.sub(), modifier = Modifier.size(36.dp))
        }
    } else {
        // 视频首帧偶发不可用时的优雅占位：暖色渐变 + 文件名首字母。
        Box(
            modifier.background(Brush.linearGradient(listOf(V14.chip(), V14.primarySoft()))),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                item.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "播放",
                fontSize = 36.sp,
                fontWeight = FontWeight.SemiBold,
                color = V14.primary().copy(alpha = 0.55f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun isAudioOnly(name: String): Boolean =
    listOf(".wav", ".mp3", ".m4a", ".aac", ".flac", ".ogg").any { name.endsWith(it, ignoreCase = true) }

private fun firstFrame(context: Context, uriString: String): Bitmap? {
    val uri = uriString.toUri()

    // v1.7 根治：SAF content:// 用 FileDescriptor 最稳，先走这条，再回退 Context Uri。
    var pfd: android.os.ParcelFileDescriptor? = null
    val pfdRetriever = MediaMetadataRetriever()
    try {
        pfd = context.contentResolver.openFileDescriptor(uri, "r")
        if (pfd != null) {
            pfdRetriever.setDataSource(pfd.fileDescriptor)
            val bitmap = extractFrame(pfdRetriever)
            if (bitmap != null) {
                Log.d(THUMB_TAG, "firstFrame ok via FileDescriptor: $uriString")
                return bitmap
            }
        }
    } catch (e: Exception) {
        Log.w(THUMB_TAG, "FileDescriptor extract failed: ${e.message}")
    } finally {
        runCatching { pfdRetriever.release() }
        runCatching { pfd?.close() }
    }

    val uriRetriever = MediaMetadataRetriever()
    return try {
        uriRetriever.setDataSource(context, uri)
        val bitmap = extractFrame(uriRetriever)
        if (bitmap == null) Log.w(THUMB_TAG, "all frame attempts failed: $uriString")
        bitmap
    } catch (e: Exception) {
        Log.w(THUMB_TAG, "Uri extract failed: ${e.message}")
        null
    } finally {
        runCatching { uriRetriever.release() }
    }
}

private fun extractFrame(retriever: MediaMetadataRetriever): Bitmap? {
    val attempts = listOf(
        "closestSync@0" to { retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) },
        "closestSync@1s" to { retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) },
        "closest@any" to { retriever.getFrameAtTime(-1L, MediaMetadataRetriever.OPTION_CLOSEST) },
        "scaled@0" to { retriever.getScaledFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 480, 270) },
    )
    attempts.forEach { (name, attempt) ->
        val bitmap = runCatching { attempt() }.getOrNull()
        if (bitmap != null) {
            Log.d(THUMB_TAG, "frame extracted via $name (${bitmap.width}x${bitmap.height})")
            return bitmap
        }
    }
    return null
}

private const val THUMB_TAG = "VidLingoThumb"

private fun durationLabel(durationMs: Long): String {
    val total = (durationMs / 1000L).coerceAtLeast(0L)
    return "%02d:%02d".format(total / 60, total % 60)
}

private fun progressPercent(item: MediaItem): Int =
    if (item.durationMs > 0) (item.lastPositionMs * 100f / item.durationMs).toInt().coerceIn(0, 100) else 0

@Preview(widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun MediaLibraryPreview() {
    val fake = MediaItem(uri = "content://media/1", displayName = "lecture_01.mp4",
        durationMs = 600_000, lastPositionMs = 120_000, lastPlayedAt = System.currentTimeMillis())
    VidLingoTheme {
        MediaLibraryScreen(
            items = listOf(fake), visibleItems = listOf(fake), recentItem = fake,
            xpState = XpState(todayXp = 12, streakDays = 5, lastStudyDate = "2026-11-27"),
            onImportClick = {}, onOpen = {},
        )
    }
}
