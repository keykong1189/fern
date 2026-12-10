package com.vidlingo.core.ui.soft

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidlingo.core.ui.theme.SoftPalette
import com.vidlingo.core.ui.theme.SoftTactile

/** 把 Soft Tactile 色板映射成 Material3 ColorScheme，供尚未完全重写的页面过渡使用。 */
fun softColorScheme(palette: SoftPalette, dark: Boolean): ColorScheme = if (dark) {
    darkColorScheme(
        primary = palette.growth,
        onPrimary = palette.canvas,
        primaryContainer = palette.canvas,
        onPrimaryContainer = palette.growth,
        secondary = palette.bloom,
        onSecondary = palette.canvas,
        secondaryContainer = palette.canvas,
        onSecondaryContainer = palette.bloom,
        tertiary = palette.textSecondary,
        background = palette.canvas,
        onBackground = palette.textPrimary,
        surface = palette.card,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.card,
        onSurfaceVariant = palette.textSecondary,
        error = palette.bloom,
    )
} else {
    lightColorScheme(
        primary = palette.growth,
        onPrimary = palette.card,
        primaryContainer = palette.card,
        onPrimaryContainer = palette.growth,
        secondary = palette.bloom,
        onSecondary = palette.card,
        secondaryContainer = palette.card,
        onSecondaryContainer = palette.bloom,
        tertiary = palette.textSecondary,
        background = palette.canvas,
        onBackground = palette.textPrimary,
        surface = palette.card,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.card,
        onSurfaceVariant = palette.textSecondary,
        error = palette.bloom,
    )
}

val SoftShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(SoftTactile.RadiusButton),
    small = androidx.compose.foundation.shape.RoundedCornerShape(SoftTactile.RadiusButton),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(SoftTactile.RadiusCard),
    large = androidx.compose.foundation.shape.RoundedCornerShape(SoftTactile.RadiusCard),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(SoftTactile.RadiusCard),
)

/** 较紧凑的字阶，延续既有视觉密度。 */
val SoftTypography = Typography(
    headlineMedium = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 16.sp),
    bodyMedium = TextStyle(fontSize = 16.sp),
    bodySmall = TextStyle(fontSize = 14.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 12.sp),
)

/** 供过渡页使用的统一间距 token。 */
object SoftSpacing {
    val Screen = 20.dp
    val Card = 16.dp
    val Item = 12.dp
}
