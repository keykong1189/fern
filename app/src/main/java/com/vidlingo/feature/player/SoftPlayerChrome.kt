package com.vidlingo.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidlingo.core.subtitle.Cue
import com.vidlingo.core.ui.VidLingoTheme
import com.vidlingo.core.ui.WindowSize
import com.vidlingo.core.ui.pressScale
import com.vidlingo.core.ui.soft.LocalSoftPalette
import com.vidlingo.core.ui.soft.SoftCard
import com.vidlingo.core.ui.soft.SoftLayoutPolicy
import com.vidlingo.core.ui.soft.SoftPill
import com.vidlingo.core.ui.soft.SoftTheme
import com.vidlingo.core.ui.theme.SoftTactile
import com.vidlingo.feature.subtitle.MaskMode

/**
 * v3.9 播放器控制台 Soft Tactile 版本。
 *
 * 签名与既有 PlayerControlDeck 保持一致，交互（拖动 seek / 菜单 / 快捷项）不变，
 * 只替换视觉层；颜色全部来自当前 SoftPalette。
 */
@Composable
fun SoftPlayerControlDeck(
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
    onSubtitleList: (() -> Unit)? = null,
    overheadNotice: (@Composable () -> Unit)? = null,
    currentMask: MaskMode = MaskMode.NONE,
    onMaskSelect: (MaskMode) -> Unit = {},
    onAlign: () -> Unit = {},
    alignActive: Boolean = false,
) {
    val palette = LocalSoftPalette.current
    var maskMenuExpanded by remember { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, palette.canvas, palette.canvas)))
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
    ) {
        if (overheadNotice != null) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { overheadNotice() }
            Spacer(Modifier.height(6.dp))
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SoftDeckIcon(Icons.Rounded.MenuBook, "录音/跟读", onRecord)
            SoftDeckIcon(Icons.Rounded.SkipPrevious, "上一句", onPrev)
            Box(
                Modifier
                    .size(52.dp)
                    .shadow(
                        12.dp,
                        CircleShape,
                        ambientColor = palette.raisedAmbient,
                        spotColor = palette.raisedSpot,
                    )
                    .clip(CircleShape)
                    .background(palette.card)
                    .clickable(onClick = onTogglePlay)
                    .pressScale(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "播放暂停",
                    tint = palette.growth,
                    modifier = Modifier.size(25.dp),
                )
            }
            SoftDeckIcon(Icons.Rounded.SkipNext, "下一句", onNext)
            SoftDeckIcon(Icons.Rounded.AutoFixHigh, "对齐字幕", onAlign, alignActive)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(formatPlayerTime(currentMs), color = palette.textSecondary, fontSize = 10.sp)
            val fraction = if (durationMs > 0) (currentMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
            Box(
                Modifier
                    .weight(1f)
                    .height(48.dp)
                    .padding(horizontal = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(palette.card),
                ) {
                    Box(Modifier.fillMaxWidth(fraction).fillMaxSize().clip(RoundedCornerShape(50)).background(palette.growth)) {
                        Box(
                            Modifier
                                .align(Alignment.CenterEnd)
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(palette.growth),
                        )
                    }
                }
                val lastX = remember { mutableFloatStateOf(0f) }
                Box(
                    Modifier
                        .fillMaxSize()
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
            Text(formatPlayerTime(durationMs), color = palette.textSecondary, fontSize = 10.sp)
        }
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SoftDeckTool(Icons.Rounded.Repeat, "单句循环", onSingleCueLoop, singleCueLoop)
            SoftDeckTool(Icons.Rounded.CallSplit, "AB 区间", onAbLoop, abLoopActive)
            if (!compactTools) {
                SoftDeckTool(Icons.Rounded.FastForward, "跳到下句", onSkipBlank)
                SoftDeckTool(Icons.Rounded.Subtitles, "字幕模式", onSubtitleMode)
            }
            Box {
                SoftDeckTool(
                    Icons.Rounded.VisibilityOff,
                    if (currentMask == MaskMode.NONE) "遮挡字幕" else PlayerLabels.mask(currentMask),
                    onClick = { maskMenuExpanded = true },
                    active = currentMask != MaskMode.NONE,
                )
                DropdownMenu(
                    expanded = maskMenuExpanded,
                    onDismissRequest = { maskMenuExpanded = false },
                    containerColor = palette.card,
                ) {
                    MaskMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = { Text(PlayerLabels.mask(mode), color = palette.textPrimary, fontSize = 12.sp) },
                            onClick = { maskMenuExpanded = false; onMaskSelect(mode) },
                        )
                    }
                }
            }
            SoftDeckTool(Icons.Rounded.Speed, if (speed == 1f) "播放倍速" else "${speed}x", onSpeed, speed != 1f)
            if (onSubtitleList != null) SoftDeckTool(Icons.Rounded.Subtitles, "字幕列表", onSubtitleList)
        }
    }
}

@Composable
private fun SoftDeckIcon(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    active: Boolean = false,
) {
    val palette = LocalSoftPalette.current
    Column(
        Modifier
            .padding(6.dp)
            .clickable(onClick = onClick)
            .pressScale(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(icon, label, tint = if (active) palette.growth else palette.textSecondary, modifier = Modifier.size(20.dp))
        Text(label, color = if (active) palette.growth else palette.textSecondary, fontSize = 10.sp)
    }
}

@Composable
private fun SoftDeckTool(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    active: Boolean = false,
) {
    val palette = LocalSoftPalette.current
    val shape = RoundedCornerShape(SoftTactile.RadiusButton)
    Column(
        Modifier
            .shadow(
                if (active) 0.dp else 6.dp,
                shape,
                ambientColor = if (active) palette.pressedAmbient else palette.raisedAmbient,
                spotColor = if (active) palette.pressedSpot else palette.raisedSpot,
            )
            .clip(shape)
            .background(palette.card)
            .clickable(onClick = onClick)
            .pressScale()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, label, tint = if (active) palette.growth else palette.textSecondary, modifier = Modifier.size(18.dp))
        Text(label, color = if (active) palette.growth else palette.textSecondary, fontSize = 10.sp)
    }
}

/** 与既有 CurrentSentencePanel 签名一致，只换视觉。 */
@Composable
fun SoftCurrentSentencePanel(
    cue: Cue?,
    onGenerate: () -> Unit,
    onReplay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onCloze: () -> Unit,
    hint: String?,
) {
    val palette = LocalSoftPalette.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (cue == null) {
            SoftCard(
                title = "点击生成字幕",
                subtitle = "本机 Moonshine 识别，不上传音频",
                modifier = Modifier.clickable { onGenerate() },
            )
        } else {
            SoftCard(
                title = cue.en,
                subtitle = cue.zh.takeIf { it.isNotBlank() },
            )
        }
        if (!hint.isNullOrBlank()) {
            SoftPill(hint)
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SoftMiniAction(Icons.Rounded.SkipPrevious, "上一句", onPrevious)
            SoftMiniAction(Icons.Rounded.Replay10, "重播本句", onReplay)
            SoftMiniAction(Icons.Rounded.SkipNext, "下一句", onNext)
            SoftMiniAction(Icons.Rounded.MenuBook, "挖空练习", onCloze)
        }
    }
}

@Composable
private fun SoftMiniAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    val palette = LocalSoftPalette.current
    Column(
        Modifier.padding(6.dp).clickable(onClick = onClick).pressScale(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(icon, label, tint = palette.growth, modifier = Modifier.size(18.dp))
        Text(label, color = palette.textSecondary, fontSize = 9.sp)
    }
}

@Composable
private fun SoftPlayerPreviewContent(windowSize: WindowSize, compact: Boolean) {
    val palette = LocalSoftPalette.current
    val columns = SoftLayoutPolicy.columns(windowSize)
    Column(
        Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(if (columns == 2) 260.dp else 300.dp)
                .clip(RoundedCornerShape(SoftTactile.RadiusCard))
                .background(Brush.verticalGradient(listOf(palette.coverStart, palette.coverEnd))),
            contentAlignment = Alignment.BottomCenter,
        ) {
            SoftPill(
                text = "16:9 横屏源 · 字幕贴画面底部",
                tone = palette.growth,
                modifier = Modifier.padding(12.dp),
            )
        }
        SoftCurrentSentencePanel(
            cue = Cue(
                startMs = 0L,
                endMs = 2_000L,
                en = "The best way to learn is to teach.",
                zh = "最好的学习方式，是把它讲给别人听。",
                raw = "The best way to learn is to teach.",
            ),
            onGenerate = {},
            onReplay = {},
            onPrevious = {},
            onNext = {},
            onCloze = {},
            hint = null,
        )
        SoftPlayerControlDeck(
            currentMs = 62_000L,
            durationMs = 180_000L,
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
            compactTools = compact,
        )
    }
}

@Preview(name = "Soft Player Phone Dark", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun SoftPlayerPhoneDarkPreview() {
    VidLingoTheme { SoftTheme(isDark = true) { SoftPlayerPreviewContent(WindowSize.COMPACT, false) } }
}

@Preview(name = "Soft Player Phone Light", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun SoftPlayerPhoneLightPreview() {
    VidLingoTheme { SoftTheme(isDark = false) { SoftPlayerPreviewContent(WindowSize.COMPACT, false) } }
}

@Preview(name = "Soft Player Tablet", showBackground = true, widthDp = 1180, heightDp = 820)
@Composable
private fun SoftPlayerTabletPreview() {
    VidLingoTheme { SoftTheme(isDark = true) { SoftPlayerPreviewContent(WindowSize.EXPANDED, true) } }
}
