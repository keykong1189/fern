package com.vidlingo.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vidlingo.core.ui.VidLingoTheme

object SubtitleOnboardingPolicy {
    /** 没有任何字幕时才显示引导；已有 ASR/硬字幕/外挂字幕后自动让位给字幕列表。 */
    fun shouldShow(hasCues: Boolean, hasHardCues: Boolean): Boolean = !hasCues && !hasHardCues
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
    Column(
        modifier.fillMaxWidth()
            .heightIn(max = 300.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("这个视频还没有字幕，选一种方式开始", style = MaterialTheme.typography.titleSmall)
        Text(
            "画面里有文字 → 框选后识别画面字幕；只有声音 → 本机生成语音字幕；已有 SRT/VTT → 直接导入。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onAutoDetect, enabled = !autoBboxRunning, modifier = Modifier.fillMaxWidth()) {
            Text(if (autoBboxRunning) "正在自动识别字幕位置…" else "① 自动识别字幕位置（推荐）")
        }
        OutlinedButton(onClick = if (hasBbox) onOcr else onFrameSelect, modifier = Modifier.fillMaxWidth()) {
            Text(if (hasBbox) "识别画面字幕（已框选）" else "② 手动框选字幕区域")
        }
        OutlinedButton(onClick = onAsr, modifier = Modifier.fillMaxWidth()) {
            Text("③ 生成语音字幕（本机 ASR）")
        }
        OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
            Text("④ 导入 SRT / VTT 字幕")
        }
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
