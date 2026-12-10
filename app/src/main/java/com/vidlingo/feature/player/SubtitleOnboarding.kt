package com.vidlingo.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vidlingo.core.ui.VidLingoTheme
import com.vidlingo.core.ui.soft.LocalSoftPalette

object SubtitleOnboardingPolicy {
    /** 没有任何字幕时才显示引导；已有 ASR/硬字幕/外挂字幕后自动让位给字幕列表。 */
    fun shouldShow(hasCues: Boolean, hasHardCues: Boolean): Boolean = !hasCues && !hasHardCues

    /** v3.9 宽屏用 2 列，避免第 3/4 个按钮被播放器控制区裁切。 */
    fun columns(widthDp: Int): Int = if (widthDp >= 600) 2 else 1

    /** 无字幕时视频占满可用舞台，不再为常驻字幕面板留白。 */
    fun useFullStage(showGuide: Boolean): Boolean = showGuide

    /** 四档字幕来源：宽屏两行、窄屏四行。 */
    fun rows(count: Int, widthDp: Int): Int {
        val cols = columns(widthDp)
        return (count + cols - 1) / cols
    }
}

/** 导入视频后的第一步引导：明确告诉用户三种字幕来源各适合什么场景。 */
@Composable
fun SubtitleOnboarding(
    hasBbox: Boolean,
    autoBboxRunning: Boolean = false,
    onFrameSelect: () -> Unit,
    onAutoDetect: () -> Unit,
    onOcr: () -> Unit,
    onAsr: () -> Unit,
    onImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier.fillMaxWidth()
            .heightIn(max = 300.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        val columns = SubtitleOnboardingPolicy.columns(maxWidth.value.toInt())
        val palette = LocalSoftPalette.current
        val actions = listOf(
            OnboardingAction(
                if (autoBboxRunning) "正在自动识别字幕位置…" else "① 自动识别字幕位置（推荐）",
                onAutoDetect,
                !autoBboxRunning,
            ),
            OnboardingAction(
                if (hasBbox) "识别画面字幕（已框选）" else "② 手动框选字幕区域",
                if (hasBbox) onOcr else onFrameSelect,
                true,
            ),
            OnboardingAction("③ 生成语音字幕（本机 ASR）", onAsr, true),
            OnboardingAction("④ 导入 SRT / VTT 字幕", onImport, true),
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("这个视频还没有字幕，选一种方式开始", style = MaterialTheme.typography.titleSmall)
            Text(
                "画面里有文字 → 框选后识别画面字幕；只有声音 → 本机生成语音字幕；已有 SRT/VTT → 直接导入。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            actions.chunked(columns).forEach { rowActions ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowActions.forEach { action ->
                        OnboardingButton(
                            action = action,
                            modifier = Modifier.weight(1f),
                            palette = palette,
                        )
                    }
                }
            }
        }
    }
}

private data class OnboardingAction(
    val label: String,
    val onClick: () -> Unit,
    val enabled: Boolean,
)

@Composable
private fun OnboardingButton(
    action: OnboardingAction,
    modifier: Modifier = Modifier,
    palette: com.vidlingo.core.ui.theme.SoftPalette,
) {
    val primary = action.label.startsWith("①")
    Button(
        onClick = action.onClick,
        enabled = action.enabled,
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) palette.growth else palette.card,
            contentColor = if (primary) palette.canvas else palette.textPrimary,
        ),
    ) {
        Text(action.label, maxLines = 1)
    }
}

@Preview(widthDp = 360, showBackground = true)
@Composable
private fun SubtitleOnboardingPreview() = VidLingoTheme {
    SubtitleOnboarding(
        hasBbox = false,
        onFrameSelect = {},
        onAutoDetect = {},
        onOcr = {},
        onAsr = {},
        onImport = {},
    )
}
