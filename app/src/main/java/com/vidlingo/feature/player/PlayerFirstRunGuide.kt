package com.vidlingo.feature.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * v3.5 首次引导：第一次进入播放器时浮出半透明指引层，
 * 告诉用户「点字幕可以查词和收藏，收藏的内容会自动进入复习」，把两个页面的关系讲清楚。
 */
@Composable
fun PlayerFirstRunGuide(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = true,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(180)),
        modifier = modifier,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 0.dp)
                .background(Color(0x8A0A0E10), RoundedCornerShape(18.dp))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(28.dp).clip(CircleShape).background(Color(0x339FD07B)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Subtitles,
                            contentDescription = null,
                            tint = Color(0xFF9FD07B),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "点字幕可以查词和收藏，收藏的内容会自动进入复习。",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF55761B),
                            contentColor = Color.White,
                        ),
                        modifier = Modifier,
                    ) {
                        Text("知道了", fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

/** 引导层用的次级说明文案（浅色/深色都可读）。 */
@Composable
internal fun guideHintColor(): Color =
    if (MaterialTheme.colorScheme.background == com.vidlingo.core.ui.theme.VidLingoColors.BackgroundDark) {
        Color(0xFFB8C4BC)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
