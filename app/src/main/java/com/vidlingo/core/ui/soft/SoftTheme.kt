package com.vidlingo.core.ui.soft

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import com.vidlingo.core.ui.theme.SoftPalette
import com.vidlingo.core.ui.theme.SoftTactile

/** 当前 Soft Tactile 色板；默认深色，接入页面时用 [SoftTheme] 按系统主题切换。 */
val LocalSoftPalette = compositionLocalOf<SoftPalette> { SoftTactile.Dark }

@Composable
fun SoftTheme(
    isDark: Boolean,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalSoftPalette provides SoftTactile.forTheme(isDark)) {
        content()
    }
}
