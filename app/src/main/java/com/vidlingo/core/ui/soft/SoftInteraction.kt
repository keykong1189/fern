package com.vidlingo.core.ui.soft

import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidlingo.core.ui.theme.SoftTactile

/** v3.9 全局交互参数。所有动效/触觉/热区都从这里取，避免各页自行定义。 */
object SoftMotion {
    const val PressScale = 0.96f
    const val HapticDebounceMs = 90L
    const val FastMs = 180
    const val NormalMs = 260
    const val SlowMs = 420

    fun <T> fast(): FiniteAnimationSpec<T> = tween(durationMillis = FastMs, easing = EaseOutCubic)
    fun <T> normal(): FiniteAnimationSpec<T> = tween(durationMillis = NormalMs, easing = EaseOutCubic)
    fun pressSpring(): SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = 600f,
    )
}

enum class SoftState { LOADING, EMPTY, ERROR }

/** 状态文案与视觉策略，JVM 可单测。 */
object SoftInteractionPolicy {
    fun message(state: SoftState, detail: String? = null): String = when (state) {
        SoftState.LOADING -> "正在生长…"
        SoftState.EMPTY -> detail ?: "这里还没有内容"
        SoftState.ERROR -> detail ?: "出了点问题，请重试"
    }

    fun minHitDp(): Int = 48

    fun debounceMs(): Long = SoftMotion.HapticDebounceMs

    fun pressScale(): Float = SoftMotion.PressScale
}

/** 统一加载/空态/错误块：同色浮雕卡片，不用旧 V14 渐变与描边。 */
@Composable
fun SoftStateBlock(
    state: SoftState,
    detail: String? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSoftPalette.current
    val shape = RoundedCornerShape(SoftTactile.RadiusCard)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 120.dp)
            .shadow(8.dp, shape, ambientColor = palette.raisedAmbient, spotColor = palette.raisedSpot)
            .clip(shape)
            .background(palette.card)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (state == SoftState.LOADING) {
            CircularProgressIndicator(color = palette.growth, strokeWidth = 2.dp)
        }
        Text(
            SoftInteractionPolicy.message(state, detail),
            color = if (state == SoftState.ERROR) palette.bloom else palette.textSecondary,
            fontSize = 13.sp,
            fontWeight = if (state == SoftState.ERROR) FontWeight.Medium else FontWeight.Normal,
            textAlign = TextAlign.Center,
        )
    }
}

/** 所有 BottomSheet / Dialog 的统一起始面：同色、30dp 圆角、无 1px 描边。 */
@Composable
fun SoftSheetSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val palette = LocalSoftPalette.current
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = SoftTactile.RadiusCard, topEnd = SoftTactile.RadiusCard))
            .background(palette.card),
    ) { content() }
}
