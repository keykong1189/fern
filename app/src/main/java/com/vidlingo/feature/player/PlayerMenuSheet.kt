package com.vidlingo.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidlingo.feature.subtitle.MaskMode
import com.vidlingo.core.ui.compactHit
import com.vidlingo.core.ui.pressScale

/**
 * v3.5 播放器「更多」菜单：两级结构。
 * 一级只有 6 个高频入口；二级页里有明确的分组，低频项收进「高级设置」组。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerMenuSheet(
    currentSpeed: Float,
    currentMask: MaskMode,
    singleCueLoop: Boolean,
    autoScroll: Boolean,
    hasBbox: Boolean = false,
    hasHardCues: Boolean,
    hardMaskVisible: Boolean = false,
    hasCueAlignment: Boolean = false,
    contentKind: com.vidlingo.core.database.ContentKind = com.vidlingo.core.database.ContentKind.LONG_FORM,
    containerColor: Color,
    onAction: (PlayerMoreAction, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var stack by remember { mutableStateOf(listOf(PlayerMenuPage.ROOT)) }
    val page = stack.last()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = containerColor,
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (stack.size > 1) {
                    IconButton(
                        onClick = { stack = stack.dropLast(1) },
                        modifier = Modifier.size(48.dp).pressScale(),
                    ) {
                        Icon(
                            Icons.Rounded.ArrowBack,
                            contentDescription = "返回上一级",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(2.dp))
                } else {
                    Spacer(Modifier.width(12.dp))
                }
                Text(
                    PlayerMenuCatalog.title(page),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                var lastGroup: String? = null
                PlayerMenuCatalog.entries(
                    page = page,
                    currentSpeed = currentSpeed,
                    currentMask = currentMask,
                    singleCueLoop = singleCueLoop,
                    autoScroll = autoScroll,
                    hasBbox = hasBbox,
                    hasHardCues = hasHardCues,
                    hardMaskVisible = hardMaskVisible,
                    hasCueAlignment = hasCueAlignment,
                    contentKind = contentKind,
                ).forEach { entry ->
                    // 同一分组只在第一项前渲染一次标题，避免「高级设置」重复刷屏。
                    if (entry.group != null && entry.group != lastGroup) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            entry.group,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                        )
                    }
                    lastGroup = entry.group
                    MenuRow(
                        label = entry.label,
                        hint = entry.hint,
                        checked = entry.checked,
                        onClick = {
                            val target = entry.page
                            if (target != null) {
                                stack = stack + target
                            } else {
                                entry.action?.let { onAction(it, entry.value) }
                                onDismiss()
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuRow(
    label: String,
    hint: String?,
    checked: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .pressScale()
            .compactHit()
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (hint != null) {
            Text(
                hint,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(6.dp))
        }
        if (checked) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = "当前选中",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** 菜单行点击后短暂高亮，避免用户误以为没反应。 */
@Composable
internal fun Modifier.menuRowBackground(active: Boolean): Modifier =
    if (active) this.background(Color.Transparent) else this
