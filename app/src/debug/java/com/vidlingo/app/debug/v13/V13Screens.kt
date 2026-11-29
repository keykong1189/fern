package com.vidlingo.app.debug.v13

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * v1.3 极简 UI 静态预览（仅 debug 构建）。
 * 三个页面全部为硬编码假数据 + @Preview，不接 ViewModel、不接播放逻辑。
 * 确认布局后再把结构移植回 feature 包下的正式页面。
 */
private object C {
    val Bg = Color(0xFFFAFAFA)
    val Surface = Color(0xFFFFFFFF)
    val Primary = Color(0xFF3B82F6)
    val PrimarySoft = Color(0xFFEFF6FF)
    val Text = Color(0xFF111827)
    val Sub = Color(0xFF9CA3AF)
    val Chip = Color(0xFFF2F4F7)
    val Green = Color(0xFF10B981)
    val Amber = Color(0xFFF59E0B)
}

@Composable
fun V13Theme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = C.Primary,
            onPrimary = Color.White,
            background = C.Bg,
            onBackground = C.Text,
            surface = C.Surface,
            onSurface = C.Text,
            surfaceVariant = C.Chip,
            onSurfaceVariant = C.Sub,
        ),
        typography = Typography(
            headlineLarge = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold),
            titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            bodyMedium = TextStyle(fontSize = 14.sp),
            labelMedium = TextStyle(fontSize = 12.sp),
        ),
        content = content,
    )
}

// ───────────────────────── 1. 媒体库首页 ─────────────────────────

private data class FakeVideo(
    val name: String,
    val meta: String,
    val status: String,
    val dot: Color,
    val progress: Float,
    val a: Color,
    val b: Color,
)

private val fakeVideos = listOf(
    FakeVideo("lecture_01.mp4", "12:34  ·  1080p", "双语字幕", C.Green, 0.42f, Color(0xFF2B5876), Color(0xFF4E4376)),
    FakeVideo("interview_short.mp4", "03:18  ·  1080p", "无字幕", C.Sub, 0f, Color(0xFF0F3443), Color(0xFF34E89E)),
    FakeVideo("TED_talk_travel.mp4", "18:06  ·  720p", "ASR 生成", C.Amber, 0.78f, Color(0xFF3A1C71), Color(0xFFD76D77)),
    FakeVideo("documentary_nature.mp4", "42:51  ·  1080p", "双语字幕", C.Green, 0.12f, Color(0xFF134E5E), Color(0xFF71B280)),
)

@Composable
fun V13HomeScreen() {
    val listState = rememberLazyListState()
    val collapsed = listState.firstVisibleItemScrollOffset > 24
    val topPad by animateDpAsState(if (collapsed) 4.dp else 16.dp, label = "topPad")

    Box(Modifier.fillMaxSize().background(C.Bg).statusBarsPadding()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = topPad),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "媒体库",
                            fontSize = if (collapsed) 20.sp else 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = C.Text,
                        )
                        if (!collapsed) {
                            Text("4 个视频 · 保持专注", fontSize = 12.sp, color = C.Sub, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    Box(
                        Modifier
                            .size(46.dp)
                            .shadow(8.dp, CircleShape, ambientColor = Color.Black.copy(0.06f), spotColor = Color.Black.copy(0.04f))
                            .clip(CircleShape)
                            .background(C.Primary)
                            .clickable { },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
            }
            item {
                Text("最近", fontSize = 12.sp, color = C.Sub, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp))
            }
            items(fakeVideos) { video -> V13VideoCard(video) }
        }
    }
}

@Composable
private fun V13VideoCard(video: FakeVideo) {
    Row(
        Modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(20.dp), ambientColor = Color.Black.copy(0.05f), spotColor = Color.Black.copy(0.04f))
            .clip(RoundedCornerShape(20.dp))
            .background(C.Surface)
            .clickable { }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 124.dp, height = 70.dp).clip(RoundedCornerShape(12.dp))) {
            FakeThumb(video.a, video.b, Modifier.fillMaxSize())
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(Color.White.copy(alpha = 0.32f)),
            ) {
                Box(Modifier.fillMaxWidth(video.progress).fillMaxHeight().background(C.Primary))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                video.name,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = C.Text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Text(video.meta, fontSize = 12.sp, color = C.Sub)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(video.dot))
                Spacer(Modifier.width(6.dp))
                Text(video.status, fontSize = 11.sp, color = C.Sub)
            }
        }
    }
}

@Composable
private fun FakeThumb(a: Color, b: Color, modifier: Modifier) {
    Canvas(modifier) {
        drawRect(brush = Brush.linearGradient(listOf(a, b)))
        drawCircle(Color.White.copy(alpha = 0.10f), radius = size.minDimension * 0.48f, center = Offset(size.width * 0.78f, size.height * 0.22f))
        drawCircle(Color.Black.copy(alpha = 0.12f), radius = size.minDimension * 0.38f, center = Offset(size.width * 0.20f, size.height * 0.90f))
    }
}

// ───────────────────────── 2. 播放页 ─────────────────────────

@Composable
fun V13PlayerScreen() {
    Box(Modifier.fillMaxSize().background(Color(0xFF0B1120))) {
        FakeScene(Modifier.fillMaxSize())

        // 顶部：淡入浮层（静态展示态）
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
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

        // 灵动岛式当前句悬浮面板
        Box(
            Modifier
                .align(Alignment.Center)
                .offset(y = (-110).dp)
                .widthIn(max = 320.dp)
                .shadow(24.dp, RoundedCornerShape(28.dp), ambientColor = Color.Black.copy(0.30f), spotColor = Color.Black.copy(0.20f))
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xB3000000))
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("当前句", fontSize = 10.sp, color = Color.White.copy(0.5f))
                Spacer(Modifier.height(6.dp))
                Text(
                    "The world is a book",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Text("世界是一本书", fontSize = 12.sp, color = Color.White.copy(0.66f), textAlign = TextAlign.Center)
            }
        }

        // 字幕：无底色，白字 + 柔和阴影
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 24.dp, end = 24.dp, bottom = 252.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "The world is a book, and those who do not travel read only one page.",
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
                lineHeight = 29.sp,
                style = TextStyle(shadow = Shadow(Color.Black, blurRadius = 10f)),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "世界是一本书，不旅行的人只读了其中一页。",
                fontSize = 14.sp,
                color = Color.White.copy(0.82f),
                textAlign = TextAlign.Center,
                style = TextStyle(shadow = Shadow(Color.Black, blurRadius = 8f)),
            )
        }

        // 底部：轻量图标 + 播放控制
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
            }
            Spacer(Modifier.height(26.dp))
            Box(Modifier.fillMaxWidth().height(2.dp).background(Color.White.copy(0.24f))) {
                Box(Modifier.fillMaxWidth(0.42f).fillMaxHeight().background(C.Primary))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("05:18", fontSize = 11.sp, color = Color.White.copy(0.62f))
                Text("12:34", fontSize = 11.sp, color = Color.White.copy(0.62f))
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Replay10, null, tint = Color.White.copy(0.85f), modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(36.dp))
                Box(
                    Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Pause, null, tint = Color(0xFF0B1120), modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.width(36.dp))
                Icon(Icons.Rounded.Forward10, null, tint = Color.White.copy(0.85f), modifier = Modifier.size(26.dp))
            }
        }
    }
}

@Composable
private fun CircleGhost(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Box(
        Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.28f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White.copy(0.9f), modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun MiniAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, tint = Color.White.copy(0.82f), modifier = Modifier.size(20.dp))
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

// ───────────────────────── 3. 复习页 ─────────────────────────

@Composable
fun V13ReviewScreen() {
    Box(Modifier.fillMaxSize().background(C.Bg).statusBarsPadding()) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("复习", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = C.Text, modifier = Modifier.weight(1f))
                Text("3 张待复习", fontSize = 12.sp, color = C.Sub)
            }
            Spacer(Modifier.height(36.dp))

            Box(
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .shadow(24.dp, RoundedCornerShape(28.dp), ambientColor = Color(0x0D000000), spotColor = Color(0x0A000000))
                    .clip(RoundedCornerShape(28.dp))
                    .background(C.Surface)
                    .padding(horizontal = 28.dp, vertical = 32.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50.dp))
                            .background(C.PrimarySoft)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Text("单词", fontSize = 11.sp, color = C.Primary)
                    }
                    Spacer(Modifier.height(22.dp))
                    Text("world", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = C.Text)
                    Spacer(Modifier.height(8.dp))
                    Text("/wɜːrld/   noun", fontSize = 13.sp, color = C.Sub)
                    Spacer(Modifier.height(36.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(C.Chip.copy(alpha = 0.7f)))
                    Spacer(Modifier.height(28.dp))
                    Text(
                        "“The world is a book, and those who do not travel read only one page.”",
                        fontSize = 16.sp,
                        color = C.Text,
                        textAlign = TextAlign.Center,
                        lineHeight = 26.sp,
                    )
                    Spacer(Modifier.height(20.dp))
                    Text("世界 · 领域 · 大量", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = C.Primary)
                }
            }

            Spacer(Modifier.height(40.dp))
            Row(Modifier.fillMaxWidth().widthIn(max = 560.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Again", "Hard", "Good", "Easy").forEach { label ->
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50.dp))
                            .background(C.Chip)
                            .clickable { }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = C.Text)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("轻点卡片可查看提示", fontSize = 11.sp, color = C.Sub)
        }
    }
}

// ───────────────────────── Previews ─────────────────────────

@Preview(widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFFFAFAFA)
@Composable
private fun V13HomePreview() = V13Theme { V13HomeScreen() }

@Preview(widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF0B1120)
@Composable
private fun V13PlayerPreview() = V13Theme { V13PlayerScreen() }

@Preview(widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFFFAFAFA)
@Composable
private fun V13ReviewPreview() = V13Theme { V13ReviewScreen() }

/** 仅供 adb 截图：am start -n com.vidlingo.app/...V13GalleryActivity --es page home|player|review */
class V13GalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val page = intent.getStringExtra("page") ?: "home"
        setContent {
            V13Theme {
                when (page) {
                    "player" -> V13PlayerScreen()
                    "review" -> V13ReviewScreen()
                    else -> V13HomeScreen()
                }
            }
        }
    }
}
