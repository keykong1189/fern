@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.vidlingo.core.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.vidlingo.core.ui.soft.SoftMotion

/** 设置页「触觉反馈」开关（默认开）：由 VidLingoApp 从 DataStore 注入。 */
val LocalHapticsEnabled = compositionLocalOf { true }

/**
 * 同一按压只震动一次：全局 Indication 与 pressScale() 可能同时命中，
 * 用 90ms 去抖避免叠加成重震。宿主线程调用，无需加锁。
 */
internal object HapticPulse {
    private var lastNanos = 0L

    /** 由 VidLingoApp 在 DataStore 开关变化时同步，供全局 Indication 在按压时实时读取。 */
    var enabled: Boolean = true

    /** 仅供 JVM 单测复位去抖时钟。 */
    fun resetForTest() {
        lastNanos = 0L
        enabled = true
    }

    fun perform(haptics: HapticFeedback) {
        if (!enabled) return
        val now = System.nanoTime()
        if (now - lastNanos < SoftMotion.HapticDebounceMs * 1_000_000L) return
        lastNanos = now
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
}

/** 共享转场作用域。SharedTransitionLayout 不可用时为 null，封面转场自动降级为 Crossfade。 */
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalCoverVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

object CoverTransition {
    fun key(mediaId: String) = "cover-$mediaId"

    @OptIn(ExperimentalSharedTransitionApi::class)
    @Composable
    fun Modifier.sharedCover(mediaId: String): Modifier {
        val scope = LocalSharedTransitionScope.current ?: return this
        val visibility = LocalCoverVisibilityScope.current ?: return this
        return with(scope) {
            sharedElement(
                rememberSharedContentState(key(mediaId)),
                animatedVisibilityScope = visibility,
            )
        }
    }
}
