package com.vidlingo.app.debug.v19

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlin.math.roundToInt

// ───────────────────── 调色板 / 假数据 ─────────────────────

private object V19 {
    val ink = Color(0xFF15191C)
    val panel = Color(0xFF1C2226)
    val panelSoft = Color(0xFF232B30)
    val line = Color(0xFF2F393F)
    val text = Color(0xFFF2F5F3)
    val sub = Color(0xFF93A09F)
    val faint = Color(0xFF65726F)
    val brand = Color(0xFF8BC7A0)
    val brandDeep = Color(0xFF3E7B5B)
    val amber = Color(0xFFFFD98A)
}

private data class Cue(val en: String, val zh: String, val start: String, val end: String)

private val fakeCues = listOf(
    Cue("So why do we tell stories?", "那么我们为什么要讲故事？", "05:02", "05:05"),
    Cue("Stories are how we make sense of a chaotic world.", "故事是我们理解混沌世界的方式。", "05:05", "05:10"),
    Cue("They let us step into someone else's shoes, even for a moment.", "它们让我们哪怕片刻，也能站在他人的立场上。", "05:10", "05:16"),
    Cue("And in that moment, something shifts inside us.", "就在那一刻，我们内心发生了某种转变。", "05:16", "05:20"),
    Cue("A story can change the way we see ourselves.", "一个故事可以改变我们看待自己的方式。", "05:20", "05:24"),
    Cue("It can change the way we treat one another.", "它也能改变我们彼此相待的方式。", "05:24", "05:28"),
    Cue("That is the quiet power of a good story.", "这就是一个好故事安静的力量。", "05:28", "05:33"),
    Cue("And it starts with listening.", "而这一切，始于倾听。", "05:33", "05:36"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun V19Theme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = V19.brand,
            background = V19.ink,
            surface = V19.panel,
            onSurface = V19.text,
        ),
        typography = Typography(
            titleLarge = androidx.compose.ui.text.TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
            bodyMedium = androidx.compose.ui.text.TextStyle(fontSize = 14.sp),
            labelMedium = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
        ),
        content = content,
    )
}

// ───────────────────── 主页面 ─────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun V19PlayerPreview(
    initialControls: Boolean = false,
    initialCue: Int = 3,
    initialSheet: String = "none",
) {
    var controls by remember { mutableStateOf(initialControls) }
    var current by remember { mutableIntStateOf(initialCue.coerceIn(0, fakeCues.lastIndex)) }
    var sheet by remember { mutableStateOf(initialSheet) }
    var autoScroll by remember { mutableStateOf(true) }

    Column(
        Modifier
            .fillMaxSize()
            .background(V19.ink)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // ① 视频区：固定 16:9，不受上下 UI 挤压；点屏幕切换悬浮控件
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black)
                .clickable { controls = !controls },
        ) {
            FakeVideoFrame()
            SubtitleLayer(cue = fakeCues[current], raised = controls)
            BubbleLayer(
                raised = controls,
                onAi = { sheet = "ai" },
                onMore = { sheet = "more" },
            )
            if (controls) {
                TopOverlay(onBack = {}, onMenu = { sheet = "more" })
                BottomControlOverlay(
                    current = current,
                    onPrev = { current = (current - 1).coerceAtLeast(0) },
                    onNext = { current = (current + 1).coerceAtMost(fakeCues.lastIndex) },
                )
            }
        }

        // ④ 多句上下文对照（主体）
        ContextList(
            current = current,
            autoScroll = autoScroll,
            onSelect = { current = it },
            onToggleAutoScroll = { autoScroll = !autoScroll },
            modifier = Modifier.weight(1f),
        )

        // ⑤ 高频工具栏
        ToolRow(onList = { sheet = "list" })
    }

    if (sheet == "ai") AiSheet(cue = fakeCues[current], onDismiss = { sheet = "none" })
    if (sheet == "more") MoreSheet(onDismiss = { sheet = "none" })
    if (sheet == "list") ListSheet(current = current, onSelect = { current = it }, onDismiss = { sheet = "none" })
}

@Composable
private fun FakeVideoFrame() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            Brush.verticalGradient(
                listOf(Color(0xFF1B3A50), Color(0xFF3D6E7E), Color(0xFFC58E63)),
                startY = 0f, endY = h,
            ),
        )
        // 远山 + 落日：模拟真实视频帧，便于观察遮挡与黑边
        drawCircle(Color(0xFFFFD9A0).copy(alpha = 0.9f), radius = h * 0.12f, center = Offset(w * 0.72f, h * 0.38f))
        val ridge = PathLike(w, h)
        drawPath(ridge, Color(0xFF16272E).copy(alpha = 0.78f))
        drawRect(Color.Black.copy(alpha = 0.18f), topLeft = Offset(0f, h * 0.72f), size = androidx.compose.ui.geometry.Size(w, h * 0.28f))
    }
}

private fun PathLike(w: Float, h: Float): androidx.compose.ui.graphics.Path =
    androidx.compose.ui.graphics.Path().apply {
        moveTo(0f, h)
        lineTo(0f, h * 0.78f)
        lineTo(w * 0.18f, h * 0.55f)
        lineTo(w * 0.34f, h * 0.72f)
        lineTo(w * 0.52f, h * 0.48f)
        lineTo(w * 0.71f, h * 0.7f)
        lineTo(w * 0.88f, h * 0.57f)
        lineTo(w, h * 0.75f)
        lineTo(w, h)
        close()
    }

@Composable
private fun BoxScope.SubtitleLayer(cue: Cue, raised: Boolean = false) {
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = if (raised) 100.dp else 12.dp)
            .fillMaxWidth(0.9f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            cue.en,
            color = V19.amber,
            fontSize = 15.sp,
            fontStyle = FontStyle.Italic,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 3.dp),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            cue.zh,
            color = Color.White,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun BoxScope.BubbleLayer(raised: Boolean, onAi: () -> Unit, onMore: () -> Unit) {
    Row(
        Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 12.dp, bottom = if (raised) 150.dp else 62.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable(onClick = onMore),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.MoreVert, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp)) }
        Box(
            Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(V19.brandDeep.copy(alpha = 0.85f))
                .clickable(onClick = onAi),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp)) }
    }
}

@Composable
private fun BoxScope.TopOverlay(onBack: () -> Unit, onMenu: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .align(Alignment.TopCenter)
            .background(Brush.verticalGradient(listOf(Color(0xCC0B1013), Color(0x000B1013))))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = null, tint = Color.White) }
        Text(
            "TED · The quiet power of stories.mp4",
            color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onMenu) { Icon(Icons.Rounded.Menu, contentDescription = null, tint = Color.White) }
    }
}

@Composable
private fun BoxScope.BottomControlOverlay(current: Int, onPrev: () -> Unit, onNext: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .align(Alignment.BottomCenter)
            .background(Brush.verticalGradient(listOf(Color(0x000B1013), Color(0xE60B1013))))
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("05:18", color = Color(0xFFC9D2D0), fontSize = 11.sp)
            Box(
                Modifier
                    .weight(1f)
                    .height(3.dp)
                    .padding(horizontal = 10.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.28f)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(0.42f)
                        .fillMaxSize()
                        .background(V19.brand),
                )
            }
            Text("12:34", color = Color(0xFFC9D2D0), fontSize = 11.sp)
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ControlButton(Icons.Rounded.SkipPrevious, "上句", onPrev)
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(V19.brand),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Pause, contentDescription = null, tint = V19.ink, modifier = Modifier.size(24.dp)) }
            ControlButton(Icons.Rounded.SkipNext, "下句", onNext)
        }
    }
}

@Composable
private fun ControlButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 2.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, color = Color(0xFFC9D2D0), fontSize = 10.sp)
    }
}

@Composable
private fun ContextList(
    current: Int,
    autoScroll: Boolean,
    onSelect: (Int) -> Unit,
    onToggleAutoScroll: () -> Unit,
    modifier: Modifier,
) {
    val state = rememberLazyListState()
    val rowHeight = 124.dp
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    LaunchedEffect(current, autoScroll) {
        if (!autoScroll) return@LaunchedEffect
        val viewport = state.layoutInfo.viewportEndOffset - state.layoutInfo.viewportStartOffset
        val rowPx = rowHeight.value * density
        val offset = -(viewport - rowPx) / 2
        state.animateScrollToItem(current, scrollOffset = offset.roundToInt())
    }
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("字幕对照", color = V19.sub, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.clickable(onClick = onToggleAutoScroll),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = if (autoScroll) V19.brand else V19.faint,
                )
                Spacer(Modifier.width(4.dp))
                Text("自动滚动", color = if (autoScroll) V19.brand else V19.faint, fontSize = 11.sp)
            }
        }
        LazyColumn(
            state = state,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            itemsIndexed(fakeCues) { index, cue ->
                val active = index == current
                val container by animateColorAsState(
                    if (active) V19.panelSoft else Color.Transparent,
                    animationSpec = tween(200),
                )
                val pad by animateDpAsState(if (active) 12.dp else 8.dp, tween(200))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .clip(RoundedCornerShape(10.dp))
                        .background(container)
                        .clickable { onSelect(index) }
                        .padding(horizontal = pad, vertical = 8.dp),
                ) {
                    Box(
                        Modifier
                            .width(3.dp)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (active) V19.brand else Color.Transparent),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${index + 1}",
                                color = if (active) V19.brand else V19.faint,
                                fontSize = if (active) 12.sp else 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(cue.start, color = V19.faint, fontSize = 10.sp)
                        }
                        Text(
                            cue.en,
                            color = if (active) V19.text else V19.sub,
                            fontSize = if (active) 15.sp else 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = if (active) 2 else 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            cue.zh,
                            color = if (active) Color(0xFFD6E2DC) else V19.faint,
                            fontSize = if (active) 12.sp else 11.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolRow(onList: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(V19.panel)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        ToolItem(Icons.Rounded.Speed, "倍速")
        ToolItem(Icons.Rounded.Repeat, "循环")
        ToolItem(Icons.Rounded.VisibilityOff, "遮挡板")
        ToolItem(Icons.Rounded.Subtitles, "字幕列表", onClick = onList)
        ToolItem(Icons.Rounded.Fullscreen, "全屏")
    }
}

@Composable
private fun ToolItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit = {},
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(V19.panelSoft),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, contentDescription = null, tint = V19.brand, modifier = Modifier.size(19.dp)) }
        Spacer(Modifier.height(4.dp))
        Text(label, color = V19.sub, fontSize = 10.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AiSheet(cue: Cue, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = V19.panel) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = V19.brand, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("AI 讲解 · 当前句", color = V19.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))
            Text(cue.en, color = V19.amber, fontSize = 15.sp, fontStyle = FontStyle.Italic)
            Text(cue.zh, color = V19.text, fontSize = 14.sp)
            Spacer(Modifier.height(16.dp))
            Text("语法点", color = V19.brand, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "make sense of：理解、弄明白。\nstep into someone's shoes：换位思考。",
                color = V19.sub, fontSize = 13.sp, lineHeight = 22.sp,
            )
            Spacer(Modifier.height(16.dp))
            Text("重点词汇", color = V19.brand, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("chaotic /keɪˈɒtɪk/ adj. 混乱的\nshift /ʃɪft/ v. 转变", color = V19.sub, fontSize = 13.sp, lineHeight = 22.sp)
            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoreSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = V19.panel) {
        val items = listOf("复制字幕", "查词", "隐藏字幕", "听写练习", "ASR 识别", "挖空练习", "字幕编辑")
        Column(Modifier.padding(horizontal = 20.dp, vertical = 4.dp).navigationBarsPadding()) {
            Text("更多操作", color = V19.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            items.forEach {
                Row(
                    Modifier.fillMaxWidth().clickable(onClick = onDismiss).padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(it, color = V19.sub, fontSize = 14.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListSheet(current: Int, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = V19.panel) {
        LazyColumn(Modifier.navigationBarsPadding()) {
            itemsIndexed(fakeCues) { i, cue ->
                Row(
                    Modifier.fillMaxWidth().clickable { onSelect(i); onDismiss() }.padding(horizontal = 20.dp, vertical = 10.dp),
                ) {
                    Text("${i + 1}", color = if (i == current) V19.brand else V19.faint, fontSize = 12.sp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(cue.en, color = V19.text, fontSize = 13.sp)
                        Text(cue.zh, color = V19.sub, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

// ───────────────────── Preview / Gallery Activity ─────────────────────

@androidx.compose.ui.tooling.preview.Preview(name = "隐藏控件 · 纯净画面", showBackground = true)
@Composable
private fun V19HiddenPreview() = V19Theme { V19PlayerPreview(initialControls = false) }

@androidx.compose.ui.tooling.preview.Preview(name = "悬浮控件 · 毛玻璃", showBackground = true)
@Composable
private fun V19ControlsPreview() = V19Theme { V19PlayerPreview(initialControls = true) }

@androidx.compose.ui.tooling.preview.Preview(name = "AI 气泡弹窗", showBackground = true)
@Composable
private fun V19AiPreview() = V19Theme { V19PlayerPreview(initialControls = false, initialSheet = "ai") }

/**
 * adb: am start -n com.vidlingo.app/com.vidlingo.app.debug.v19.V19GalleryActivity \
 *      --es state hidden|shown|ai|more|list --ei cue 0..7
 */
class V19GalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).hide(WindowInsetsCompat.Type.statusBars())
        val state = intent.getStringExtra("state") ?: "hidden"
        val cue = intent.getIntExtra("cue", 3)
        setContent {
            V19Theme {
                V19PlayerPreview(
                    initialControls = state == "shown",
                    initialCue = cue,
                    initialSheet = if (state in listOf("ai", "more", "list")) state else "none",
                )
            }
        }
    }
}
