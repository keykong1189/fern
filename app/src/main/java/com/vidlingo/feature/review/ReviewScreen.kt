package com.vidlingo.feature.review

import com.vidlingo.core.ui.compactHit

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.vidlingo.core.database.CardType
import com.vidlingo.core.database.Rating
import com.vidlingo.core.database.ReviewCard
import com.vidlingo.core.storage.XpManager
import com.vidlingo.core.storage.XpState
import com.vidlingo.core.ui.LocalIsDarkTheme
import com.vidlingo.core.ui.MorningMistBackground
import com.vidlingo.core.ui.pressScale
import com.vidlingo.core.ui.VidLingoTheme
import com.vidlingo.core.ui.theme.VidLingoColors
import kotlinx.coroutines.delay

private object V14 {
    @Composable fun bg() = androidx.compose.material3.MaterialTheme.colorScheme.background
    @Composable fun surface() = androidx.compose.material3.MaterialTheme.colorScheme.surface
    @Composable fun text() = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
    @Composable fun sub() = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
    @Composable fun chip() = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant
    @Composable fun primary() = androidx.compose.material3.MaterialTheme.colorScheme.primary
    @Composable fun primarySoft() = androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer
}

@Composable
fun ReviewScreen(
    viewModel: ReviewViewModel,
    modifier: Modifier = Modifier,
) {
    val count by viewModel.dueCount.collectAsState()
    val card by viewModel.currentCard.collectAsState()
    val uri by viewModel.currentUri.collectAsState()
    val reviewed by viewModel.reviewedToday.collectAsState()
    val xpState by viewModel.xpState.collectAsState()
    var showAnswer by remember(card?.id) { mutableStateOf(false) }

    SoftReviewContent(
        dueCount = count,
        card = card,
        mediaUri = uri,
        reviewedToday = reviewed,
        xpState = xpState,
        showAnswer = showAnswer,
        onShowAnswer = { showAnswer = true },
        onGrade = { rating ->
            card?.let { viewModel.grade(it, rating) }
            showAnswer = false
        },
        modifier = modifier,
        clipContent = { clipModifier ->
            val audioOnly = card?.let {
                ReviewClipPolicy.useAudioFallback(it.mediaItemId, uri, it.clipStartMs, it.clipEndMs)
            } ?: true
            if (audioOnly) {
                AudioClipBox(card = card, modifier = clipModifier)
            } else {
                ClipPlayer(card = card, uri = uri, previewMode = false, modifier = clipModifier)
            }
        },
    )
}

@Composable
internal fun ReviewContent(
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
) {
    // 今日全部复习完（或本来就没有到期卡）都显示完成页；XP 取 DataStore 真实累计值。
    val finished = card == null && dueCount == 0
    // v3.5.4：不再用 AnimatedContent 同时保留两棵子树——旧 CardScreen 的 PlayerView(SurfaceView)
    // 会在切完成页时浮在 Compose 内容之上挡住 XP 徽章。直接条件分支让旧视频节点立刻销毁。
    if (finished) {
        FinishScreen(xpState, modifier)
    } else {
        CardScreen(
            dueCount = dueCount,
            reviewedToday = reviewedToday,
            card = card,
            mediaUri = mediaUri,
            showAnswer = showAnswer,
            onShowAnswer = onShowAnswer,
            onGrade = onGrade,
            modifier = modifier,
            previewMode = previewMode,
        )
    }
}

@Composable
private fun CardScreen(
    dueCount: Int,
    reviewedToday: Int,
    card: ReviewCard?,
    mediaUri: String,
    showAnswer: Boolean,
    onShowAnswer: () -> Unit,
    onGrade: (Rating) -> Unit,
    modifier: Modifier,
    previewMode: Boolean,
) {
    val total = (dueCount + reviewedToday).coerceAtLeast(1)
    val progress = reviewedToday.toFloat() / total
    Box(modifier.fillMaxSize().background(V14.bg())) {
        MorningMistBackground(Modifier.matchParentSize())
        Column(
            Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 22.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("复习", fontSize = 20.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    color = V14.text(), modifier = Modifier.weight(1f))
                // v3.5.4：环形进度放大 + 明确的「已复习/总数」文字，不用再猜还剩几张。
                RingProgress(progress = progress, color = V14.primary())
                Spacer(Modifier.width(5.dp))
                Text(
                    "$reviewedToday/$total",
                    fontSize = 13.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    color = V14.primary(),
                )
                Spacer(Modifier.width(5.dp))
                Text("剩 $dueCount", fontSize = 11.sp, color = V14.sub())
            }
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .shadow(24.dp, RoundedCornerShape(28.dp), ambientColor = VidLingoColors.ShadowWarm, spotColor = VidLingoColors.ShadowCool)
                    .clip(RoundedCornerShape(28.dp))
                    .background(V14.surface())
                    .clickable { if (!showAnswer) onShowAnswer() }
                    .pressScale()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.clip(RoundedCornerShape(50.dp)).background(V14.primarySoft())
                        .padding(horizontal = 11.dp, vertical = 4.dp)) {
                        Text(if (card?.type == CardType.SENTENCE) "句子" else "单词", fontSize = 11.sp, color = V14.primary())
                    }
                    Spacer(Modifier.height(8.dp))
                    val clipModifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(16.dp))
                    val audioOnly = card?.let {
                        ReviewClipPolicy.useAudioFallback(it.mediaItemId, mediaUri, it.clipStartMs, it.clipEndMs)
                    } ?: true
                    if (audioOnly) {
                        AudioClipBox(card = card, modifier = clipModifier)
                    } else {
                        ClipPlayer(
                            card = card,
                            uri = mediaUri,
                            previewMode = previewMode,
                            modifier = clipModifier,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (card == null) "暂无待复习卡片"
                        else if (card.type == CardType.WORD) "${card.front}\n什么意思？"
                        else "${card.front}\n请说出英文",
                        fontSize = 26.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        color = V14.text(), textAlign = TextAlign.Center,
                    )
                    AnimatedVisibility(
                        visible = showAnswer && card != null,
                        enter = fadeIn(tween(220)) + expandVertically(
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
                        ),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Spacer(Modifier.height(18.dp))
                            Text(card?.back.orEmpty(), fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                color = V14.primary(), textAlign = TextAlign.Center)
                            Spacer(Modifier.height(10.dp))
                            Text(card?.contextSentence.orEmpty(), fontSize = 13.sp, color = V14.sub(), textAlign = TextAlign.Center)
                        }
                    }
                    if (!showAnswer && card != null) {
                        Spacer(Modifier.height(8.dp))
                        Text("轻点卡片查看提示", fontSize = 11.sp, color = V14.sub())
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().widthIn(max = 560.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Rating.entries.forEach { rating ->
                    // v3.5.4：深莫兰迪底色 + 1dp 极细描边，深色背景下边界一眼可辨。
                    val bg = if (LocalIsDarkTheme.current) {
                        when (rating) {
                            Rating.AGAIN -> Color(0xFF3E4B46)
                            Rating.HARD -> Color(0xFF4C4838)
                            Rating.GOOD -> Color(0xFF354E3E)
                            Rating.EASY -> Color(0xFF3B4858)
                        }
                    } else {
                        when (rating) {
                            Rating.AGAIN -> Color(0xFFE6D2CC)
                            Rating.HARD -> Color(0xFFE8DFC8)
                            Rating.GOOD -> Color(0xFFD6E2D2)
                            Rating.EASY -> Color(0xFFD9E2E6)
                        }
                    }
                    val outline = if (LocalIsDarkTheme.current) Color(0xFF8FAC98) else bg.copy(alpha = 0.65f)
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(50.dp))
                            .background(bg)
                            .border(1.dp, outline, RoundedCornerShape(50.dp))
                            .clickable(enabled = card != null) { onGrade(rating) }
                            .pressScale()
                            .compactHit()
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(rating.name.lowercase().replaceFirstChar { it.uppercase() },
                            fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                            color = if (LocalIsDarkTheme.current) Color(0xFFE8F0E8) else V14.text())
                    }
                }
            }
        }
    }
}

/** 无精准画面时的纯音频兜底：用系统 TTS 读当前句，不引入额外依赖。 */
@Composable
private fun AudioClipBox(card: ReviewCard?, modifier: Modifier) {
    val context = LocalContext.current
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) engine?.setLanguage(java.util.Locale.US)
        }
        tts = engine
        onDispose {
            engine?.shutdown()
            tts = null
        }
    }
    Box(
        modifier
            .background(V14.chip().copy(alpha = 0.45f))
            .border(1.dp, V14.primary().copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .clickable {
                val text = card?.contextSentence?.takeIf { it.isNotBlank() } ?: card?.front.orEmpty()
                if (text.isNotBlank()) {
                    tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "review_audio")
                }
            }
            .pressScale(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.VolumeUp, contentDescription = "播放这句音频", tint = V14.primary(), modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(4.dp))
            Text("轻点播放这句音频", fontSize = 11.sp, color = V14.sub())
        }
    }
}

@Composable
private fun RingProgress(progress: Float, color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        drawArc(color.copy(alpha = 0.18f), 0f, 360f, useCenter = false, style = stroke)
        drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), useCenter = false, style = stroke)
    }
}

@Composable
private fun FinishScreen(xpState: XpState, modifier: Modifier) {
    val fall by rememberInfiniteTransition(label = "leaf_fall").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable<Float>(tween<Float>(11_000, easing = LinearEasing), RepeatMode.Restart),
        label = "leaf_progress",
    )
    val leafDark = LocalIsDarkTheme.current
    Box(modifier.fillMaxSize().background(V14.bg())) {
        Canvas(Modifier.matchParentSize()) {
            val canvasSize = this.size
            val leafColor = if (leafDark) {
                Color(0xFF8FBC8F).copy(alpha = 0.05f)
            } else {
                Color(0xFF6B8E23).copy(alpha = 0.06f)
            }
            repeat(3) { index ->
                val progress = (fall + index * 0.37f) % 1f
                val x = canvasSize.width * (0.18f + 0.27f * index) +
                    kotlin.math.sin(progress * 6.28f + index) * 26f
                val y = -40f + progress * (canvasSize.height + 120f)
                rotate(progress * 360f + index * 70f) {
                    drawOval(leafColor, topLeft = Offset(x, y), size = Size(16f, 8f))
                }
            }
        }
        MorningMistBackground(Modifier.matchParentSize())
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val softColor = V14.primarySoft()
            val primaryColor = V14.primary()
            Canvas(Modifier.size(160.dp)) {
                drawCircle(softColor, radius = size.minDimension * 0.48f, center = center)
                drawCircle(primaryColor.copy(alpha = 0.14f), radius = size.minDimension * 0.32f, center = center)
            }
            Spacer(Modifier.height(20.dp))
            Text("今日完成", fontSize = 28.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = V14.text())
            Spacer(Modifier.height(28.dp))
            Box(
                Modifier.clip(RoundedCornerShape(20.dp)).background(V14.surface())
                    .shadow(16.dp, RoundedCornerShape(20.dp), ambientColor = VidLingoColors.ShadowWarm)
                    .padding(horizontal = 24.dp, vertical = 18.dp),
            ) {
                Text("✨ 今日获得 +${xpState.todayXp} XP", fontSize = 17.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, color = V14.primary())
            }
            Spacer(Modifier.height(36.dp))
            Text("“A journey of a thousand miles begins with a single step.”",
                fontSize = 15.sp, color = V14.text(), textAlign = TextAlign.Center, lineHeight = 24.sp)
            Spacer(Modifier.height(8.dp))
            Text("— Lao Tzu", fontSize = 12.sp, color = V14.sub())
        }
    }
}

@Composable
private fun ClipPlayer(
    card: ReviewCard?,
    uri: String,
    previewMode: Boolean,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val player = remember { if (previewMode) null else ExoPlayer.Builder(context).build() }
    DisposableEffect(player) {
        onDispose {
            player?.stop()
            player?.release()
        }
    }
    LaunchedEffect(card?.id, uri, player) {
        if (player == null || card == null || uri.isBlank()) return@LaunchedEffect
        player.setMediaItem(MediaItem.fromUri(uri.toUri()))
        player.prepare()
        player.seekTo(card.clipStartMs)
        player.playWhenReady = true
        while (player.currentPosition < card.clipEndMs && player.isPlaying) delay(50)
        player.pause()
    }
    if (player == null) {
        Box(modifier.background(V14.chip()), contentAlignment = Alignment.Center) {
            Text("片段预览", fontSize = 12.sp, color = V14.sub())
        }
    } else {
        AndroidView(
            factory = { ctx: Context -> PlayerView(ctx).apply { useController = false; this.player = player } },
            modifier = modifier.background(Color.Black),
        )
    }
}

@Preview(widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun ReviewCompactPreview() = PreviewReview()

@Preview(widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun ReviewDonePreview() {
    VidLingoTheme {
        ReviewContent(
            dueCount = 0, card = null, mediaUri = "", reviewedToday = 3,
            xpState = XpState(todayXp = 48, streakDays = 5, lastStudyDate = "2026-11-27"),
            showAnswer = false, onShowAnswer = {}, onGrade = {},
        )
    }
}

@Composable
private fun PreviewReview() {
    VidLingoTheme {
        ReviewContent(
            dueCount = 3,
            card = ReviewCard(
                id = "preview", type = CardType.WORD, front = "world", back = "世界 · Hello world",
                mediaItemId = "m", clipStartMs = 1000, clipEndMs = 2500, contextSentence = "Hello world",
                dueAt = 0,
            ),
            mediaUri = "",
            reviewedToday = 1,
            xpState = XpState(todayXp = 12, streakDays = 5, lastStudyDate = "2026-11-27"),
            showAnswer = false,
            onShowAnswer = {},
            onGrade = {},
            previewMode = true,
        )
    }
}
