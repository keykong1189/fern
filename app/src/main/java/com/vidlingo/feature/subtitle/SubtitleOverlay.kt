package com.vidlingo.feature.subtitle

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidlingo.core.subtitle.Cue
import com.vidlingo.core.subtitle.SpeakerLabelFormat
import com.vidlingo.core.ui.WindowSize
import kotlinx.coroutines.delay

/** 字幕层位于 AdaptiveVideoContainer 内部，永远贴视频画面底部（bottom 16dp）。 */
@Composable
fun SubtitleOverlay(
    cue: Cue?,
    windowSize: WindowSize,
    maskMode: MaskMode,
    visible: Boolean = true,
    fontSize: SubtitleFontSize = SubtitleFontSize.MEDIUM,
    maskAlpha: Float = 0f,
    modifier: Modifier = Modifier,
    onClozeClick: () -> Unit = {},
) {
    // 盲听/验证隐藏态：直接不绘制 overlay。它是视频容器内的 Box，不占布局空间，
    // 显隐不会改变视频区域尺寸，故无 Layout 跳动。
    if (!visible || cue == null) return
    val style = subtitleStyle(windowSize, fontSize, maskAlpha)
    var revealedAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(revealedAt) {
        if (revealedAt > 0L) {
            delay(3_000)
            revealedAt = 0L
        }
    }
    val density = LocalDensity.current
    // sp 固定：屏蔽系统字体缩放，避免 1.3x 时字幕溢出视频画面
    CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1f)) {
        val display = SubtitleMasks.apply(maskMode, cue)
        val revealed = SubtitleMasks.revealActive(android.os.SystemClock.elapsedRealtime(), revealedAt)
        Column(
            modifier = modifier
                .background(style.background, RoundedCornerShape(style.cornerRadius))
                .padding(style.padding)
                .pointerInput(maskMode) {
                    detectTapGestures {
                        if (maskMode in setOf(MaskMode.BLUR_ZH, MaskMode.BLUR_EN, MaskMode.CLOZE)) {
                            revealedAt = android.os.SystemClock.elapsedRealtime()
                        }
                        onClozeClick()
                    }
                },
            verticalArrangement = Arrangement.spacedBy(style.lineSpacing),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 用户要求：字幕气泡内不显示 S1/S2；说话人仍保留在数据层与列表。
            display.zh?.let { text ->
                SubtitleLine(
                    text = text,
                    fontSize = style.zhFontSize,
                    style = style,
                    blurred = SubtitleMasks.blurredZh(maskMode, revealed),
                )
            }
            display.en?.let { text ->
                SubtitleLine(
                    text = text,
                    fontSize = style.enFontSize,
                    style = style,
                    blurred = SubtitleMasks.blurredEn(maskMode, revealed),
                )
            }
        }
    }
}

@Composable
private fun SubtitleLine(
    text: String,
    fontSize: androidx.compose.ui.unit.TextUnit,
    style: SubtitleStyle,
    blurred: Boolean,
) {
    val blurModifier = if (blurred) Modifier.blur(8.dp) else Modifier
    Text(
        text = text,
        color = Color.White,
        fontWeight = FontWeight.SemiBold,
        style = TextStyle(
            fontSize = fontSize,
            shadow = style.shadow,
            lineHeight = (fontSize.value * 1.2f).sp,
        ),
        modifier = blurModifier,
    )
}

@Preview(name = "字幕气泡 - 说话人标签", showBackground = true, backgroundColor = 0xFF202020)
@Composable
private fun SubtitleOverlaySpeakerPreview() {
    MaterialTheme {
        Box(modifier = androidx.compose.ui.Modifier.padding(16.dp)) {
            SubtitleOverlay(
                cue = Cue(
                    startMs = 1_000L,
                    endMs = 3_500L,
                    zh = "你在干什么？",
                    en = "What are you doing?",
                    raw = "What are you doing?\n你在干什么？",
                    speakerId = 0,
                ),
                windowSize = WindowSize.COMPACT,
                maskMode = MaskMode.NONE,
            )
        }
    }
}
