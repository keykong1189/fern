package com.vidlingo.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * v3.9 UI 重塑：Soft Tactile / Fern。
 *
 * 与 v1.6.1「温室绿洲」并存，Phase 1 只提供 token，不替换现有主题。
 * 色板取自 Ardot 稿 756285769994086；accent 用蕨绿而非风格库冷蓝，
 * 呼应应用名 Fern（蕨叶 / 叶脉 / 生长）。
 */
object SoftTactile {
    // 画布与卡片同色：浮雕感只能由阴影产生，不能靠色差。
    val Canvas = Color(0xFF1B211B)
    val Card = Color(0xFF1B211B)

    val TextPrimary = Color(0xFFF0F0F0)
    val TextSecondary = Color(0xFFA0A0A0)

    /** 生长 / 主强调色（AA 对比度 8.62:1）。 */
    val Growth = Color(0xFF9BC97A)

    /** 连胜 / 次强调色（4.40:1，仅用于大字或图标，不用于正文小字）。 */
    val Bloom = Color(0xFFC86A50)

    val Warning = Color(0xFFFFA94D)
    val Error = Color(0xFFFF6B6B)

    val RadiusCard: Dp = 30.dp
    val RadiusButton: Dp = 20.dp
    val RadiusPill: Dp = 50.dp

    val ScreenPadding: Dp = 20.dp
    val CardGap: Dp = 16.dp
    val NavRailWidth: Dp = 80.dp
    val BottomBarHeight: Dp = 82.dp

    /** 视频舞台最多占可用高度 40%，与 VideoStagePolicy 保持一致。 */
    const val StageMaxFraction: Float = 0.40f

    val Raised = SoftEmboss(
        lightAlpha = 0.06f,
        darkAlpha = 0.55f,
        lightOffset = -8f,
        darkOffset = 8f,
        radius = 16f,
        inset = false,
    )

    val RaisedSmall = SoftEmboss(
        lightAlpha = 0.06f,
        darkAlpha = 0.50f,
        lightOffset = -5f,
        darkOffset = 5f,
        radius = 10f,
        inset = false,
    )

    val Pressed = SoftEmboss(
        lightAlpha = 0.06f,
        darkAlpha = 0.55f,
        lightOffset = -4f,
        darkOffset = 4f,
        radius = 8f,
        inset = true,
    )

    val PressedSmall = SoftEmboss(
        lightAlpha = 0.06f,
        darkAlpha = 0.50f,
        lightOffset = -3f,
        darkOffset = 3f,
        radius = 6f,
        inset = true,
    )

    /** 深色：炭绿同色画布，浅色高光 + 深色投影。 */
    val Dark = SoftPalette(
        canvas = Color(0xFF1B211B),
        card = Color(0xFF1B211B),
        textPrimary = Color(0xFFF0F0F0),
        textSecondary = Color(0xFFA0A0A0),
        growth = Color(0xFF9BC97A),
        bloom = Color(0xFFC86A50),
        coverStart = Color(0xFF17261A),
        coverEnd = Color(0xFF3D5C3A),
        raisedAmbient = Color(0x0DFFFFFF),
        raisedSpot = Color(0x8C000000),
        pressedAmbient = Color(0x0A000000),
        pressedSpot = Color(0x33000000),
    )

    /** 浅色：暖白嫩绿同色浮雕，白高光 + 绿灰投影；避免蓝灰「灰扑扑」。 */
    val Light = SoftPalette(
        canvas = Color(0xFFF8FBF6),
        card = Color(0xFFF8FBF6),
        textPrimary = Color(0xFF16241A),
        textSecondary = Color(0xFF4F6155),
        growth = Color(0xFF2E7D32),
        bloom = Color(0xFFB84A32),
        coverStart = Color(0xFFEDF6E4),
        coverEnd = Color(0xFFD9EDCC),
        raisedAmbient = Color(0xE6FFFFFF),
        raisedSpot = Color(0x6689A882),
        pressedAmbient = Color(0x33FFFFFF),
        pressedSpot = Color(0x6689A882),
    )

    fun forTheme(isDark: Boolean): SoftPalette = if (isDark) Dark else Light
}

/** 主题感知色板；画布与卡片必须同色。 */
data class SoftPalette(
    val canvas: Color,
    val card: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val growth: Color,
    val bloom: Color,
    val coverStart: Color,
    val coverEnd: Color,
    val raisedAmbient: Color,
    val raisedSpot: Color,
    val pressedAmbient: Color,
    val pressedSpot: Color,
)

/** 同色浮雕的双阴影参数。pressed 态把外阴影翻转为内阴影。 */
data class SoftEmboss(
    val lightAlpha: Float,
    val darkAlpha: Float,
    val lightOffset: Float,
    val darkOffset: Float,
    val radius: Float,
    val inset: Boolean,
)

/** 纯函数对比度计算，供 token 单测使用。 */
object SoftContrast {
    fun ratio(foreground: Color, background: Color): Double {
        val l1 = luminance(foreground)
        val l2 = luminance(background)
        val (high, low) = if (l1 >= l2) l1 to l2 else l2 to l1
        return (high + 0.05) / (low + 0.05)
    }

    private fun luminance(color: Color): Double {
        fun linear(value: Float): Double {
            val v = value.toDouble().coerceIn(0.0, 1.0)
            return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)
    }

    private fun Double.pow(exponent: Double): Double = Math.pow(this, exponent)
}
