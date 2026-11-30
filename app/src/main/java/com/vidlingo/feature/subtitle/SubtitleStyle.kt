package com.vidlingo.feature.subtitle

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidlingo.core.ui.WindowSize

enum class MaskMode { NONE, HIDE_ZH, HIDE_EN, BLUR_ZH, BLUR_EN, CLOZE }

/** v1.8 字幕字号档位；默认中，屏蔽系统字体缩放避免溢出视频。 */
enum class SubtitleFontSize { SMALL, MEDIUM, LARGE }

data class SubtitleStyle(
    val enFontSize: TextUnit,
    val zhFontSize: TextUnit,
    val background: Color,
    val textColor: Color,
    val shadow: Shadow,
    val padding: Dp,
    val cornerRadius: Dp,
    val lineSpacing: Dp,
)

/** 字号档位倍率：小 0.82 / 中 1.0 / 大 1.18。 */
val SubtitleFontSize.scale: Float
    get() = when (this) {
        SubtitleFontSize.SMALL -> 0.82f
        SubtitleFontSize.MEDIUM -> 1f
        SubtitleFontSize.LARGE -> 1.18f
    }

@Composable
fun subtitleStyle(
    windowSize: WindowSize,
    fontSize: SubtitleFontSize = SubtitleFontSize.MEDIUM,
    maskAlpha: Float = 0f,
): SubtitleStyle = SubtitleStyle(
    enFontSize = when (windowSize) {
        WindowSize.COMPACT -> 18.sp
        WindowSize.MEDIUM -> 20.sp
        WindowSize.EXPANDED -> 22.sp
    } * fontSize.scale,
    zhFontSize = when (windowSize) {
        WindowSize.COMPACT -> 16.sp
        WindowSize.MEDIUM -> 18.sp
        WindowSize.EXPANDED -> 20.sp
    } * fontSize.scale,
    background = if (maskAlpha <= 0f) Color.Transparent else Color.Black.copy(alpha = maskAlpha.coerceIn(0f, 0.75f)),
    textColor = Color.White,
    shadow = Shadow(Color.Black, offset = androidx.compose.ui.geometry.Offset(0f, 2f), blurRadius = 10f),
    padding = 10.dp,
    cornerRadius = 12.dp,
    lineSpacing = 4.dp,
)

data class DisplaySubtitle(val zh: String?, val en: String?)

object SubtitleMasks {
    private const val REVEAL_DURATION_MS = 3_000L

    fun apply(mode: MaskMode, cue: com.vidlingo.core.subtitle.Cue): DisplaySubtitle = when (mode) {
        MaskMode.NONE -> DisplaySubtitle(cue.zh, cue.en)
        MaskMode.HIDE_ZH -> DisplaySubtitle(null, cue.en)
        MaskMode.HIDE_EN -> DisplaySubtitle(cue.zh, null)
        MaskMode.BLUR_ZH, MaskMode.BLUR_EN -> DisplaySubtitle(cue.zh, cue.en)
        MaskMode.CLOZE -> DisplaySubtitle(cue.zh, cloze(cue.en))
    }

    /** 英文模糊只由 BLUR_EN 控制；中文与挖空各有独立表现，不能共用。 */
    fun blurredEn(mode: MaskMode, revealed: Boolean): Boolean =
        !revealed && mode == MaskMode.BLUR_EN

    /** 中文模糊只由 BLUR_ZH 控制。 */
    fun blurredZh(mode: MaskMode, revealed: Boolean): Boolean =
        !revealed && mode == MaskMode.BLUR_ZH

    /** 兼容旧调用；保留为英文模糊语义。挖空不再整行模糊。 */
    fun blurred(mode: MaskMode, revealed: Boolean): Boolean = blurredEn(mode, revealed)

    fun revealActive(nowMs: Long, revealedAtMs: Long): Boolean =
        revealedAtMs > 0 && nowMs - revealedAtMs in 0 until REVEAL_DURATION_MS

    /** 挖空：每三个词挖一个，保留长度信息以便听写定位。 */
    fun cloze(text: String): String = text
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .mapIndexed { index, word ->
            if (index % 3 == 2) "_".repeat(word.length.coerceAtLeast(2)) else word
        }
        .joinToString(" ")
}
