package com.vidlingo.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * v1.6.1「温室绿洲 Greenhouse Oasis」：
 * 橄榄绿沉稳、藤蔓绿生机、陶土红温暖；背景燕麦米/炭黑绿；阴影用深棕/深绿而非死黑。
 * 兼容旧命名（Indigo/Amber/Easy 等）以减少调用点改动，但值已全部迁移到新主题。
 */
object VidLingoColors {
    // Primary：藤蔓绿 / 苔藓绿
    // v3.2：浅色主色加深，保证燕麦米背景上的小字对比度 ≥4.5:1（原 #6B8E23 仅 3.52:1）。
    val Indigo = Color(0xFF55761B)          // 浅色 Olive Drab（AA 合规）
    val IndigoBright = Color(0xFF8FBC8F)    // 深色 Dark Sea Green
    val IndigoContainer = Color(0xFFE6EDD3)
    val IndigoContainerDark = Color(0xFF2C3B2C)

    // Accent：陶土红 / 焦糖色（XP、连胜、极少量强调）
    val Amber = Color(0xFFC86A50)
    val AmberContainer = Color(0xFFF6E3DC)
    val AmberContainerDark = Color(0xFF57302A)

    // 背景与卡片
    val BackgroundLight = Color(0xFFF8F6F0) // 燕麦暖米
    val BackgroundDark = Color(0xFF121612)  // 深炭黑偏绿
    val SurfaceLight = Color(0xFFFFFFFF)
    val SurfaceDark = Color(0xFF1E231E)     // 炭灰绿
    val SurfaceVariantLight = Color(0xFFEDE9DE)
    val SurfaceVariantDark = Color(0xFF2A302A)
    // v3.1.1：播放页 BottomSheet 专用面板色，浅色燕麦米 / 深色暖墨绿，避免白色刺眼块。
    val SheetLight = Color(0xFFF8F6F0)
    val SheetDark = Color(0xFF1E231E)

    // 播放器
    val VideoBackdrop = Color(0xFF101510)
    val SubtitleMask = Color(0xFF2A302A)
    val Glass = Color(0x661A261A)           // 极微弱绿色调毛玻璃

    // 弥散阴影：深棕 / 深绿，不用死黑
    val ShadowWarm = Color(0x1A4A3B2A)
    val ShadowCool = Color(0x1A142414)

    // 低饱和评分色（Again/Hard/Good/Easy）
    val Again = Color(0xFFD98C7D)
    val Hard = Color(0xFFD9B978)
    val Good = Color(0xFF8FB98C)
    val Easy = Color(0xFF8FA9C4)

    val Success = Color(0xFF6B8E23)

    // 晨雾微光：透明度约 5%，浅色暖黄 + 淡橄榄；深色暗焦糖 + 深林绿
    val GlowWarmLight = Color(0x0DF2D9A0)
    val GlowOliveLight = Color(0x0D8FBC8F)
    val GlowCaramelDark = Color(0x0DC86A50)
    val GlowForestDark = Color(0x0D3F6B3F)
}

val VidLightColorScheme = lightColorScheme(
    primary = VidLingoColors.Indigo,
    onPrimary = Color.White,
    primaryContainer = VidLingoColors.IndigoContainer,
    onPrimaryContainer = Color(0xFF2C3B1E),
    secondary = VidLingoColors.Amber,
    onSecondary = Color.White,
    secondaryContainer = VidLingoColors.AmberContainer,
    onSecondaryContainer = Color(0xFF57302A),
    tertiary = VidLingoColors.Easy,
    background = VidLingoColors.BackgroundLight,
    onBackground = Color(0xFF2E3327),
    surface = VidLingoColors.SurfaceLight,
    onSurface = Color(0xFF2E3327),
    surfaceVariant = VidLingoColors.SurfaceVariantLight,
    onSurfaceVariant = Color(0xFF6E7365),
    // v3.2：错误色加深，浅色模式下小字对比度 5.07:1（原 #C86A50 仅 3.45:1）。
    error = Color(0xFFA94E36),
)

val VidDarkColorScheme = darkColorScheme(
    primary = VidLingoColors.IndigoBright,
    onPrimary = Color(0xFF1B261B),
    primaryContainer = VidLingoColors.IndigoContainerDark,
    onPrimaryContainer = Color(0xFFD7E6D7),
    secondary = VidLingoColors.Amber,
    onSecondary = Color(0xFF1B261B),
    secondaryContainer = VidLingoColors.AmberContainerDark,
    onSecondaryContainer = Color(0xFFF6E3DC),
    tertiary = VidLingoColors.Easy,
    background = VidLingoColors.BackgroundDark,
    onBackground = Color(0xFFE7EBE3),
    surface = VidLingoColors.SurfaceDark,
    onSurface = Color(0xFFE7EBE3),
    surfaceVariant = VidLingoColors.SurfaceVariantDark,
    onSurfaceVariant = Color(0xFFAAB4A8),
    error = Color(0xFFE49B86),
)
