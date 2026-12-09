package com.vidlingo.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * v1.8 全局错误边界：组合期异常不闪退，改为「植物枯萎了，点击重试」。
 * 异步/播放器异常由全局 UncaughtExceptionHandler（RecoveryActivity）兜底。
 */
@Composable
@Suppress("ILLEGAL_TRY_CATCH_AROUND_COMPOSABLE")
fun AppErrorBoundary(content: @Composable () -> Unit) {
    val state = rememberErrorBoundaryState()
    key(state.retryKey) {
        if (state.failure == null) {
            // Compose 编译器 2.3 禁止在 inline 的 runCatching 内调用 Composable；
            // 直接用 try/catch 保持「组合期异常降级为枯萎页」的原有语义。
            try {
                content()
            } catch (t: Throwable) {
                state.failure = t
            }
        } else {
            WiltedScreen(onRetry = state::retry)
        }
    }
}

private class ErrorBoundaryState {
    var failure: Throwable? = null
    var retryKey: Int = 0
        private set

    fun retry() {
        failure = null
        retryKey++
    }
}

@Composable
private fun rememberErrorBoundaryState(): ErrorBoundaryState =
    androidx.compose.runtime.remember { ErrorBoundaryState() }

@Composable
private fun WiltedScreen(onRetry: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("🥀", fontSize = 56.sp)
        Spacer(Modifier.height(16.dp))
        Text(
            "植物枯萎了，点击重试",
            fontSize = 18.sp,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "数据仍安全保存在本地，重试即可回到绿洲。",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Text(
            "重试",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.primary)
                .clickable(onClick = onRetry)
                .pressScale()
                .padding(horizontal = 28.dp, vertical = 12.dp),
        )
    }
}
