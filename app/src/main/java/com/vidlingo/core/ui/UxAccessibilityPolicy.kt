package com.vidlingo.core.ui

import androidx.compose.ui.graphics.Color

/**
 * v3.2 无障碍基线：所有可点击控件热区 ≥48dp；正文/小字对比度 ≥4.5:1。
 * 纯 Kotlin 实现，便于 JVM 单测回归，防止后续视觉改动悄悄降级。
 */
object UxAccessibilityPolicy {
    const val MinTouchTargetDp: Int = 48
    const val MinTextContrastRatio: Float = 4.5f

    fun isTouchTargetCompliant(widthDp: Int, heightDp: Int): Boolean =
        widthDp >= MinTouchTargetDp && heightDp >= MinTouchTargetDp

    fun contrastRatio(foreground: Color, background: Color): Float {
        val fg = foreground.luminance()
        val bg = background.luminance()
        val hi = maxOf(fg, bg)
        val lo = minOf(fg, bg)
        return (hi + 0.05f) / (lo + 0.05f)
    }

    private fun Color.luminance(): Float {
        fun linear(channel: Float): Float = if (channel <= 0.03928f) {
            channel / 12.92f
        } else {
            Math.pow(((channel + 0.055) / 1.055), 2.4).toFloat()
        }
        return 0.2126f * linear(red) + 0.7152f * linear(green) + 0.0722f * linear(blue)
    }
}
