package com.vidlingo.core.ui

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.vidlingo.core.storage.ThemeMode
import com.vidlingo.core.ui.theme.VidDarkColorScheme
import com.vidlingo.core.ui.theme.VidLightColorScheme
import com.vidlingo.core.ui.theme.VidShapes
import com.vidlingo.core.ui.theme.VidTypography
import com.vidlingo.core.ui.soft.LocalSoftPalette
import com.vidlingo.core.ui.soft.SoftShapes
import com.vidlingo.core.ui.soft.SoftTheme
import com.vidlingo.core.ui.soft.SoftTypography
import com.vidlingo.core.ui.soft.softColorScheme

/** 供页面选择「晨雾微光」浅/深配色的局部开关。 */
val LocalIsDarkTheme = compositionLocalOf { false }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VidLingoTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    // v3.5.2：撤销 v3.2「无障碍适配」对所有 M3 组件强制 48dp 的全局放大。
    // 视觉回归精致紧凑；可点击热区改由各控件显式 compactHit() 透明 padding 兜底。
    CompositionLocalProvider(
        LocalIsDarkTheme provides darkTheme,
        LocalMinimumInteractiveComponentSize provides 0.dp,
    ) {
        SoftTheme(isDark = darkTheme) {
        val softPalette = LocalSoftPalette.current
        MaterialTheme(
            colorScheme = softColorScheme(softPalette, darkTheme),
            typography = SoftTypography,
            shapes = SoftShapes,
        ) {
            // v3.9：全局按压反馈跟随 Soft 色板；触觉走 LocalHapticsEnabled，
            // 节点内 90ms 去抖避免与 pressScale 双震。
            val rippleColor = softPalette.growth.copy(alpha = if (darkTheme) 0.34f else 0.22f)
            val haptics = LocalHapticFeedback.current
            val feedback = remember(rippleColor, haptics) {
                FeedbackIndication(ripple(color = rippleColor), haptics)
            }
            CompositionLocalProvider(
                LocalIndication provides feedback,
                LocalRippleConfiguration provides RippleConfiguration(color = rippleColor),
                content = content,
            )
        }
        }
    }
}
