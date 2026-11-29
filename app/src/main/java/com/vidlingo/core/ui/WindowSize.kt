package com.vidlingo.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

enum class WindowSize { COMPACT, MEDIUM, EXPANDED }

/**
 * 断点：COMPACT(<600dp) / MEDIUM(600-840dp) / EXPANDED(>=840dp)。
 * v2.5 折叠屏降级：用 smallestScreenWidthDp 推定折叠/展开态——展开后当前宽度
 * 明显大于最小宽度时视为 unfolded，布局自动落入 EXPANDED（多栏）；
 * 合盖态保持 COMPACT/MEDIUM 单栏，避免铰链两侧内容被切断。
 * 精细铰链角度监听需 androidx.window:window-info，当前按项目约束不引入新依赖。
 */
@Composable
fun rememberWindowSize(): WindowSize {
    val config = LocalConfiguration.current
    val width = config.screenWidthDp
    val minWidth = config.smallestScreenWidthDp.coerceAtLeast(1)
    val unfolded = width >= minWidth + 240
    return when {
        unfolded && width >= 600 -> WindowSize.EXPANDED
        width < 600 -> WindowSize.COMPACT
        width < 840 -> WindowSize.MEDIUM
        else -> WindowSize.EXPANDED
    }
}
