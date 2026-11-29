package com.vidlingo.core.ui

import androidx.compose.foundation.layout.sizeIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * v3.5.2 视觉/热区分离：视觉尺寸保持紧凑，命中区仍 ≥48dp。
 *
 * 用法（外层透明命中，内层绘制小巧视觉）：
 * ```
 * Box(
 *     Modifier.clickable(onClick = onClick).compactHit(),
 *     contentAlignment = Alignment.Center,
 * ) {
 *     Icon(..., modifier = Modifier.size(20.dp))   // 视觉只有 20dp
 * }
 * ```
 *
 * 与 `heightIn(min = 48.dp)` 的区别：后者会连同**有背景的容器一起撑到 48dp**，
 * 导致按钮/胶囊视觉臃肿；本扩展只约束外层的透明命中框，背景/边框仍画在内层小尺寸上。
 */
fun Modifier.compactHit(): Modifier = this.sizeIn(
    minWidth = CompactLayoutPolicy.HitTargetDp.dp,
    minHeight = CompactLayoutPolicy.HitTargetDp.dp,
)
