package com.vidlingo.feature.player

import android.os.SystemClock
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import com.vidlingo.core.ui.VidLingoTheme
import androidx.compose.foundation.text.ClickableText
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidlingo.core.subtitle.Cue
import com.vidlingo.core.subtitle.SpeakerLabelFormat
import com.vidlingo.core.ui.compactHit
import com.vidlingo.core.ui.pressScale
import com.vidlingo.core.text.SubtitleTextLayout
import com.vidlingo.feature.subtitle.MaskMode
import com.vidlingo.feature.subtitle.SubtitleMasks
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val ChromeGreen = Color(0xFF63C79A)
private val ChromeInk = Color(0xFF111619)
private val ChromeMuted = Color(0xFF98A5A1)
private val ChromeLight = Color(0xFFE7ECEA)

internal fun formatPlayerTime(ms: Long): String {
    val total = (ms.coerceAtLeast(0) / 1000L).toInt()
    return "%02d:%02d".format(total / 60, total % 60)
}

/** 顶栏悬浮层：半透明渐变，不占据视频布局空间。 */
@Composable
fun PlayerTopOverlay(
    title: String,
    onBack: () -> Unit,
    onMenu: () -> Unit,
    onFullscreen: () -> Unit,
    fullscreen: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xD60A0E10), Color(0x000A0E10))))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp).pressScale()) {
            Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            title,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onFullscreen, modifier = Modifier.size(48.dp).pressScale()) {
            Icon(
                if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                contentDescription = if (fullscreen) "退出全屏" else "沉浸全屏",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
        IconButton(onClick = onMenu, modifier = Modifier.size(48.dp).pressScale()) {
            Icon(Icons.Rounded.Menu, contentDescription = "菜单", tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * 悬浮字幕气泡：序号 + 双语，贴在视频画面底部。
 * 文字点击走原有 AI 分析 / 挖空揭示链路；播放工具统一由右上角 ☰ 进入。
 */
@Composable
fun BoxScope.FloatingCueBubble(
    cue: Cue?,
    index: Int,
    maskMode: MaskMode,
    visible: Boolean,
    compact: Boolean = false,
    bottomPadding: Dp = 16.dp,
    /** v3.4：垂直拖动气泡调整悬浮高度，回调 px 增量；拖动后单击文字仍可查词。 */
    onDragOffset: ((Float) -> Unit)? = null,
    /** v3.4.1：点具体英文单词 → 轻量词义浮层；不传时点文字仍走完整分析。 */
    onWordClick: ((String) -> Unit)? = null,
    onAi: () -> Unit,
) {
    if (!visible || cue == null) return
    val display = remember(maskMode, cue) { SubtitleMasks.apply(maskMode, cue) }
    var revealedAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(revealedAt) {
        if (revealedAt > 0L) {
            delay(3_000)
            revealedAt = 0L
        }
    }
    val revealed = SubtitleMasks.revealActive(SystemClock.elapsedRealtime(), revealedAt)
    val enBlurred = SubtitleMasks.blurredEn(maskMode, revealed)
    val zhBlurred = SubtitleMasks.blurredZh(maskMode, revealed)
    val revealMask: () -> Unit = {
        if (maskMode in setOf(MaskMode.BLUR_ZH, MaskMode.BLUR_EN, MaskMode.CLOZE)) {
            revealedAt = SystemClock.elapsedRealtime()
        }
    }
    val reveal: () -> Unit = {
        revealMask()
        onAi()
    }
    // v3.5.5：气泡高度由文字决定——序号与双语横排，拖动柄压成顶部细线，⋮ 移去右上角。
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = bottomPadding)
            .clip(RoundedCornerShape(16.dp))
            // 旧版 0xC4 黑底偏实，压住画面；降到 0x8F 保留文字对比度又能看到画面。
            .background(Color(0x8F000000)),
    ) {
        Row(
            Modifier.padding(start = 12.dp, end = 28.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                "${index + 1}",
                color = Color.White.copy(0.8f),
                fontSize = if (compact) 10.sp else 11.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.width(6.dp))
            // 用户要求：气泡内不显示 S1/S2，说话人信息仍保留在数据层与字幕列表。
            Column(Modifier.weight(1f)) {
            display.en?.let { text ->
                // v3.5.4：原文逐字符保留（数字/标点不再被分词器吃掉），只给真实单词挂 annotation；
                // 句尾数字用 NBSP 与前词绑定，避免 "1." 孤零零掉到下一行。
                val annotated = remember(text) { SubtitleTextLayout.prepare(text) }
                ClickableText(
                    annotated,
                    onClick = { offset ->
                        val token = annotated.getStringAnnotations("word", offset, offset).firstOrNull()?.item
                        if (token != null && onWordClick != null) {
                            revealMask()
                            onWordClick(token)
                        } else {
                            reveal()
                        }
                    },
                    style = TextStyle(
                        color = Color(0xFFE8DDAE),
                        fontSize = if (compact) 13.sp else 14.sp,
                        lineHeight = if (compact) 15.sp else 16.sp,
                        fontStyle = FontStyle.Italic,
                        shadow = Shadow(Color.Black, blurRadius = 4f),
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (enBlurred) Modifier.blur(4.dp) else Modifier,
                )
            }
            display.zh?.let { text ->
                Text(
                    SubtitleTextLayout.normalize(text),
                    color = Color.White,
                    fontSize = if (compact) 12.sp else 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        lineHeight = if (compact) 14.sp else 15.sp,
                        shadow = Shadow(Color.Black, blurRadius = 4f),
                    ),
                    modifier = (if (zhBlurred) Modifier.blur(4.dp) else Modifier).clickable(onClick = reveal),
                )
            }
        }
        }
        // 顶部极细拖动指示线：视觉只有 4dp，命中区 ≥48dp，否则手指根本点不中。
        if (onDragOffset != null) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .compactHit()
                    .width(48.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { _, dragAmount ->
                            onDragOffset(-dragAmount)
                        }
                    },
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(
                    Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(0.35f)),
                )
            }
        }
    }
}

/**
 * 底部三层控制区：句级控制 / 进度时间 / 学习工具。
 * 两种布局共用，保证小鹦式对称排布与纯沉浸体验。
 */
@Composable
fun PlayerControlDeck(
    currentMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    speed: Float,
    singleCueLoop: Boolean,
    abLoopActive: Boolean,
    onRecord: () -> Unit,
    onPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onScrubStart: (Long) -> Unit,
    onScrubEnd: (Long) -> Unit,
    onSingleCueLoop: () -> Unit,
    onAbLoop: () -> Unit,
    onSkipBlank: () -> Unit,
    onSubtitleMode: () -> Unit,
    onMask: () -> Unit,
    onSpeed: () -> Unit,
    modifier: Modifier = Modifier,
    compactTools: Boolean = false,
    /** v3.1：非 null 时在末行显示常驻「字幕列表」入口（竖屏短视频用）。 */
    onSubtitleList: (() -> Unit)? = null,
    /** v3.5：数据流向提示插槽，渲染在控制台上方，避免与底部控件重叠。 */
    overheadNotice: (@Composable () -> Unit)? = null,
    currentMask: MaskMode = MaskMode.NONE,
    onMaskSelect: (MaskMode) -> Unit = {},
    /** 首行常驻「对齐字幕」入口（替换原设置按钮）；用户只在读到不准那句时点一次。 */
    onAlign: () -> Unit = {},
    alignActive: Boolean = false,
) {
    var maskMenuExpanded by remember { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0x00111619), Color(0xF6111619), Color(0xFF111619))))
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
    ) {
        if (overheadNotice != null) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                overheadNotice()
            }
            Spacer(Modifier.height(6.dp))
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DeckIcon(Icons.Rounded.Mic, "录音/跟读", onRecord)
            DeckIcon(Icons.Rounded.SkipPrevious, "上一句", onPrev)
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(ChromeGreen)
                    .clickable(onClick = onTogglePlay)
                    .pressScale(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "播放暂停",
                    tint = ChromeInk,
                    modifier = Modifier.size(24.dp),
                )
            }
            DeckIcon(Icons.Rounded.SkipNext, "下一句", onNext)
            DeckIcon(Icons.Rounded.AutoFixHigh, "对齐字幕", onAlign, active = alignActive)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(formatPlayerTime(currentMs), color = ChromeMuted, fontSize = 10.sp)
            val fraction = if (durationMs > 0) (currentMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
            Box(
                Modifier
                    .weight(1f)
                    .height(48.dp)
                    // v3.2：两端留 48dp，99% 位置远离系统侧滑返回手势区，避免拖动被系统吞掉。
                    .padding(horizontal = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0x4DFFFFFF)),
                ) {
                    Box(Modifier.fillMaxWidth(fraction).fillMaxSize().background(ChromeGreen)) {
                        Box(
                            Modifier
                                .align(Alignment.CenterEnd)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                        )
                    }
                }
                // v3.2 P0：视觉细条仅 3dp，但命中区扩到 48dp；拖动终点也兜底 seek。
                val lastX = remember { mutableFloatStateOf(0f) }
                Box(
                    Modifier.fillMaxSize()
                        .pointerInput(durationMs) {
                            detectTapGestures { offset ->
                                onSeekTo(PlaybackControlPolicy.seekPosition(offset.x, size.width.toFloat(), durationMs))
                            }
                        }
                        .pointerInput(durationMs) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    lastX.floatValue = offset.x
                                    onScrubStart(PlaybackControlPolicy.seekPosition(offset.x, size.width.toFloat(), durationMs))
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    lastX.floatValue = change.position.x
                                    onSeekTo(
                                        PlaybackControlPolicy.seekPosition(lastX.floatValue, size.width.toFloat(), durationMs),
                                    )
                                },
                                onDragEnd = {
                                    onScrubEnd(
                                        PlaybackControlPolicy.seekPosition(lastX.floatValue, size.width.toFloat(), durationMs),
                                    )
                                },
                            )
                        },
                )
            }
            Text(formatPlayerTime(durationMs), color = ChromeMuted, fontSize = 10.sp)
        }
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 末行工具统一用短中文说明，每项 64dp 起；超大字体/多项时横向滚动，不再挤成一团。
            DeckTool(Icons.Rounded.Repeat, "单句循环", onSingleCueLoop, singleCueLoop)
            DeckTool(Icons.Rounded.CallSplit, "AB 区间", onAbLoop, abLoopActive)
            // v2.2：长视频上方快捷栏/工具表已覆盖这两项，控制区只保留核心四件套。
            if (!compactTools) {
                DeckTool(Icons.Rounded.FastForward, "跳到下句", onSkipBlank)
                DeckTool(Icons.Rounded.Subtitles, "字幕模式", onSubtitleMode)
            }
            Box {
                DeckTool(
                    Icons.Rounded.VisibilityOff,
                    if (currentMask == MaskMode.NONE) "遮挡字幕" else PlayerLabels.mask(currentMask),
                    onClick = {
                        // 单击直接给完整选项，包含中文/英文的隐藏与模糊，避免轮转跳过中文。
                        maskMenuExpanded = true
                    },
                    currentMask != MaskMode.NONE,
                )
                DropdownMenu(
                    expanded = maskMenuExpanded,
                    onDismissRequest = { maskMenuExpanded = false },
                ) {
                    MaskMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = { Text(PlayerLabels.mask(mode), fontSize = 12.sp) },
                            onClick = {
                                maskMenuExpanded = false
                                onMaskSelect(mode)
                            },
                        )
                    }
                }
            }
            DeckTool(Icons.Rounded.Speed, if (speed == 1f) "播放倍速" else "${speed}x", onSpeed, speed != 1f)
            if (onSubtitleList != null) {
                DeckTool(Icons.Rounded.Subtitles, "字幕列表", onSubtitleList)
            }
        }
    }
}

@Composable
private fun DeckIcon(icon: ImageVector, label: String, onClick: () -> Unit, active: Boolean = false) {
    val tint = if (active) ChromeGreen else ChromeLight
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.compactHit().clickable(onClick = onClick).pressScale().padding(vertical = 2.dp),
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, color = tint, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DeckTool(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    active: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val tint = if (active) ChromeGreen else ChromeLight
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.compactHit().clickable(onClick = onClick).pressScale().padding(vertical = 2.dp),
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, color = tint, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * 视频下方横滑快捷栏：只留高频动作。
 * 播放工具（含原「更多 → 高级设置」）统一由右上角 ☰ 进入。
 */
@Composable
fun PlayerQuickActionRow(
    onFavorite: () -> Unit,
    onExplain: () -> Unit,
    onVocabulary: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .background(Color(0xFF111619))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QuickChip(Icons.Rounded.StarBorder, "已收藏句", onFavorite)
        QuickChip(Icons.Rounded.AutoAwesome, "讲解", onExplain)
        QuickChip(Icons.Rounded.MenuBook, "词汇", onVocabulary)
        QuickChip(Icons.Rounded.Search, "查找", onSearch)
    }
}

@Composable
private fun QuickChip(icon: ImageVector, label: String, onClick: () -> Unit, active: Boolean = false) {
    val tint = if (active) ChromeGreen else ChromeLight
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.compactHit().clickable(onClick = onClick).pressScale().padding(vertical = 2.dp),
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, color = tint, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** 逐句字幕表：序号 / 时间戳 / 英文 / 中文；当前句高亮并自动居中。 */
@Composable
fun CueContextList(
    cues: List<Cue>,
    currentIndex: Int,
    onSeek: (Long) -> Unit,
    /** v3.8.5：逐句人工纠错入口；默认空实现，预览与只读列表不受影响。 */
    onEdit: (Cue) -> Unit = {},
    /** v3.8.5：多选相邻句合并；入参保持列表顺序。 */
    onMerge: (List<Cue>) -> Unit = {},
    onExport: () -> Unit = {},
    /** v3.8.6：导出结果显示在列表内，避免被 BottomSheet 遮住的 Toast 看不见。 */
    exportNotice: String? = null,
    modifier: Modifier = Modifier,
    autoScroll: Boolean = true,
    /** 仅用于自动居中的估算高度；实际行高由内容自适应。 */
    rowHeight: Dp = 72.dp,
    /** v3.1.1：BottomSheet 内复用时传入主题色，避免白底标题 + 黑底列表的断层。 */
    surfaceColor: Color = ChromeInk,
    activeRowColor: Color = Color(0xFF202B29),
    accentColor: Color = ChromeGreen,
    primaryTextColor: Color = ChromeLight,
    secondaryTextColor: Color = ChromeMuted,
) {
    val state = rememberLazyListState()
    val density = LocalDensity.current.density
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<Int>>(emptySet()) }
    fun toggle(index: Int) {
        selected = when {
            index in selected -> selected - index
            selected.isEmpty() -> setOf(index)
            index == selected.minOf { it } - 1 || index == selected.maxOf { it } + 1 -> selected + index
            else -> setOf(index)
        }
    }
    LaunchedEffect(currentIndex, autoScroll, cues.size) {
        if (!autoScroll || cues.isEmpty()) return@LaunchedEffect
        val viewport = state.layoutInfo.viewportEndOffset - state.layoutInfo.viewportStartOffset
        val offset = -((viewport - rowHeight.value * density) / 2).roundToInt()
        state.animateScrollToItem(currentIndex.coerceIn(0, cues.lastIndex), scrollOffset = offset)
    }
    Column(modifier.fillMaxSize().background(surfaceColor)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "字幕 ${cues.size} 句",
                color = secondaryTextColor,
                fontSize = 11.sp,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { selecting = !selecting; selected = emptySet() }) {
                Text(if (selecting) "取消" else "多选", fontSize = 11.sp)
            }
            if (selecting && selected.size >= 2) {
                TextButton(onClick = {
                    onMerge(selected.sorted().map { cues[it] })
                    selecting = false
                    selected = emptySet()
                }) {
                    Text("合并 ${selected.size}", fontSize = 11.sp)
                }
            }
            TextButton(onClick = onExport) { Text("导出", fontSize = 11.sp) }
        }
        if (!exportNotice.isNullOrBlank()) {
            Text(
                exportNotice,
                color = accentColor,
                fontSize = 10.sp,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        LazyColumn(
            state = state,
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
        itemsIndexed(cues) { index, cue ->
            val active = index == currentIndex
            val pad by animateDpAsState(if (active) 9.dp else 7.dp, label = "cue_pad")
            Row(
                Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (active) activeRowColor else Color.Transparent)
                    .clickable { if (selecting) toggle(index) else onSeek(cue.startMs) }
                    .padding(horizontal = pad, vertical = if (active) 5.dp else 3.dp),
            ) {
                if (selecting) {
                    Checkbox(
                        checked = index in selected,
                        onCheckedChange = { toggle(index) },
                        modifier = Modifier.compactHit().size(28.dp),
                    )
                }
                Box(
                    Modifier
                        .width(3.dp)
                        .fillMaxSize()
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (active) accentColor else Color.Transparent),
                )
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${index + 1}",
                            color = if (active) accentColor else secondaryTextColor,
                            fontSize = if (active) 12.sp else 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            "${formatPlayerTime(cue.startMs)} - ${formatPlayerTime(cue.endMs)}",
                            color = secondaryTextColor,
                            fontSize = 10.sp,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        SubtitleTextLayout.normalize(cue.en),
                        color = if (active) accentColor else primaryTextColor.copy(alpha = 0.82f),
                        fontSize = if (active) 13.sp else 11.sp,
                        fontStyle = FontStyle.Italic,
                        maxLines = if (active) 3 else 2,
                        softWrap = true,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(lineHeight = if (active) 15.sp else 13.sp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        SubtitleTextLayout.normalize(cue.zh),
                        color = primaryTextColor,
                        fontSize = if (active) 12.sp else 11.sp,
                        maxLines = if (active) 2 else 1,
                        softWrap = true,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(lineHeight = if (active) 14.sp else 13.sp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.width(2.dp))
                IconButton(
                    onClick = { onEdit(cue) },
                    modifier = Modifier.compactHit().size(32.dp),
                ) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = "编辑字幕",
                        tint = secondaryTextColor,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        }
    }
}

/** 字幕搜索：与 ScriptSheet 共用的轻量过滤面板内容。 */
@Composable
fun CueSearchSheetContent(
    query: String,
    onQueryChange: (String) -> Unit,
    results: List<Pair<Int, Cue>>,
    onSeek: (Long) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text("查找字幕", fontSize = 12.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            itemsIndexed(results) { _, pair ->
                val (index, cue) = pair
                Row(
                    Modifier.fillMaxWidth().clickable { onSeek(cue.startMs) }.padding(vertical = 8.dp),
                ) {
                    Text("${index + 1}", color = ChromeMuted, fontSize = 11.sp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(cue.en, fontSize = 13.sp, color = ChromeLight)
                        Text(cue.zh, fontSize = 11.sp, color = ChromeMuted)
                    }
                }
            }
        }
    }
}

@Preview(widthDp = 390, showBackground = true)
@Composable
private fun CueContextListExportNoticePreview() {
    VidLingoTheme {
        CueContextList(
            cues = listOf(Cue(0L, 2_000L, "", "I bought your favorite snacks", "")),
            currentIndex = 0,
            onSeek = {},
            exportNotice = "已导出到「下载」目录：demo-subs.srt（28 句）",
        )
    }
}

@Preview(widthDp = 390, showBackground = true)
@Composable
private fun PlayerAlignButtonPreview() = PlayerAlignDeckPreview(active = false)

@Preview(widthDp = 390, showBackground = true)
@Composable
private fun PlayerAlignButtonActivePreview() = PlayerAlignDeckPreview(active = true)

@Composable
private fun PlayerAlignDeckPreview(active: Boolean) {
    VidLingoTheme {
        PlayerControlDeck(
            currentMs = 12_340L,
            durationMs = 91_900L,
            isPlaying = false,
            speed = 1f,
            singleCueLoop = false,
            abLoopActive = false,
            onRecord = {},
            onPrev = {},
            onTogglePlay = {},
            onNext = {},
            onSeekTo = {},
            onScrubStart = {},
            onScrubEnd = {},
            onSingleCueLoop = {},
            onAbLoop = {},
            onSkipBlank = {},
            onSubtitleMode = {},
            onMask = {},
            onSpeed = {},
            compactTools = true,
            onAlign = {},
            alignActive = active,
        )
    }
}
