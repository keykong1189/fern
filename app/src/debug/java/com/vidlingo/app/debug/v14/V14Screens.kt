package com.vidlingo.app.debug.v14

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * v1.4 极简 UI 静态预览（仅 debug 构建）：媒体库空间重构 + 学习激励 + 动画结构。
 * 全部使用硬编码假数据；XP/连胜/目标仅做视觉与本地 UI 状态，不接 DataStore/Room。
 * 用户确认排版后，再把结构移植回 feature 包并接真实逻辑。
 */
private data class Palette(
    val bg: Color,
    val surface: Color,
    val text: Color,
    val sub: Color,
    val chip: Color,
    val primary: Color,
    val primarySoft: Color,
    val green: Color,
    val amber: Color,
    val cyan: Color,
)

private fun palette(dark: Boolean) = if (dark) {
    Palette(
        Color(0xFF121212), Color(0xFF1E1E1E), Color(0xFFF3F4F6), Color(0xFF9CA3AF),
        Color(0xFF2A2A2A), Color(0xFF60A5FA), Color(0xFF1B2B4B),
        Color(0xFF34D399), Color(0xFFFBBF24), Color(0xFF22D3EE),
    )
} else {
    Palette(
        Color(0xFFFAFAFA), Color(0xFFFFFFFF), Color(0xFF111827), Color(0xFF9CA3AF),
        Color(0xFFF2F4F7), Color(0xFF3B82F6), Color(0xFFEFF6FF),
        Color(0xFF10B981), Color(0xFFF59E0B), Color(0xFF06B6D4),
    )
}

private val LocalPalette = compositionLocalOf { palette(false) }
@Composable private fun pal(): Palette = LocalPalette.current

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun V14Theme(dark: Boolean = false, content: @Composable () -> Unit) {
    val scheme = if (dark) {
        darkColorScheme(primary = Color(0xFF60A5FA), background = Color(0xFF121212), surface = Color(0xFF1E1E1E))
    } else {
        lightColorScheme(primary = Color(0xFF3B82F6), background = Color(0xFFFAFAFA), surface = Color(0xFFFFFFFF))
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = Typography(
            headlineLarge = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold),
            titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            bodyMedium = TextStyle(fontSize = 14.sp),
            labelMedium = TextStyle(fontSize = 12.sp),
        ),
    ) {
        CompositionLocalProvider(LocalPalette provides palette(dark)) { content() }
    }
}

// ───────────────────── 1. 媒体库首页 ─────────────────────

private data class FakeVideo(
    val name: String,
    val duration: String,
    val status: String,
    val dot: Color,
    val progress: Float,
    val remain: String,
    val a: Color,
    val b: Color,
)

private val fakeVideos = listOf(
    FakeVideo("lecture_01.mp4", "12:34", "双语字幕", Color(0xFF10B981), 0.42f, "剩 07:18", Color(0xFF2B5876), Color(0xFF4E4376)),
    FakeVideo("interview_short.mp4", "03:18", "无字幕", Color(0xFF9CA3AF), 0f, "剩 03:18", Color(0xFF0F3443), Color(0xFF34E89E)),
    FakeVideo("TED_talk_travel.mp4", "18:06", "ASR生成", Color(0xFFF59E0B), 0.78f, "剩 03:59", Color(0xFF3A1C71), Color(0xFFD76D77)),
    FakeVideo("documentary_nature.mp4", "42:51", "双语字幕", Color(0xFF10B981), 0.12f, "剩 37:42", Color(0xFF134E5E), Color(0xFF71B280)),
    FakeVideo("podcast_weekly.mp4", "26:40", "双语字幕", Color(0xFF10B981), 0.05f, "剩 25:20", Color(0xFF4B6CB7), Color(0xFF182848)),
    FakeVideo("city_walk_4k.mp4", "09:12", "无字幕", Color(0xFF9CA3AF), 0f, "剩 09:12", Color(0xFFA73358), Color(0xFF2B1B3D)),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun V14HomeScreen(hasRecent: Boolean = true, initialGoalSheet: Boolean = false) {
    val p = pal()
    var showGoalSheet by remember { mutableStateOf(initialGoalSheet) }
    val goalProgress by animateFloatAsState(targetValue = 12f / 20f, animationSpec = tween(700), label = "goalProgress")

    Column(
        Modifier
            .fillMaxSize()
            .background(p.bg)
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("媒体库", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = p.text, modifier = Modifier.weight(1f))
            Box(
                Modifier
                    .size(46.dp)
                    .shadow(8.dp, CircleShape, ambientColor = Color.Black.copy(0.06f), spotColor = Color.Black.copy(0.04f))
                    .clip(CircleShape)
                    .background(p.primary)
                    .clickable { },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
        }

        Spacer(Modifier.height(16.dp))
        // 每日目标：点击弹出打卡日历
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(p.surface)
                .clickable { showGoalSheet = true }
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("今日目标：12 / 20 XP", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.text, modifier = Modifier.weight(1f))
                Text("🔥 连续学习 5 天", fontSize = 11.sp, color = p.amber)
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(3.dp)).background(p.chip)) {
                Box(
                    Modifier
                        .fillMaxWidth(goalProgress)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(Brush.horizontalGradient(listOf(p.cyan, p.primary))),
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        if (hasRecent) ContinueWatchingCard(fakeVideos.first()) else WelcomeCard()

        Spacer(Modifier.height(22.dp))
        Text("全部视频", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = p.text)
        Spacer(Modifier.height(12.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(fakeVideos.drop(if (hasRecent) 0 else 0)) { video -> VideoGridCard(video) }
        }
    }

    if (showGoalSheet) {
        GoalSheet(onDismiss = { showGoalSheet = false })
    }
}

@Composable
private fun ContinueWatchingCard(video: FakeVideo) {
    val p = pal()
    Box(
        Modifier
            .fillMaxWidth()
            .height(200.dp)
            .shadow(16.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black.copy(0.08f), spotColor = Color.Black.copy(0.06f))
            .clip(RoundedCornerShape(24.dp)),
    ) {
        FakeThumb(video.a, video.b, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000), Color(0xCC000000)))))
        Box(
            Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(0.18f))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) { Text("继续学习", fontSize = 11.sp, color = Color.White) }
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
            Text(video.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text("剩余 ${video.remain.removePrefix("剩 ")}  ·  已学 ${(video.progress * 100).toInt()}%", fontSize = 12.sp, color = Color.White.copy(0.78f))
        }
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(2.dp).background(Color.White.copy(0.28f))) {
            Box(Modifier.fillMaxWidth(video.progress).fillMaxHeight().background(Brush.horizontalGradient(listOf(p.cyan, p.primary))))
        }
    }
}

@Composable
private fun WelcomeCard() {
    val p = pal()
    Box(
        Modifier
            .fillMaxWidth()
            .height(200.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(p.primarySoft, p.surface))),
    ) {
        Column(Modifier.align(Alignment.CenterStart).padding(20.dp)) {
            Text("欢迎来到 VidLingo", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = p.text)
            Spacer(Modifier.height(8.dp))
            Text("导入第一个视频，开始沉浸式学习", fontSize = 13.sp, color = p.sub)
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(p.primary)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) { Text("导入视频", fontSize = 12.sp, color = Color.White) }
        }
        Icon(Icons.Rounded.PlayArrow, null, tint = p.primary.copy(0.20f), modifier = Modifier.align(Alignment.TopEnd).size(96.dp).padding(12.dp))
    }
}

@Composable
private fun VideoGridCard(video: FakeVideo) {
    val p = pal()
    Column {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(16.dp))) {
            FakeThumb(video.a, video.b, Modifier.fillMaxSize())
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(0.55f))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            ) { Text(video.duration, fontSize = 10.sp, color = Color.White) }
        }
        Spacer(Modifier.height(8.dp))
        Text(video.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(5.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(video.dot))
            Spacer(Modifier.width(5.dp))
            Text(video.status, fontSize = 10.sp, color = p.sub, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoalSheet(onDismiss: () -> Unit) {
    val p = pal()
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = p.surface) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
            Text("打卡日历", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = p.text)
            Spacer(Modifier.height(6.dp))
            Text("🔥 连续学习 5 天  ·  本周 4 天达标", fontSize = 12.sp, color = p.sub)
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("一", "二", "三", "四", "五", "六", "日").forEach { Text(it, fontSize = 11.sp, color = p.sub) }
            }
            Spacer(Modifier.height(10.dp))
            val history = listOf(1f, 0.55f, 0.8f, 0f, 1f, 0.35f, 0.7f, 1f, 0.9f, 0.5f, 0.75f, 1f, 0.2f, 0.6f)
            for (row in 0 until 2) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    history.subList(row * 7, row * 7 + 7).forEach { level ->
                        Box(
                            Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (level == 0f) p.chip else p.green.copy(alpha = 0.18f + 0.72f * level),
                                ),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            Text("今日 12 / 20 XP · 再学 8 XP 即可达标", fontSize = 12.sp, color = p.text)
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun FakeThumb(a: Color, b: Color, modifier: Modifier) {
    Canvas(modifier) {
        drawRect(Brush.linearGradient(listOf(a, b)))
        drawCircle(Color.White.copy(alpha = 0.10f), radius = size.minDimension * 0.48f, center = Offset(size.width * 0.78f, size.height * 0.22f))
        drawCircle(Color.Black.copy(alpha = 0.12f), radius = size.minDimension * 0.38f, center = Offset(size.width * 0.20f, size.height * 0.90f))
    }
}

// ───────────────────── 2. 播放页 ─────────────────────

@Composable
fun V14PlayerScreen(showPerfect: Boolean = true) {
    val p = pal()
    var bookmarked by remember { mutableStateOf(true) }
    var pulse by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pulse) 1.2f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "heartbeat",
    )
    LaunchedEffect(Unit) {
        while (true) {
            pulse = true
            delay(140)
            pulse = false
            delay(1800)
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B1120))) {
        FakeScene(Modifier.fillMaxSize())

        // 完美拼写：半透明毛玻璃灵动岛
        AnimatedVisibility(
            visible = showPerfect,
            enter = slideInVertically(initialOffsetY = { -it / 2 }) + fadeIn(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Box(
                Modifier
                    .padding(top = 76.dp)
                    .shadow(24.dp, RoundedCornerShape(28.dp), ambientColor = Color.Black.copy(0.3f), spotColor = Color.Black.copy(0.2f))
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xCC111827))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text("✨ 完美拼写 +10 XP", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
        }

        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleGhost(Icons.Rounded.ArrowBack)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("lecture_01.mp4", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                Text("双语字幕 · 精听", fontSize = 11.sp, color = Color.White.copy(0.62f))
            }
            CircleGhost(Icons.Rounded.MoreVert)
        }

        Box(
            Modifier
                .align(Alignment.Center)
                .offset(y = (-90).dp)
                .widthIn(max = 320.dp)
                .shadow(24.dp, RoundedCornerShape(28.dp), ambientColor = Color.Black.copy(0.30f), spotColor = Color.Black.copy(0.20f))
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xB3000000))
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("当前句", fontSize = 10.sp, color = Color.White.copy(0.5f))
                Spacer(Modifier.height(6.dp))
                Text("The world is a book", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text("世界是一本书", fontSize = 12.sp, color = Color.White.copy(0.66f), textAlign = TextAlign.Center)
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).padding(start = 24.dp, end = 24.dp, bottom = 252.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "The world is a book, and those who do not travel read only one page.",
                fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center, lineHeight = 29.sp,
                style = TextStyle(shadow = Shadow(Color.Black, blurRadius = 10f)),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "世界是一本书，不旅行的人只读了其中一页。",
                fontSize = 14.sp, color = Color.White.copy(0.82f), textAlign = TextAlign.Center,
                style = TextStyle(shadow = Shadow(Color.Black, blurRadius = 8f)),
            )
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xD9000000))))
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp, top = 32.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                MiniAction(Icons.Rounded.MenuBook, "分析")
                MiniAction(Icons.Rounded.Edit, "听写")
                MiniAction(Icons.Rounded.VisibilityOff, "遮罩")
                // 收藏生词：心跳动画 + "+1"
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(modifier = Modifier.size(20.dp).clip(CircleShape), contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Bookmark, null,
                            tint = if (bookmarked) p.primary else Color.White.copy(0.82f),
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer(scaleX = scale, scaleY = scale)
                                .clickable { bookmarked = !bookmarked },
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Box {
                        Text("收藏", fontSize = 11.sp, color = Color.White.copy(0.66f))
                        if (bookmarked) {
                            Text("+1", fontSize = 9.sp, color = p.green, modifier = Modifier.offset(x = 26.dp, y = (-4).dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Box(Modifier.fillMaxWidth().height(2.dp).background(Color.White.copy(0.24f))) {
                Box(Modifier.fillMaxWidth(0.42f).fillMaxHeight().background(p.primary))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("05:18", fontSize = 11.sp, color = Color.White.copy(0.62f))
                Text("12:34", fontSize = 11.sp, color = Color.White.copy(0.62f))
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Replay10, null, tint = Color.White.copy(0.85f), modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(30.dp))
                Box(Modifier.size(62.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Pause, null, tint = Color(0xFF0B1120), modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.width(30.dp))
                Icon(Icons.Rounded.Forward10, null, tint = Color.White.copy(0.85f), modifier = Modifier.size(26.dp))
            }
        }
    }
}

@Composable
private fun CircleGhost(icon: ImageVector) {
    Box(Modifier.size(42.dp).clip(CircleShape).background(Color.Black.copy(0.28f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White.copy(0.9f), modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun MiniAction(icon: ImageVector, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = Color.White.copy(0.82f), modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 11.sp, color = Color.White.copy(0.66f))
    }
}

@Composable
private fun FakeScene(modifier: Modifier) {
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF1C3557), Color(0xFF0B1120))))
        drawCircle(Color(0xFF3B82F6).copy(alpha = 0.16f), radius = size.width * 0.48f, center = Offset(size.width * 0.78f, size.height * 0.30f))
        drawCircle(Color(0xFF10B981).copy(alpha = 0.08f), radius = size.width * 0.34f, center = Offset(size.width * 0.14f, size.height * 0.60f))
    }
}

// ───────────────────── 3. 复习页 ─────────────────────

@Composable
fun V14ReviewScreen(done: Boolean = false) {
    val p = pal()
    AnimatedContent(targetState = done, label = "reviewState") { finished ->
        if (finished) {
            FinishScreen()
        } else {
            ReviewCardScreen()
        }
    }
}

@Composable
private fun ReviewCardScreen() {
    val p = pal()
    var showAnswer by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(p.bg).statusBarsPadding()) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("复习", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = p.text, modifier = Modifier.weight(1f))
                RingProgress(progress = 1f / 3f, color = p.primary)
                Spacer(Modifier.width(6.dp))
                Text("3 张待复习", fontSize = 12.sp, color = p.sub)
            }
            Spacer(Modifier.height(36.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .shadow(24.dp, RoundedCornerShape(28.dp), ambientColor = Color(0x0D000000), spotColor = Color(0x0A000000))
                    .clip(RoundedCornerShape(28.dp))
                    .background(p.surface)
                    .clickable { showAnswer = !showAnswer }
                    .padding(horizontal = 28.dp, vertical = 32.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.clip(RoundedCornerShape(50.dp)).background(p.primarySoft).padding(horizontal = 12.dp, vertical = 5.dp)) {
                        Text("单词", fontSize = 11.sp, color = p.primary)
                    }
                    Spacer(Modifier.height(22.dp))
                    Text("world", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = p.text)
                    Spacer(Modifier.height(8.dp))
                    Text("/wɜːrld/   noun", fontSize = 13.sp, color = p.sub)
                    AnimatedVisibility(
                        visible = showAnswer,
                        enter = fadeIn(tween(240)) + expandVertically(animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Spacer(Modifier.height(28.dp))
                            Box(Modifier.fillMaxWidth().height(1.dp).background(p.chip))
                            Spacer(Modifier.height(24.dp))
                            Text(
                                "“The world is a book, and those who do not travel read only one page.”",
                                fontSize = 16.sp, color = p.text, textAlign = TextAlign.Center, lineHeight = 26.sp,
                            )
                            Spacer(Modifier.height(18.dp))
                            Text("世界 · 领域 · 大量", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = p.primary)
                        }
                    }
                    if (!showAnswer) {
                        Spacer(Modifier.height(28.dp))
                        Text("轻点卡片查看提示", fontSize = 12.sp, color = p.sub)
                    }
                }
            }
            Spacer(Modifier.height(40.dp))
            Row(Modifier.fillMaxWidth().widthIn(max = 560.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Again", "Hard", "Good", "Easy").forEach { label ->
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(50.dp)).background(p.chip).clickable { }.padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = p.text) }
                }
            }
        }
    }
}

@Composable
private fun RingProgress(progress: Float, color: Color) {
    Canvas(Modifier.size(18.dp)) {
        val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        drawArc(color.copy(alpha = 0.18f), 0f, 360f, useCenter = false, style = stroke)
        drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), useCenter = false, style = stroke)
    }
}

@Composable
private fun FinishScreen() {
    val p = pal()
    Box(Modifier.fillMaxSize().background(p.bg).statusBarsPadding()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Canvas(Modifier.size(180.dp)) {
                drawCircle(p.primarySoft, radius = size.minDimension * 0.48f, center = center)
                drawCircle(p.primary.copy(alpha = 0.14f), radius = size.minDimension * 0.32f, center = center)
            }
            Spacer(Modifier.height(20.dp))
            Text("今日完成", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = p.text)
            Spacer(Modifier.height(10.dp))
            Text("Today’s review is complete.", fontSize = 14.sp, color = p.sub)
            Spacer(Modifier.height(28.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(p.surface)
                    .shadow(16.dp, RoundedCornerShape(20.dp), ambientColor = Color.Black.copy(0.05f))
                    .padding(horizontal = 24.dp, vertical = 18.dp),
            ) {
                Text("✨ 今日获得 +48 XP", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = p.primary)
            }
            Spacer(Modifier.height(36.dp))
            Text(
                "“A journey of a thousand miles begins with a single step.”",
                fontSize = 15.sp, color = p.text, textAlign = TextAlign.Center, lineHeight = 24.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text("— Lao Tzu", fontSize = 12.sp, color = p.sub)
        }
    }
}

// ───────────────────── Previews ─────────────────────

@Preview(widthDp = 390, heightDp = 844, showBackground = true)
@Composable private fun V14HomePreview() = V14Theme { V14HomeScreen() }

@Preview(widthDp = 390, heightDp = 844, showBackground = true)
@Composable private fun V14PlayerPreview() = V14Theme { V14PlayerScreen() }

@Preview(widthDp = 390, heightDp = 844, showBackground = true)
@Composable private fun V14ReviewPreview() = V14Theme { V14ReviewScreen() }

/** adb: am start -n com.vidlingo.app/...V14GalleryActivity --es page home|home_empty|home_goal|player|review|review_done --ez dark true|false */
class V14GalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val page = intent.getStringExtra("page") ?: "home"
        val dark = intent.getBooleanExtra("dark", false)
        setContent {
            V14Theme(dark = dark) {
                when (page) {
                    "home_empty" -> V14HomeScreen(hasRecent = false)
                    "home_goal" -> V14HomeScreen(initialGoalSheet = true)
                    "player" -> V14PlayerScreen()
                    "review" -> V14ReviewScreen()
                    "review_done" -> V14ReviewScreen(done = true)
                    else -> V14HomeScreen()
                }
            }
        }
    }
}
