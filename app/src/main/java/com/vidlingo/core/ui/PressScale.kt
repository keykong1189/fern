package com.vidlingo.core.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import com.vidlingo.core.ui.soft.SoftMotion

/**
 * 全局物理按压反馈：按下缩放 0.96，松开 spring 回弹。
 * 不消费指针事件，可叠加在任意 .clickable() 之后，不干扰原有点击/长按。
 */
@Composable
fun Modifier.pressScale(): Modifier {
    val haptics = LocalHapticFeedback.current
    val hapticsEnabled = LocalHapticsEnabled.current
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) SoftMotion.PressScale else 1f,
        animationSpec = SoftMotion.pressSpring(),
        label = "press_scale",
    )
    return this
        .pointerInput(hapticsEnabled) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                pressed = true
                // TextHandleMove 是 Android 上最轻的一档反馈；开关关闭时完全静默。
                if (hapticsEnabled) HapticPulse.perform(haptics)
                do {
                    val event = awaitPointerEvent()
                } while (event.changes.any { it.pressed })
                pressed = false
            }
        }
        .graphicsLayer { scaleX = scale; scaleY = scale }
}
