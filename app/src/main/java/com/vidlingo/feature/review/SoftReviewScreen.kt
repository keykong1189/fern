package com.vidlingo.feature.review

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidlingo.core.database.CardType
import com.vidlingo.core.database.Rating
import com.vidlingo.core.database.ReviewCard
import com.vidlingo.core.storage.XpManager
import com.vidlingo.core.storage.XpState
import com.vidlingo.core.ui.LocalIsDarkTheme
import com.vidlingo.core.ui.VidLingoTheme
import com.vidlingo.core.ui.WindowSize
import com.vidlingo.core.ui.pressScale
import com.vidlingo.core.ui.soft.LocalSoftPalette
import com.vidlingo.core.ui.soft.SoftCard
import com.vidlingo.core.ui.soft.SoftPill
import com.vidlingo.core.ui.soft.SoftTheme
import com.vidlingo.core.ui.theme.SoftTactile

/**
 * v3.9 Soft Tactile 复习页。
 *
 * 与既有 ReviewContent 签名一致，额外用 [clipContent] 复用原 ClipPlayer / AudioClipBox，
 * 避免把 Media3 逻辑搬进纯 UI 文件。
 */
@Composable
fun SoftReviewContent(
    dueCount: Int,
    card: ReviewCard?,
    mediaUri: String,
    reviewedToday: Int = 0,
    xpState: XpState = XpState(),
    showAnswer: Boolean,
    onShowAnswer: () -> Unit,
    onGrade: (Rating) -> Unit,
    modifier: Modifier = Modifier,
    previewMode: Boolean = false,
    clipContent: (@Composable (Modifier) -> Unit)? = null,
) {
    SoftTheme(isDark = LocalIsDarkTheme.current) {
        val palette = LocalSoftPalette.current
        val finished = SoftReviewPolicy.finished(card != null, dueCount)
        Box(modifier.fillMaxSize().background(palette.canvas)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (finished) {
                    SoftFinishCard(xpState)
                } else {
                    val total = (dueCount + reviewedToday).coerceAtLeast(1)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "复习",
                            color = palette.textPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        SoftRingProgress(SoftReviewPolicy.progress(reviewedToday, dueCount))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "$reviewedToday/$total",
                            color = palette.growth,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("剩 $dueCount", color = palette.textSecondary, fontSize = 11.sp)
                    }

                    SoftCard(
                        title = if (card == null) "暂无待复习卡片" else card.front,
                        subtitle = if (card == null) "导入视频并生成字幕后即可开始复习" else "轻点卡片查看提示",
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .clickable { if (!showAnswer) onShowAnswer() }
                            .pressScale(),
                    )

                    if (card != null) {
                        SoftPill(if (card.type == CardType.SENTENCE) "句子" else "单词")
                        val clipModifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(SoftTactile.RadiusButton))
                        if (clipContent != null) {
                            clipContent(clipModifier)
                        } else {
                            Box(
                                clipModifier.background(
                                    androidx.compose.ui.graphics.Brush.verticalGradient(
                                        listOf(palette.coverStart, palette.coverEnd),
                                    ),
                                ),
                            )
                        }
                        AnimatedVisibility(
                            visible = showAnswer,
                            enter = fadeIn() + expandVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessLow,
                                ),
                            ),
                        ) {
                            SoftCard(
                                title = card.back,
                                subtitle = card.contextSentence.takeIf { it.isNotBlank() },
                                modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
                            )
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth().widthIn(max = 560.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Rating.entries.forEach { rating ->
                            SoftRatingButton(rating, card != null, Modifier.weight(1f)) { onGrade(rating) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SoftRingProgress(progress: Float) {
    val palette = LocalSoftPalette.current
    val angle = (progress.coerceIn(0f, 1f) * 360f)
    Canvas(Modifier.size(28.dp)) {
        val stroke = 3.dp.toPx()
        drawArc(
            color = palette.card,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(stroke, stroke),
            size = Size(size.width - stroke * 2, size.height - stroke * 2),
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
        drawArc(
            color = palette.growth,
            startAngle = -90f,
            sweepAngle = angle,
            useCenter = false,
            topLeft = Offset(stroke, stroke),
            size = Size(size.width - stroke * 2, size.height - stroke * 2),
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun SoftRatingButton(
    rating: Rating,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalSoftPalette.current
    val shape = RoundedCornerShape(50)
    val tone = when (rating) {
        Rating.AGAIN -> palette.bloom
        Rating.HARD -> palette.textSecondary
        Rating.GOOD -> palette.growth
        Rating.EASY -> palette.textPrimary
    }
    Box(
        modifier
            .shadow(
                8.dp,
                shape,
                ambientColor = palette.raisedAmbient,
                spotColor = palette.raisedSpot,
            )
            .clip(shape)
            .background(palette.card)
            .clickable(enabled = enabled) { onClick() }
            .pressScale()
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            SoftReviewPolicy.ratingLabel(rating),
            color = tone,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun SoftFinishCard(xpState: XpState) {
    SoftCard(
        title = "今日复习完成",
        subtitle = "今日 ${xpState.todayXp} / ${XpManager.DAILY_GOAL_XP} XP · 连胜 ${xpState.streakDays} 天",
        modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
    )
    SoftPill("明天再来浇水")
}

private fun sampleCard() = ReviewCard(
    id = "c1",
    type = CardType.WORD,
    front = "resilient",
    back = "有韧性的；能快速恢复的",
    mediaItemId = "m1",
    clipStartMs = 12_000L,
    clipEndMs = 15_000L,
    contextSentence = "A resilient learner keeps going after mistakes.",
    dueAt = 0L,
)

@Preview(name = "Soft Review Phone Dark", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun SoftReviewPhoneDarkPreview() {
    VidLingoTheme {
        SoftTheme(isDark = true) {
            SoftReviewContent(
                dueCount = 4,
                card = sampleCard(),
                mediaUri = "",
                reviewedToday = 2,
                showAnswer = false,
                onShowAnswer = {},
                onGrade = {},
            )
        }
    }
}

@Preview(name = "Soft Review Phone Light Answer", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun SoftReviewPhoneLightPreview() {
    VidLingoTheme {
        SoftTheme(isDark = false) {
            SoftReviewContent(
                dueCount = 4,
                card = sampleCard(),
                mediaUri = "",
                reviewedToday = 2,
                xpState = XpState(todayXp = 60, streakDays = 5, lastStudyDate = "2026-12-10"),
                showAnswer = true,
                onShowAnswer = {},
                onGrade = {},
            )
        }
    }
}

@Preview(name = "Soft Review Tablet", showBackground = true, widthDp = 1180, heightDp = 820)
@Composable
private fun SoftReviewTabletPreview() {
    VidLingoTheme {
        SoftTheme(isDark = true) {
            SoftReviewContent(
                dueCount = 0,
                card = null,
                mediaUri = "",
                xpState = XpState(todayXp = 100, streakDays = 9, lastStudyDate = "2026-12-10"),
                showAnswer = false,
                onShowAnswer = {},
                onGrade = {},
            )
        }
    }
}
