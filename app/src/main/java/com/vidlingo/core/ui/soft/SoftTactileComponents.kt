package com.vidlingo.core.ui.soft

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import com.vidlingo.core.ui.VidLingoTheme
import com.vidlingo.core.ui.theme.SoftTactile

/**
 * Phase 1 预览组件：只展示 token 形态，不接入任何页面。
 * 真正的 shadow 在这里用单层 elevation 近似双阴影；双阴影参数仍在 [SoftTactile] 中定义并单测。
 */
@Composable
private fun Modifier.softSurface(
    pressed: Boolean,
    shape: RoundedCornerShape = RoundedCornerShape(SoftTactile.RadiusCard),
): Modifier {
    val palette = LocalSoftPalette.current
    val elevation = if (pressed) 0.dp else 10.dp
    val ambient = if (pressed) palette.pressedAmbient else palette.raisedAmbient
    val spot = if (pressed) palette.pressedSpot else palette.raisedSpot
    return this
        .shadow(elevation = elevation, shape = shape, ambientColor = ambient, spotColor = spot)
        .background(palette.card, shape)
}

@Composable
fun SoftCard(
    title: String,
    subtitle: String? = null,
    pressed: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSoftPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .softSurface(pressed)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            title,
            color = palette.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
        if (subtitle != null) {
            Text(subtitle, color = palette.textSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
fun SoftPill(
    text: String,
    tone: Color = Color.Unspecified,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSoftPalette.current
    val tint = if (tone == Color.Unspecified) palette.growth else tone
    Row(
        modifier = modifier
            .softSurface(pressed = false, shape = RoundedCornerShape(SoftTactile.RadiusPill))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = tint, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

/** 蕨叶标记：叶脉从主茎两侧生长，呼应 Fern 名称。 */
@Composable
fun SoftLeafMark(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    color: Color = Color.Unspecified,
) {
    val palette = LocalSoftPalette.current
    val tint = if (color == Color.Unspecified) palette.growth else color
    val side = size
    Canvas(modifier.size(side)) {
        val w = side.toPx()
        val h = side.toPx()
        drawLine(
            color = tint,
            start = Offset(w * 0.50f, h * 0.86f),
            end = Offset(w * 0.50f, h * 0.12f),
            strokeWidth = w * 0.045f,
            cap = StrokeCap.Round,
        )
        for (i in 0..4) {
            val y = h * (0.22f + i * 0.13f)
            val len = w * (0.30f - i * 0.035f)
            drawLine(
                color = tint,
                start = Offset(w * 0.50f, y),
                end = Offset(w * 0.50f - len, y - len * 0.62f),
                strokeWidth = w * 0.030f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = tint,
                start = Offset(w * 0.50f, y),
                end = Offset(w * 0.50f + len, y - len * 0.62f),
                strokeWidth = w * 0.030f,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun SoftTactileComponentsSample() {
    val palette = LocalSoftPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.canvas)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SoftLeafMark(size = 44.dp)
            Text(
                "Fern · Soft Tactile",
                color = palette.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        SoftCard("今日目标  3 / 5", "再做 2 次复习即可达标")
        SoftCard("凹陷 = 进行中", "叶面下压 · 已选中", pressed = true)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SoftPill("连胜 12 天", palette.bloom)
            SoftPill("水滴 240")
        }
    }
}

@Preview(name = "Soft Tactile Components Dark", showBackground = true, widthDp = 393, heightDp = 340)
@Composable
private fun SoftTactileComponentsDarkPreview() {
    VidLingoTheme {
        SoftTheme(isDark = true) { SoftTactileComponentsSample() }
    }
}

@Preview(name = "Soft Tactile Components Light", showBackground = true, widthDp = 393, heightDp = 340)
@Composable
private fun SoftTactileComponentsLightPreview() {
    VidLingoTheme {
        SoftTheme(isDark = false) { SoftTactileComponentsSample() }
    }
}
