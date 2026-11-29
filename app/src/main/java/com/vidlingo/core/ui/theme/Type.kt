package com.vidlingo.core.ui.theme

import android.graphics.Typeface
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 系统无衬线字体为主；英文单词优先使用系统圆体（不存在时 Typeface 回退到 sans）。
 * 不引入字体资产，保持 APK 体积与纯本地约束。
 */
val WordFontFamily = FontFamily(
    runCatching { Typeface.create("sans-serif-rounded", Typeface.NORMAL) }
        .getOrElse { Typeface.DEFAULT },
)

val VidTypography = Typography(
    displayLarge = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.SansSerif),
    displayMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.SansSerif),
    displaySmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.SansSerif),
    headlineLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.SansSerif),
    headlineMedium = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.SansSerif),
    headlineSmall = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.SansSerif),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.SansSerif),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.SansSerif),
    titleSmall = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, fontFamily = FontFamily.SansSerif),
    bodyLarge = TextStyle(fontSize = 16.sp, fontFamily = FontFamily.SansSerif),
    bodyMedium = TextStyle(fontSize = 16.sp, fontFamily = FontFamily.SansSerif),
    bodySmall = TextStyle(fontSize = 14.sp, fontFamily = FontFamily.SansSerif),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFamily = FontFamily.SansSerif),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, fontFamily = FontFamily.SansSerif),
    labelSmall = TextStyle(fontSize = 12.sp, fontFamily = FontFamily.SansSerif),
)

/** 英文单词/词条专用圆体样式。 */
val Typography.word: TextStyle
    get() = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = WordFontFamily,
    )
