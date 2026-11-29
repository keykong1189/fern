package com.vidlingo.feature.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidlingo.core.mastery.QuickGloss

private val TooltipSurface = Color(0xE6202A22)
private val TooltipBorder = Color(0x66A8C98B)
private val TooltipGreen = Color(0xFF9FD07B)
private val TooltipMuted = Color(0xFFB8C4BC)

/**
 * v3.4.1 轻量查词浮层：半透明、屏幕偏下方居中、位于字幕气泡之上。
 * 点击空白（scrim）即消失；浮层内部按钮不会穿透到 scrim。
 */
@Composable
fun WordTooltip(
    gloss: QuickGloss,
    onDetails: () -> Unit,
    onFavorite: () -> Unit,
    onDismiss: () -> Unit,
    bottomOffset: Dp = 112.dp,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize()) {
        // 空白遮罩：极淡，不挡人物主体；点一下收起浮层。
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0x2E000000))
                .clickable(onClick = onDismiss),
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 20.dp, end = 20.dp, bottom = bottomOffset)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(TooltipSurface)
                .border(1.dp, TooltipBorder, RoundedCornerShape(18.dp))
                .clickable(onClick = {})
                .padding(horizontal = 16.dp, vertical = 13.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    gloss.word,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                if (gloss.ipa.isNotBlank()) {
                    Text(gloss.ipa, color = TooltipMuted, fontSize = 12.sp, maxLines = 1)
                }
                gloss.level?.let {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        it.name,
                        color = TooltipGreen,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0x33A8C98B))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(Modifier.heightIn(min = 6.dp))
            Text(
                gloss.meaning,
                color = Color(0xFFF1F5EE),
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (gloss.contextZh.isNotBlank()) {
                Spacer(Modifier.heightIn(min = 4.dp))
                Text(
                    "语境 · ${gloss.contextZh}",
                    color = TooltipMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.heightIn(min = 10.dp))
            Row {
                OutlinedButton(
                    onClick = onDetails,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TooltipGreen),
                    border = BorderStroke(1.dp, TooltipBorder),
                ) {
                    Text("详情", fontSize = 13.sp)
                }
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = onFavorite,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF55761B),
                        contentColor = Color.White,
                    ),
                ) {
                    Text("收藏", fontSize = 13.sp)
                }
            }
        }
    }
}
