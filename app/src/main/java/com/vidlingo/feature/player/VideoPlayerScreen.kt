package com.vidlingo.feature.player

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.view.Choreographer
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.ui.PlayerView
import androidx.media3.ui.AspectRatioFrameLayout
import com.vidlingo.app.R
import com.vidlingo.core.database.ContentKind
import com.vidlingo.core.database.MediaItem
import com.vidlingo.core.mastery.CefrLevel
import com.vidlingo.core.mastery.CefrLexicon
import com.vidlingo.core.mastery.MasteryPolicy
import com.vidlingo.core.model.ListeningMode
import com.vidlingo.core.storage.SafUtils
import com.vidlingo.core.subtitle.Cue
import com.vidlingo.core.subtitle.CueTimeEdit
import com.vidlingo.core.subtitle.SrtExporter
import com.vidlingo.core.ui.AdaptiveVideoContainer
import com.vidlingo.core.ui.BottomNavDestination
import com.vidlingo.core.ui.CoverTransition.sharedCover
import com.vidlingo.core.ui.FlowNotice
import com.vidlingo.core.ui.FlowSnackbar
import com.vidlingo.core.ui.ResponsiveScaffold
import com.vidlingo.core.ui.compactHit
import com.vidlingo.core.ui.VidLingoTheme
import com.vidlingo.core.ui.pressScale
import com.vidlingo.core.ui.WindowSize
import com.vidlingo.core.ui.rememberWindowSize
import com.vidlingo.core.ui.theme.VidLingoColors
import com.vidlingo.core.ui.theme.VidLingoShapes
import com.vidlingo.feature.analysis.AnalysisCard
import com.vidlingo.feature.analysis.AnalysisUiState
import com.vidlingo.feature.analysis.AnalysisViewModel
import com.vidlingo.feature.analysis.WordInfo
import com.vidlingo.feature.analysis.WordLookupDialog
import com.vidlingo.feature.cloze.ClozeMode
import com.vidlingo.feature.cloze.ClozePanel
import com.vidlingo.feature.cloze.ClozeViewModel
import com.vidlingo.feature.asr.AsrDialog
import com.vidlingo.feature.asr.AsrPlaybackPolicy
import com.vidlingo.feature.asr.AsrProgress
import com.vidlingo.feature.asr.AsrViewModel
import com.vidlingo.feature.dictation.DictationScreen
import com.vidlingo.feature.hardsubtitle.HardSubtitleOverlay
import com.vidlingo.feature.subtitle.MaskMode
import com.vidlingo.feature.subtitle.SubtitleFontSize
import com.vidlingo.feature.subtitle.SubtitleOverlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * 更多菜单动作：所有低频能力统一从这里进入_bottom sheet_或对话层。
 * v3.5：菜单改为两级结构（见 [PlayerMenuCatalog]），这里补齐新增的直控动作。
 */
enum class PlayerMoreAction {
    MODE, SCRIPT, ANALYSIS, CLOZE, DICTATION, UNMASTERED,
    IMPORT_SUBTITLE, GENERATE_SUBTITLE, HARD_CUE, AUTO_HARD_BBOX, HARD_OCR, BOOKMARK, REPLAY, NEXT_CUE,
    SEARCH_CUE, SWITCH_KIND, LEARNING_PANEL,
    // v3.5 二级菜单直控项
    SET_SPEED, SET_MASK, TOGGLE_SINGLE_LOOP, SET_AB, CLEAR_AB, TOGGLE_AUTO_SCROLL,
    SKIP_BLANK, SUBTITLE_MODE, FULLSCREEN, CLEAR_HARD_CUES, CLEAR_BBOX, TOGGLE_HARD_MASK,
    CLEAR_ASR_CUES, RESET_CUE_ALIGNMENT,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlayerScreen(
    item: MediaItem,
    viewModel: PlayerViewModel,
    analysisViewModel: AnalysisViewModel,
    clozeViewModel: ClozeViewModel,
    cefrLexicon: CefrLexicon,
    srsRepository: com.vidlingo.feature.srs.SrsRepository,
    onBack: () -> Unit,
    windowSize: WindowSize = rememberWindowSize(),
    pendingSeekMs: Long? = null,
    onSeekConsumed: () -> Unit = {},
    asrViewModel: AsrViewModel? = null,
    subtitleFontSize: SubtitleFontSize = SubtitleFontSize.MEDIUM,
    subtitleMaskAlpha: Float = 0.22f,
    /**
     * v3.5「数据流向」：点提示条里的「去复习」时回调。
     * 播放页是 NavHost 之外的全屏浮层，跨页跳转必须由宿主（VidLingoApp）执行。
     * [word] 非空表示需要优先展示该词的复习卡。
     */
    onGoToReview: (word: String?) -> Unit = {},
    /** v3.8.6：启动 ASR 前再查一次 SAF 授权，失效时由宿主弹全局提示。 */
    onBeforeAsrStart: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    var showScriptSheet by rememberSaveable { mutableStateOf(false) }
    var showAnalysisSheet by rememberSaveable { mutableStateOf(false) }
    var showClozeSheet by rememberSaveable { mutableStateOf(false) }
    var showModeSheet by rememberSaveable { mutableStateOf(false) }
    var showToolsSheet by rememberSaveable { mutableStateOf(false) }
    var showDictation by rememberSaveable { mutableStateOf(false) }
    var showUnmastered by rememberSaveable { mutableStateOf(false) }
    var masteredStarts by remember { mutableStateOf(setOf<Long>()) }
    var masteredWords by remember { mutableStateOf(setOf<String>()) }
    var userLevel by remember { mutableStateOf(CefrLevel.B1) }
    var pendingAddWords by remember { mutableStateOf<List<String>>(emptyList()) }
    var maskMode by rememberSaveable { mutableStateOf(MaskMode.NONE) }
    // 盲听临时覆盖：只保存遮罩，切出后恢复；倍速与模式解耦，不再被切档改动。
    var maskBeforeBlind by rememberSaveable { mutableStateOf<MaskMode?>(null) }
    var verifyRevealed by rememberSaveable { mutableStateOf(false) }
    var appliedMode by rememberSaveable { mutableStateOf<ListeningMode?>(null) }
    var selectingHardCue by rememberSaveable { mutableStateOf(false) }
    // v3.5.6-hotfix：OCR 完成后默认不画绿色遮挡框，需要遮挡原画面时再从菜单开启。
    var hardMaskVisible by rememberSaveable { mutableStateOf(false) }
    var bboxHint by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(bboxHint) {
        if (bboxHint != null) {
            delay(2_000)
            bboxHint = null
        }
    }
    // v3.1 P1：轻量文字 Toast，用于「当前模式：精听」「已设为 A 点」等即时反馈。
    var actionToast by remember { mutableStateOf<String?>(null) }
    // v3.8.6：导出结果放在字幕列表内，避免 BottomSheet 遮住 Player 根层 Toast。
    var exportNotice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(actionToast) {
        if (actionToast != null) {
            delay(1_600)
            actionToast = null
        }
    }
    fun showToast(message: String) { actionToast = message }
    // v3.5「数据流向」提示：收藏/听写完成后告诉用户东西流向了生词本，并给出「去复习」入口。
    var flowNotice by remember { mutableStateOf<FlowNotice?>(null) }
    fun showFlowNotice(notice: FlowNotice) { flowNotice = notice }
    // 听写面板是独立弹窗，它的提示必须画在弹窗内。
    var dictationNotice by remember { mutableStateOf<FlowNotice?>(null) }
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragEnd by remember { mutableStateOf<Offset?>(null) }
    var videoContainerSize by remember { mutableStateOf(IntSize.Zero) }
    // v3.5.6-hotfix：释放 Player 前先把 PlayerView 解绑，避免 Surface 回调碰到已释放实例。
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    var showAsrDialog by rememberSaveable { mutableStateOf(false) }
    var asrHint by remember { mutableStateOf<String?>(null) }
    // 长视频 ASR 是前台服务：Android 13+ 需通知权限才能在通知栏看到进度。
    // 用户拒绝也照常启动（FGS 仍运行，通知仅任务管理器可见），不阻塞本地识别。
    val startAsr: () -> Unit = {
        // 长任务与播放争抢 CPU/IO：启动前暂停；结束后不自动恢复（策略单测锁定）。
        if (AsrPlaybackPolicy.shouldPauseOnAsrStart()) viewModel.controller.player?.pause()
        asrHint = if (asrViewModel?.start(item.id) == true) null else "字幕生成启动失败"
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { startAsr() }
    val requestAsrStart: () -> Unit = {
        onBeforeAsrStart()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            startAsr()
        }
    }
    var controlsVisible by rememberSaveable { mutableStateOf(true) }
    // v2.0：形态/多句对照状态。形态由 ViewModel 持久化，菜单可手动覆盖。
    val contentKind by viewModel.contentKind.collectAsState()
    var cueAutoScroll by rememberSaveable { mutableStateOf(true) }
    var showCueSearch by rememberSaveable { mutableStateOf(false) }
    // v3.1：竖屏短视频常驻「字幕列表」入口，点开半屏看全部中英文字幕，无需切长布局。
    var showSubtitleListSheet by rememberSaveable { mutableStateOf(false) }
    // v3.5.6-hotfix：硬字幕 OCR 结果与常规字幕分开存，列表可一键切换查看。
    var subtitleListShowsHard by rememberSaveable { mutableStateOf(false) }
    // v3.4：字幕气泡悬浮高度偏移（dp），拖动气泡可调；限制范围避免挡住人物面部。
    var cueBubbleOffset by remember { mutableStateOf(0.dp) }
    val bubbleDensity = androidx.compose.ui.platform.LocalDensity.current
    var cueQuery by remember { mutableStateOf("") }
    // v3.8.5：逐句编辑面板状态（文本 + 说话人），不触碰时间轴。
    var editingCue by remember { mutableStateOf<Cue?>(null) }
    var editField by remember { mutableStateOf(TextFieldValue("")) }
    var editStartMs by remember { mutableStateOf(0L) }
    var editEndMs by remember { mutableStateOf(0L) }
    var editSpeaker by remember { mutableStateOf<Int?>(null) }
    var speakerMenuExpanded by remember { mutableStateOf(false) }
    fun openCueEditor(cue: Cue) {
        editingCue = cue
        editField = TextFieldValue(cue.en)
        editStartMs = cue.startMs
        editEndMs = cue.endMs
        editSpeaker = cue.speakerId
    }
    fun mergeCues(list: List<Cue>) {
        viewModel.mergeCues(list) { ok -> showToast(if (ok) "已合并 ${list.size} 句" else "合并失败") }
    }
    fun exportSubtitles() {
        val name = item.id.replace(Regex("[^A-Za-z0-9_-]"), "_") + "-subs.srt"
        viewModel.exportSrt(name) { saved ->
            exportNotice = SrtExporter.resultMessage(saved, viewModel.cues.value.size)
            showToast(exportNotice!!)
        }
    }
    fun speakerLabel(id: Int?): String = when (id) {
        null -> "无标签"
        0 -> "S1"
        1 -> "S2"
        else -> "S${id + 1}"
    }
    fun speakerOptions(current: Int?): List<Int?> = buildList {
        add(null); add(0); add(1)
        current?.takeIf { it !in 0..1 }?.let(::add)
    }
    // 切换视频后必须重置列表来源与搜索状态，否则会出现「新视频 + 旧视频字幕列表」。
    LaunchedEffect(item.id) {
        subtitleListShowsHard = false
        showSubtitleListSheet = false
        cueQuery = ""
        editingCue = null
    }
    var showLearningSheet by rememberSaveable { mutableStateOf(false) }
    // v1.8 手势指示：拖动中持续更新，松手后 1 秒淡出。
    var gestureHint by remember { mutableStateOf<GestureHint?>(null) }
    var gestureReleaseToken by remember { mutableStateOf(0) }
    LaunchedEffect(gestureReleaseToken) {
        if (gestureHint != null) {
            delay(1_000)
            gestureHint = null
        }
    }
    // v1.5 正向反馈：听写完美拼写后短暂浮出 XP 灵动岛。
    var xpToast by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(xpToast) {
        if (xpToast != null) {
            delay(2_400)
            xpToast = null
        }
    }
    // 当前句灵动岛：字幕切换时极轻微 spring 呼吸。
    var islandPulse by remember { mutableStateOf(false) }
    val islandScale by animateFloatAsState(
        targetValue = if (islandPulse) 1.02f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 500f),
        label = "island_breath",
    )
    LaunchedEffect(viewModel.currentCue.value?.startMs) {
        if (viewModel.currentCue.value != null) {
            islandPulse = true
            delay(140)
            islandPulse = false
        }
    }
    val bookmarkScope = rememberCoroutineScope()
    fun bookmarkCurrentCue() {
        val current = viewModel.currentCue.value ?: return
        val word = current.en.trim().split(Regex("\\s+")).firstOrNull { it.length >= 3 } ?: return
        bookmarkScope.launch(Dispatchers.IO) {
            srsRepository.addWordCard(
                WordInfo(word, "", "", ""), item.id, current,
                System.currentTimeMillis(), source = "manual",
            )
        }
    }
    val subtitleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            SafUtils.persistReadPermission(context, uri)
            viewModel.loadSubtitles(uri, SafUtils.displayName(context, uri))
        }
    }
    val reauthorizeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.reauthorizeMedia(uri)
    }
    fun requestGenerateSubtitles() {
        if (item.subtitleTrackId.isNullOrBlank() && viewModel.cues.value.isEmpty()) {
            if (asrViewModel != null) {
                showAsrDialog = true
                asrHint = null
            } else {
                subtitleLauncher.launch(arrayOf("*/*"))
            }
        } else {
            asrHint = "已有外挂字幕"
        }
    }

    val cue by viewModel.currentCue.collectAsState()
    val cues by viewModel.cues.collectAsState()
    val cueIndex = remember(cues, cue?.startMs) {
        val found = cues.indexOfFirst { it.startMs == cue?.startMs }
        if (found >= 0) found else 0
    }
    val cueSearchResults = remember(cues, cueQuery) {
        val q = cueQuery.trim()
        cues.mapIndexedNotNull { index, c ->
            if (q.isEmpty() || c.en.contains(q, true) || c.zh.contains(q)) index to c else null
        }
    }
    val videoSize by viewModel.videoSize.collectAsState()
    val loop by viewModel.loopRange.collectAsState()
    val speed by viewModel.speed.collectAsState()
    val batchProgress by viewModel.batchProgress.collectAsState()
    val playbackError by viewModel.playbackError.collectAsState()
    val analysisState by analysisViewModel.state.collectAsState()
    val analysisResult by analysisViewModel.result.collectAsState()
    val wordLookup by analysisViewModel.wordLookup.collectAsState()
    val quickGloss by analysisViewModel.quickGloss.collectAsState()
    val clozeResult by clozeViewModel.result.collectAsState()
    val clozeMode by clozeViewModel.mode.collectAsState()
    val listeningMode by viewModel.listeningMode.collectAsState()
    val singleCueLoop by viewModel.singleCueLoop.collectAsState()
    val densityBuckets by viewModel.densityBuckets.collectAsState()
    val wordEntries by viewModel.wordEntries.collectAsState()
    val hardCues by viewModel.hardCues.collectAsState()
    val hardBbox by viewModel.hardSubtitleBbox.collectAsState()
    val hardOcrProgress by viewModel.hardOcrProgress.collectAsState()
    val autoBboxProgress by viewModel.autoBboxProgress.collectAsState()
    val currentPositionMs by viewModel.currentPositionMs.collectAsState()
    val cueAnchors by viewModel.cueAnchors.collectAsState()
    // 逐句对齐只改「选句时刻」，气泡 / 遮挡框 / 列表高亮同源，字幕数据本身不变。
    val effectivePositionMs = com.vidlingo.core.subtitle.CueAlignmentPolicy.effectiveMs(
        currentPositionMs, cueAnchors,
    )
    // v3.5.3：切句到边界时必须给文字反馈，禁止静默无反应。
    fun stepCue(forward: Boolean) {
        // 硬字幕 OCR 结果不在 cues 表；用与气泡同源的列表判断，否则永远提示「暂无字幕」。
        val stepHard = cues.isEmpty() && com.vidlingo.feature.hardsubtitle.HardCueDisplay.asCues(hardCues).isNotEmpty()
        val stepList = if (stepHard) com.vidlingo.feature.hardsubtitle.HardCueDisplay.asCues(hardCues) else cues
        if (stepList.isEmpty()) {
            showToast("暂无字幕，请先生成或导入")
            return
        }
        val stepIndex = if (stepHard) {
            val activeStart = com.vidlingo.feature.hardsubtitle.HardCueDisplay.activeAt(hardCues, effectivePositionMs)?.startMs
            stepList.indexOfFirst { it.startMs == activeStart }.coerceAtLeast(0)
        } else cueIndex
        if (forward && stepIndex >= stepList.lastIndex && effectivePositionMs >= stepList.last().startMs) {
            showToast("已经是最后一句了")
            return
        }
        if (!forward && stepIndex == 0 && effectivePositionMs <= stepList.first().startMs + 200L) {
            showToast("已经是第一句了")
            return
        }
        if (forward) viewModel.nextCue() else viewModel.previousCue()
    }
    val isPlaying by viewModel.isPlaying.collectAsState()
    val durationMs by viewModel.durationMs.collectAsState()
    val isBuffering by viewModel.isBuffering.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    val guideNeeded by viewModel.guideNeeded.collectAsState()
    val asrProgress by (asrViewModel?.progress(item.id) ?: flowOf<AsrProgress?>(null))
        .collectAsState(null)
    val asrKeyterms by (asrViewModel?.keyterms(item.id) ?: flowOf(""))
        .collectAsState("")
    val asrKeytermsScope = rememberCoroutineScope()

    val showSubtitleGuide = SubtitleOnboardingPolicy.shouldShow(
        hasCues = cues.isNotEmpty(),
        hasHardCues = hardCues.isNotEmpty(),
    )
    val subtitleGuide: @Composable (Modifier) -> Unit = { guideModifier ->
        SubtitleOnboarding(
            hasBbox = hardBbox != null,
            autoBboxRunning = autoBboxProgress.running,
            onFrameSelect = { selectingHardCue = true },
            onAutoDetect = {
                showToast("正在自动识别字幕位置…")
                viewModel.autoDetectHardSubtitle(item.id)
            },
            onOcr = { viewModel.startHardSubtitleOcr() },
            onAsr = { requestGenerateSubtitles() },
            onImport = { subtitleLauncher.launch(arrayOf("*/*")) },
            modifier = guideModifier,
        )
    }

    // prepared 只随 hardCues 变化算一次；每帧取句走 prepared 列表，避免 O(n²) 清洗拖慢整页。
    val preparedHard = remember(hardCues) { com.vidlingo.feature.hardsubtitle.HardCueDisplay.prepared(hardCues) }
    val activeHardCue = com.vidlingo.feature.hardsubtitle.HardCueDisplay.activeAtPrepared(preparedHard, effectivePositionMs)
    // 硬字幕 OCR 只写 hard_cues 表；转成 Cue 后复用字幕列表/点击跳转，不污染外挂字幕。
    val hardCueAsCues = remember(preparedHard) {
        preparedHard.map { hc -> com.vidlingo.feature.hardsubtitle.HardCueDisplay.toCueForList(hc) }
    }
    val hardCueIndex = remember(hardCueAsCues, activeHardCue?.startMs) {
        val found = hardCueAsCues.indexOfFirst { it.startMs == activeHardCue?.startMs }
        if (found >= 0) found else 0
    }
    // 气泡与列表必须同源：常规字幕为空时自动切到硬字幕 OCR，
    // 否则气泡显示硬字幕、列表却显示旧/空的常规字幕，用户会看到「字幕对不上」。
    // 必须走中英拆分，不能把 raw 文本塞进 en，否则中文遮挡/挖空对硬字幕无效。
    val autoHard = cues.isEmpty() && hardCueAsCues.isNotEmpty()
    val listShowsHard = subtitleListShowsHard || autoHard
    val hardCueAt = com.vidlingo.feature.hardsubtitle.HardCueDisplay.cueAtPrepared(preparedHard, effectivePositionMs)
    val visibleCue = if (listShowsHard) hardCueAt else (cue ?: hardCueAt)
    // v3.5.6：拖拽中只维护「容器像素」矩形用于实时绘制；入库坐标在松手时用
    // unprojectBoxForCrop 一次性反投影，避免把容器坐标直接当整帧坐标存进去。
    val liveSelectionRect = if (dragStart != null && dragEnd != null) {
        val a = dragStart!!
        val b = dragEnd!!
        androidx.compose.ui.geometry.Rect(
            left = minOf(a.x, b.x), top = minOf(a.y, b.y),
            right = maxOf(a.x, b.x), bottom = maxOf(a.y, b.y),
        )
    } else {
        null
    }

    LaunchedEffect(pendingAddWords) {
        if (pendingAddWords.isNotEmpty()) {
            pendingAddWords.forEach { srsRepository.addWordByName(it, item.id, cues, System.currentTimeMillis()) }
            masteredWords = srsRepository.cardsForMedia(item.id)
                .filter { it.type == com.vidlingo.core.database.CardType.WORD && MasteryPolicy.isMastered(it) }
                .map { it.front.lowercase() }.toSet()
            pendingAddWords = emptyList()
            showUnmastered = false
        }
    }

    LaunchedEffect(item.id) {
        val cards = srsRepository.cardsForMedia(item.id)
        masteredStarts = cards.filter { it.type == com.vidlingo.core.database.CardType.SENTENCE && MasteryPolicy.isMastered(it) }
            .map { it.clipStartMs }.toSet()
        masteredWords = cards.filter { it.type == com.vidlingo.core.database.CardType.WORD && MasteryPolicy.isMastered(it) }
            .map { it.front.lowercase() }.toSet()
        userLevel = srsRepository.userCefrLevel()
    }

    // 用户切档走同步 changeMode，避免快速连点时被 LaunchedEffect 取消导致恢复值被覆盖。
    // 此 effect 只处理「外部驱动」的变化：杀进程重开后从 DataStore 读到 persisted 模式。
    fun changeMode(next: ListeningMode) {
        val prev = listeningMode
        if (prev == next) return
        if (next == ListeningMode.BLIND) {
            maskBeforeBlind = maskMode
            maskMode = MaskMode.NONE
        } else if (prev == ListeningMode.BLIND) {
            maskBeforeBlind?.let { maskMode = it }
            maskBeforeBlind = null
        }
        verifyRevealed = false
        appliedMode = next
        viewModel.setListeningMode(next)
        showToast("当前模式：${PlayerLabels.listening(next)}")
    }

    LaunchedEffect(listeningMode) {
        if (appliedMode == listeningMode) return@LaunchedEffect
        // 非用户触发（启动加载偏好）：只补做遮罩覆盖，不碰倍速
        if (listeningMode == ListeningMode.BLIND) {
            maskBeforeBlind = maskMode
            maskMode = MaskMode.NONE
        }
        verifyRevealed = false
        appliedMode = listeningMode
    }

    val subtitleVisible = ListeningModeController.subtitleVisible(listeningMode, verifyRevealed)
    val effectiveMask = ListeningModeController.effectiveMask(listeningMode, maskMode)

    LaunchedEffect(item.id) { viewModel.prepare(item, item.subtitleTrackId) }

    // v3.5 首次引导：进播放器时读一次标记，需要就浮出指引层。
    LaunchedEffect(item.id) { viewModel.loadGuideState() }

    // 全屏时隐藏状态栏与导航栏，画面铺满；非全屏/退出时恢复安全区。
    DisposableEffect(activity, fullscreen) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        if (fullscreen) controller?.hide(WindowInsetsCompat.Type.systemBars())
        else controller?.show(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    LaunchedEffect(isPlaying, controlsVisible) {
        if (isPlaying && controlsVisible) {
            delay(2_800)
            controlsVisible = false
        }
    }
    fun toggleControls() { controlsVisible = !controlsVisible }
    val overlayVisible = controlsVisible || !isPlaying
    // v2.2：沉浸态顶栏会随播放淡出，常驻一枚极小返回按钮，保证随时能回首页。
    val onPlayerBack: () -> Unit = {
        if (fullscreen) {
            fullscreen = false
            applyFullscreen(activity, false)
        } else onBack()
    }
    val toggleFullscreen: () -> Unit = {
        fullscreen = !fullscreen
        applyFullscreen(activity, fullscreen)
    }
    fun updateGestureHint(hint: GestureHint?) {
        gestureHint = hint
        gestureReleaseToken++
    }

    // 跨集跳转：生词本/盲区点击后先打开视频，再 seek 到对应位置播放。
    LaunchedEffect(item.id, pendingSeekMs) {
        if (pendingSeekMs != null) {
            viewModel.jumpTo(pendingSeekMs)
            onSeekConsumed()
        }
    }

    DisposableEffect(Unit) {
        val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                viewModel.tick() // 字幕跟随走 Choreographer，误差 <50ms
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
        Choreographer.getInstance().postFrameCallback(frameCallback)
        onDispose { Choreographer.getInstance().removeFrameCallback(frameCallback) }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onHostStop()
                Lifecycle.Event.ON_START -> viewModel.onHostStart()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    // 系统返回/侧滑手势同样走 onPlayerBack：全屏先退全屏，否则回媒体库首页。
    // 此前只在 fullscreen 时拦截，非全屏侧滑会 finish Activity 直接退出 App。
    BackHandler(enabled = true) { onPlayerBack() }
    DisposableEffect(Unit) {
        onDispose {
            // v3.5.6-hotfix：返回首页 / 跳转复习 / 当前视频被删除，都会走到这里。
            // 解绑 → 停播并释放，杜绝 Activity 作用域 VM 继续在后台出声。
            playerViewRef?.player = null
            viewModel.onExit(item.id)
            playerViewRef = null
            applyFullscreen(activity, false)
            // v3.1 P0：离开播放页立即取消识别任务并清空进度，杜绝幽灵进度条跨页面残留。
            viewModel.clearHardOcrProgress()
        }
    }

    // v3.5.6-hotfix：框选时强制 Fit 显示整帧，否则 Crop 会裁掉画面外的字幕，框不全。
    val selectionFill = if (selectingHardCue) {
        com.vidlingo.core.ui.VideoFill.Fit
    } else {
        com.vidlingo.core.ui.VideoFill.Crop
    }
    val videoArea: @Composable (Modifier, Alignment, com.vidlingo.core.ui.VideoFill) -> Unit = { areaModifier, stageAlignment, fillMode ->
        Box(areaModifier) {
        AdaptiveVideoContainer(
            videoWidth = videoSize.first,
            videoHeight = videoSize.second,
            modifier = areaModifier.then(context.videoGestures(
                viewModel,
                ::toggleControls,
                ::updateGestureHint,
                // v3.5.6：框选模式下彻底让出播放器手势，避免拖框同时快进/调亮度。
                enabled = !selectingHardCue,
            )).sharedCover(item.id),
            cornerRadius = if (fullscreen) 0.dp else 16.dp,
            alignment = stageAlignment,
            backdrop = com.vidlingo.core.ui.BackdropStyle.WarmGlow,
            fill = fillMode,
            onContainerSizeChanged = { videoContainerSize = it },
            playerContent = {
                Box(Modifier.fillMaxSize()) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                useController = false // 控制条由 Compose 绘制，紧贴视频下方
                                setBackgroundColor(android.graphics.Color.BLACK)
                                // v3.4：真 Crop 必须在 PlayerView 层裁切；只改外层 Box 尺寸，
                                // PlayerView 内部仍按 FIT 留黑边，达不到填满效果。
                                resizeMode = if (fillMode == com.vidlingo.core.ui.VideoFill.Crop) {
                                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                } else {
                                    AspectRatioFrameLayout.RESIZE_MODE_FIT
                                }
                                player = viewModel.ensurePlayer()
                                playerViewRef = this
                            }
                        },
                        update = {
                            it.resizeMode = if (fillMode == com.vidlingo.core.ui.VideoFill.Crop) {
                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            } else {
                                AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                            it.player = viewModel.ensurePlayer()
                            playerViewRef = it
                        },
                        onRelease = {
                            it.player = null
                            if (playerViewRef === it) playerViewRef = null
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                    // v3.5.6：自己接管整条指针流。detectDragGestures 的 onDragEnd 拿不到 UP 事件的
                    // 最终坐标，松手瞬间会漏掉最后一段位移，导致存框比手指画的小一圈。
                    Box(
                        Modifier.fillMaxSize().pointerInput(selectingHardCue) {
                            if (!selectingHardCue) return@pointerInput
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val pointerId = down.id
                                dragStart = down.position
                                dragEnd = down.position
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == pointerId }
                                        ?: continue
                                    // MOVE 与 UP 都更新终点；红框每帧跟着 recompose 走。
                                    dragEnd = change.position
                                    if (!change.pressed) {
                                        val start = dragStart
                                        val end = dragEnd
                                        if (start != null && end != null &&
                                            kotlin.math.abs(end.x - start.x) >= 8f &&
                                            kotlin.math.abs(end.y - start.y) >= 8f
                                        ) {
                                            // 框选时按实际 Fill（Fit/Crop）反投影，容器像素不能直接入库。
                                            val normalized =
                                                com.vidlingo.core.ui.VideoBoxProjector.unprojectBox(
                                                    x1 = start.x, y1 = start.y,
                                                    x2 = end.x, y2 = end.y,
                                                    videoWidth = videoSize.first,
                                                    videoHeight = videoSize.second,
                                                    containerWidth = videoContainerSize.width,
                                                    containerHeight = videoContainerSize.height,
                                                    fill = fillMode,
                                                )
                                            if (normalized != null && normalized.w > 0f && normalized.h > 0f) {
                                                viewModel.setHardSubtitleBbox(normalized)
                                                bboxHint = "框已保存：点工具表「识别画面硬字幕」开始识别，框错可清除重选"
                                            } else {
                                                showToast("画面尺寸未就绪，请稍后重试框选")
                                            }
                                        } else {
                                            showToast("请拖出一个框选区域")
                                        }
                                        dragStart = null
                                        dragEnd = null
                                        selectingHardCue = false
                                        break
                                    }
                                }
                            }
                        },
                    )
                    HardSubtitleOverlay(
                        activeCue = if (hardMaskVisible) activeHardCue else null,
                        selectionBox = hardBbox,
                        videoSize = videoSize,
                        containerSize = videoContainerSize,
                        // 实时框走容器像素直绘，不参与归一化，严格跟随手指。
                        liveRect = liveSelectionRect,
                        fill = fillMode,
                    )
                    if (selectingHardCue) {
                        Text(
                            "在画面上拖框选中字幕区域，松手保存；框错可在工具表清除重选",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.align(Alignment.TopCenter)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xCC000000))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                    bboxHint?.let { message ->
                        Text(
                            message,
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.align(Alignment.BottomCenter)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xCC000000))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                    if (autoBboxProgress.running) {
                        Text(
                            autoBboxProgress.message ?: "正在自动识别字幕位置…",
                            color = Color.White,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp)
                                .background(Color(0xCC000000), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                    TaskProgressBadge(
                        progress = hardOcrProgress?.let {
                            com.vidlingo.core.task.TaskProgress(
                                phase = it.phase,
                                percent = it.percent,
                                label = if (it.chunks > 0) "第 ${it.chunk}/${it.chunks} 段" else "",
                            )
                        },
                        label = "硬字幕识别",
                        onCancel = { viewModel.clearHardOcrProgress() },
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                    // v3.5.6-hotfix：ASR 不依赖播放；关闭对话框后仍在画面上显示进度，可取消。
                    TaskProgressBadge(
                        progress = com.vidlingo.feature.asr.AsrTaskProgressMapper.map(asrProgress),
                        label = "语音字幕",
                        onCancel = { asrViewModel?.cancel(item.id) },
                        modifier = Modifier.align(Alignment.TopStart),
                    )
                }
            },
            overlayContent = {
                Box(Modifier.fillMaxSize()) {
                    // v2.1：字幕以气泡悬浮在画面内；文字点击走原 AI 链路，⋮ 走工具表。
                    FloatingCueBubble(
                        cue = visibleCue,
                        index = if (listShowsHard) hardCueIndex else cueIndex,
                        maskMode = effectiveMask,
                        visible = subtitleVisible,
                        compact = contentKind == ContentKind.SHORT_DRAMA || fullscreen,
                        bottomPadding = (if (fullscreen && overlayVisible) 150.dp else 16.dp) + cueBubbleOffset,
                        // v3.4：上下拖动调气泡高度；增量是 px，转 dp 后累加并夹在 [0, 200]dp。
                        onDragOffset = { deltaPx ->
                            val deltaDp = with(bubbleDensity) { deltaPx.toDp() }
                            cueBubbleOffset = (cueBubbleOffset + deltaDp).coerceIn(0.dp, 200.dp)
                        },
                        onWordClick = { word ->
                            // v3.4.1：点词即译（本地缓存/词典），不弹完整卡片。
                            analysisViewModel.showQuickGloss(word, visibleCue?.en.orEmpty(), visibleCue?.zh.orEmpty())
                        },
                        onAi = {
                            val text = visibleCue?.en?.takeIf { it.isNotBlank() } ?: visibleCue?.zh.orEmpty()
                            analysisViewModel.analyze(text)
                            showAnalysisSheet = true
                        },
                    )
                    // v3.5.4：框选常驻时的贴边清除入口。画在字幕气泡之后，保证不被气泡遮住。
                    if (hardBbox != null && !selectingHardCue) {
                        Row(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 66.dp, end = 8.dp)
                                .clip(RoundedCornerShape(50.dp))
                                .background(Color(0xD64A2E2A))
                                .compactHit()
                                .clickable {
                                    viewModel.clearHardSubtitleBbox()
                                    selectingHardCue = false
                                    showToast("已清除框选")
                                }
                                .pressScale()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "清除框选",
                                tint = Color.White,
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text("清除框选", color = Color.White, fontSize = 10.sp)
                        }
                    }
                    playbackError?.let { message ->
                        Column(
                            Modifier.align(Alignment.Center).clip(RoundedCornerShape(20.dp))
                                .background(Color(0xD91E231E)).padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("🥀", fontSize = 28.sp)
                            Text("植物枯萎了，点击重试", color = Color.White, fontSize = 14.sp)
                            Text(message, color = Color.White.copy(0.7f), fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { viewModel.prepare(item, item.subtitleTrackId) },
                                    modifier = Modifier.pressScale(),
                                ) { Text("重试", fontSize = 12.sp) }
                                if (item.sourceType == com.vidlingo.core.database.MediaSourceType.LOCAL) {
                                    TextButton(
                                        onClick = { reauthorizeLauncher.launch(arrayOf("video/*")) },
                                        modifier = Modifier.pressScale(),
                                    ) { Text("重新授权", fontSize = 12.sp) }
                                }
                            }
                        }
                    }
                    AnimatedVisibility(
                        visible = xpToast != null,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(200)),
                        modifier = Modifier.align(Alignment.TopCenter),
                    ) {
                        xpToast?.let { amount ->
                            Box(
                                Modifier
                                    .padding(top = 12.dp)
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(Color(0xCC111827))
                                    .padding(horizontal = 20.dp, vertical = 12.dp),
                            ) {
                                Text(
                                    "✨ 完美拼写 +$amount XP",
                                    fontSize = 14.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                    // v3.1 P1：微小文字 Toast，贴在画面底部上方，告知模式/循环/区间状态。
                    AnimatedVisibility(
                        visible = actionToast != null,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(180)),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 76.dp),
                    ) {
                        actionToast?.let { message ->
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color(0xDD0A0E10))
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                Text(message, fontSize = 12.sp, color = Color.White)
                            }
                        }
                    }
                    // v3.5「数据流向」提示：收藏/听写完成后告诉用户东西去了生词本，并给出「去复习」。
                    AnimatedVisibility(
                        visible = flowNotice != null,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(180)),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 76.dp),
                    ) {
                        flowNotice?.let { notice ->
                            FlowSnackbar(
                                notice = notice,
                                onDismiss = { flowNotice = null },
                                modifier = Modifier.padding(horizontal = 24.dp),
                            )
                        }
                    }
                    // v3.5 首次引导：半透明指引层，告诉用户点字幕可查词收藏并自动进复习。
                    if (guideNeeded) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Color(0x4D0A0E10))
                                .clickable { viewModel.dismissGuide() },
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            PlayerFirstRunGuide(
                                onDismiss = { viewModel.dismissGuide() },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 96.dp, start = 20.dp, end = 20.dp),
                            )
                        }
                    }
                }
            },
        )
        GestureIndicator(gestureHint, Modifier.align(Alignment.Center))
        if (!overlayVisible && !fullscreen) {
            Row(Modifier.align(Alignment.TopStart).padding(start = 2.dp, top = 2.dp)) {
                // v3.2 P0：常驻悬浮键热区扩到 48dp，视觉仍保持轻量圆形。
                Box(
                    Modifier.compactHit().clickable(onClick = onPlayerBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(42.dp).clip(CircleShape).background(Color(0x990A0E10)),
                        contentAlignment = Alignment.Center,
                    ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回首页",
                        tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                // 控件淡出后仍保留全屏入口，避免用户找不到「放大观看」。
                Box(
                    Modifier.compactHit().clickable(onClick = toggleFullscreen),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(42.dp).clip(CircleShape).background(Color(0x990A0E10)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Fullscreen, contentDescription = "沉浸全屏", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
        }
    }

    /** 菜单动作处理器；[value] 承载倍速/遮挡等带取值的动作参数。 */
    // v2.2：从控制区第三层移除的两项仍在工具表保留入口。
    val skipBlankToNextCue = {
        val next = cues.firstOrNull { it.startMs > currentPositionMs + 500L }
        if (next != null) viewModel.ensurePlayer().seekTo(next.startMs) else viewModel.nextCue()
    }
    val cycleSubtitleModeAction = {
        val modes = listOf(ListeningMode.INTENSIVE, ListeningMode.BLIND, ListeningMode.VERIFY)
        changeMode(modes[(modes.indexOf(listeningMode) + 1) % modes.size])
    }

    val onMoreAction: (PlayerMoreAction, String?) -> Unit = { action, value ->
        when (action) {
            PlayerMoreAction.MODE -> showModeSheet = true
            PlayerMoreAction.SCRIPT -> showScriptSheet = true
            PlayerMoreAction.ANALYSIS -> {
                // 离线也允许打开 BottomSheet，只是不发 LLM 请求；避免用户以为按钮失效。
                if (isOnline) {
                    val text = cue?.en?.takeIf { it.isNotBlank() } ?: cue?.zh.orEmpty()
                    analysisViewModel.analyze(text)
                }
                showAnalysisSheet = true
            }
            PlayerMoreAction.CLOZE -> showClozeSheet = true
            PlayerMoreAction.DICTATION -> showDictation = true
            PlayerMoreAction.UNMASTERED -> showUnmastered = true
            PlayerMoreAction.IMPORT_SUBTITLE -> subtitleLauncher.launch(arrayOf("*/*"))
            PlayerMoreAction.GENERATE_SUBTITLE -> requestGenerateSubtitles()
            PlayerMoreAction.HARD_CUE -> selectingHardCue = !selectingHardCue
            PlayerMoreAction.AUTO_HARD_BBOX -> {
                showToast("正在自动识别字幕位置…")
                viewModel.autoDetectHardSubtitle(item.id)
            }
            PlayerMoreAction.HARD_OCR -> viewModel.startHardSubtitleOcr()
            PlayerMoreAction.BOOKMARK -> bookmarkCurrentCue()
            PlayerMoreAction.REPLAY -> viewModel.replayCurrentCue()
            PlayerMoreAction.NEXT_CUE -> viewModel.nextCue()
            PlayerMoreAction.SEARCH_CUE -> { cueQuery = ""; showCueSearch = true }
            PlayerMoreAction.SWITCH_KIND -> viewModel.setContentKind(
                if (contentKind == ContentKind.LONG_FORM) ContentKind.SHORT_DRAMA else ContentKind.LONG_FORM,
            )
            PlayerMoreAction.LEARNING_PANEL -> showLearningSheet = true
            // v3.5 二级菜单直控项
            PlayerMoreAction.SET_SPEED -> value?.toFloatOrNull()?.let { speedValue ->
                viewModel.setSpeed(speedValue)
                showToast("播放倍速：${PlayerMenuCatalog.speedLabel(speedValue)}")
            }
            PlayerMoreAction.SET_MASK -> value?.let { raw ->
                runCatching { MaskMode.valueOf(raw) }.getOrNull()
            }?.let { mode ->
                maskMode = mode
                showToast("遮挡模式：${PlayerLabels.mask(mode)}")
            }
            PlayerMoreAction.TOGGLE_SINGLE_LOOP -> {
                val next = !singleCueLoop
                viewModel.setSingleCueLoop(next)
                showToast(if (next) "已开启单句循环" else "已关闭单句循环")
            }
            PlayerMoreAction.SET_AB -> {
                if (cue != null) {
                    viewModel.setLoop(cue!!.startMs, cue!!.endMs)
                    showToast("已设为 A 点：当前句")
                } else showToast("暂无字幕，无法设置 A-B 区间")
            }
            PlayerMoreAction.CLEAR_AB -> {
                viewModel.clearLoop()
                showToast("已清除 A-B 区间")
            }
            PlayerMoreAction.TOGGLE_AUTO_SCROLL -> {
                cueAutoScroll = !cueAutoScroll
                showToast(if (cueAutoScroll) "已开启字幕列表自动滚动" else "已关闭字幕列表自动滚动")
            }
            PlayerMoreAction.SKIP_BLANK -> skipBlankToNextCue()
            PlayerMoreAction.SUBTITLE_MODE -> cycleSubtitleModeAction()
            PlayerMoreAction.FULLSCREEN -> toggleFullscreen()
            PlayerMoreAction.CLEAR_HARD_CUES -> viewModel.clearHardSubtitleCues()
            PlayerMoreAction.CLEAR_ASR_CUES -> {
                // 只删 DB 会留下旧 SUCCEEDED Work 记录，对话框会显示「已生成 N 句」且无重跑入口；
                // 删除时一并清掉 Work 历史，让下一次「生成字幕」从干净状态开始。
                asrViewModel?.clearHistory(item.id)
                viewModel.clearAsrCues { hadOther ->
                    showToast(if (hadOther) "已清除语音识别字幕，外挂字幕已恢复" else "已清除，可重新生成语音字幕")
                }
            }
            PlayerMoreAction.TOGGLE_HARD_MASK -> {
                hardMaskVisible = !hardMaskVisible
                showToast(if (hardMaskVisible) "已显示硬字幕遮挡框" else "已隐藏硬字幕遮挡框")
            }
            PlayerMoreAction.CLEAR_BBOX -> {
                viewModel.clearHardSubtitleBbox()
                selectingHardCue = false
                showToast("已清除")
            }
            PlayerMoreAction.RESET_CUE_ALIGNMENT -> {
                viewModel.resetCueAlignment()
                showToast("已恢复原字幕时间")
            }
        }
    }

    // 当前句常驻；所有复杂功能收进 ⋮ 与 BottomSheet，页面不再有平铺按钮行。
    val sentencePanel: @Composable () -> Unit = {
        CurrentSentencePanel(
            cue = cue,
            onGenerate = ::requestGenerateSubtitles,
            onReplay = { viewModel.replayCurrentCue() },
            onPrevious = { stepCue(false) },
            onNext = { stepCue(true) },
            onCloze = { showClozeSheet = true },
            hint = autoBboxProgress.message ?: asrHint ?: asrProgress?.let { "字幕生成 ${it.stage} ${it.percent}%" }
                ?: hardOcrProgress?.takeIf { it.isVisible }?.let { "画面字幕识别 ${it.percent}%" },
        )
    }

    val panel: @Composable (Modifier) -> Unit = { panelModifier ->
        LearningPanel(
            cue = cue,
            maskMode = effectiveMask,
            onMaskChange = { maskMode = it },
            loop = loop,
            speed = speed,
            onSpeedChange = viewModel::setSpeed,
            onSetLoop = { a, b -> viewModel.setLoop(a, b) },
            onClearLoop = viewModel::clearLoop,
            onSingleCueLoop = viewModel::setSingleCueLoop,
            onReplay = viewModel::replayCurrentCue,
            onImportSubtitle = {
                subtitleLauncher.launch(arrayOf("*/*"))
            },
            onAnalyze = {
                val text = cue?.en?.takeIf { it.isNotBlank() } ?: cue?.zh.orEmpty()
                analysisViewModel.analyze(text)
            },
            onDictation = { showDictation = true },
            onShowUnmastered = { showUnmastered = true },
            batchProgress = batchProgress,
            analysisCard = {
                AnalysisCard(
                    result = analysisResult,
                    state = analysisState,
                    onRetry = analysisViewModel::retry,
                    onWordClick = { word -> analysisViewModel.lookupWord(word, item.id) },
                    onClearCache = analysisViewModel::clearCurrentCache,
                    onFavoriteWord = { word ->
                        cue?.let { analysisViewModel.favoriteWord(word, item.id, it) }
                    },
                    onFavoriteSentence = {
                        cue?.let { analysisViewModel.favoriteSentence(analysisResult?.translation.orEmpty(), item.id, it) }
                    },
                )
            },
            clozePanel = {
                ClozePanel(
                    sentence = cue?.en.orEmpty(),
                    result = clozeResult,
                    mode = clozeMode,
                    onModeChange = clozeViewModel::setMode,
                    onGenerate = {
                        val text = cue?.en.orEmpty()
                        if (text.isNotBlank()) clozeViewModel.generate(text, analysisResult?.words.orEmpty())
                    },
                    onReveal = { word ->
                        cue?.let { clozeViewModel.onRevealed(word, item.id, it) }
                    },
                )
            },
            modifier = panelModifier,
        )
    }

    // 自动定位：运行中常驻提示 + 完成/失败 Toast，避免用户以为没反应。
    LaunchedEffect(autoBboxProgress.message) {
        autoBboxProgress.message?.let(::showToast)
    }

    // 生成成功后刷新字幕列表，否则用户点「查看字幕」看到的还是旧内容。
    val finishedAsr = asrProgress
    LaunchedEffect(finishedAsr?.done, finishedAsr?.cueCount) {
        if (finishedAsr?.done == true && (finishedAsr?.cueCount ?: 0) > 0) viewModel.reloadCues()
    }

    if (showAsrDialog && asrViewModel != null) {
        AsrDialog(
            progress = asrProgress,
            hint = asrHint,
            onStart = {
                // 不关闭对话框：进度和结果都在这里显示，完成后给下一步入口。
                requestAsrStart()
            },
            onCancel = { asrViewModel.cancel(item.id) },
            onDismiss = { showAsrDialog = false },
            onViewSubtitles = { showAsrDialog = false },
            onUseHardSubtitleOcr = {
                showAsrDialog = false
                selectingHardCue = true
            },
            translationAvailable = asrViewModel?.translationAvailable ?: true,
            keyterms = asrKeyterms,
            onKeytermsChange = { raw ->
                asrKeytermsScope.launch { asrViewModel?.setKeyterms(item.id, raw) }
            },
        )
    }

    ResponsiveScaffold(
        windowSize = windowSize,
        currentDestination = BottomNavDestination.MEDIA,
        onDestinationSelected = {},
        modifier = modifier.playerKeyScope(
            viewModel = viewModel,
            mode = listeningMode,
            onToggleMask = { maskMode = MaskCycle.next(maskMode, visibleCue) },
            onLookup = { showScriptSheet = true },
            onBlindSpace = {
                // 盲听：Space 重播当前句并切验证显示字幕对答案
                viewModel.replayCurrentCue()
                changeMode(ListeningMode.VERIFY)
            },
            onToggleVerify = { verifyRevealed = !verifyRevealed },
        ),
        // 播放页为沉浸态：任何尺寸、任何形态都不显示全局底栏/侧栏，与小鹦一致。
        showNavigation = false,
        showTopBar = false,
        topBar = {
            TopAppBar(
                modifier = Modifier.statusBarsPadding(),
                title = { Text(item.displayName, maxLines = 1, style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.pressScale()) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = VidLingoColors.VideoBackdrop,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                ),
            )
        },
    ) { padding ->
        // v2.1：沉浸播放页，无全局底栏；A/B 共用悬浮顶栏与三层控制区。
        // v3.2：统一走 ViewModel.seekTo，保证范围夹取与 UI 状态同步。
        val seekTo: (Long) -> Unit = viewModel::seekTo
        val cycleSpeed = {
            val steps = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
            val nextSpeed = steps.firstOrNull { it > speed + 0.01f } ?: steps.first()
            viewModel.setSpeed(nextSpeed)
            showToast("播放倍速：${nextSpeed}x")
        }
        val toggleAb = {
            if (loop != null) {
                viewModel.clearLoop()
                showToast("已清除 A-B 区间")
            } else if (cue != null) {
                viewModel.setLoop(cue!!.startMs, cue!!.endMs)
                showToast("已设为 A 点：当前句")
            } else {
                showToast("暂无字幕，无法设置 A-B 区间")
            }
        }
        val topBarLayer: @Composable () -> Unit = {
            PlayerTopOverlay(
                title = item.displayName,
                onBack = onPlayerBack,
                onMenu = { showToolsSheet = true },
                onFullscreen = toggleFullscreen,
                fullscreen = fullscreen,
            )
        }
        val deck: @Composable () -> Unit = {
            PlayerControlDeck(
                currentMs = currentPositionMs,
                durationMs = durationMs,
                isPlaying = isPlaying,
                speed = speed,
                singleCueLoop = singleCueLoop,
                abLoopActive = loop != null,
                onRecord = { onMoreAction(PlayerMoreAction.LEARNING_PANEL, null) },
                onPrev = { stepCue(false) },
                onTogglePlay = viewModel::togglePlay,
                onNext = { stepCue(true) },
                onAlign = {
                    // 同一句再点取消该句；换一句继续点即可逐句修正。
                    when (viewModel.toggleCueAlignment(visibleCue?.startMs)) {
                        com.vidlingo.core.subtitle.CueAlignmentPolicy.TapResult.ADDED ->
                            showToast("已对齐本句，换一句再点可逐句对齐")
                        com.vidlingo.core.subtitle.CueAlignmentPolicy.TapResult.REMOVED ->
                            showToast("已取消本句对齐")
                        com.vidlingo.core.subtitle.CueAlignmentPolicy.TapResult.CLEARED_ALL ->
                            showToast("已恢复原字幕时间")
                        com.vidlingo.core.subtitle.CueAlignmentPolicy.TapResult.NOOP ->
                            showToast("暂无当前句，无法对齐")
                    }
                },
                alignActive = com.vidlingo.core.subtitle.CueAlignmentPolicy.isActive(cueAnchors),
                onSeekTo = seekTo,
                onScrubStart = viewModel::beginScrub,
                onScrubEnd = viewModel::endScrub,
                onSingleCueLoop = {
                    val next = !singleCueLoop
                    viewModel.setSingleCueLoop(next)
                    showToast(if (next) "已开启单句循环" else "已关闭单句循环")
                },
                onAbLoop = { toggleAb() },
                onSkipBlank = skipBlankToNextCue,
                onSubtitleMode = cycleSubtitleModeAction,
                onMask = {
                    maskMode = MaskCycle.next(maskMode, visibleCue)
                    showToast("遮挡模式：${PlayerLabels.mask(maskMode)}")
                },
                onSpeed = cycleSpeed,
                // 长视频上方快捷栏已覆盖学习工具；控制区第三层只留核心四件套。
                compactTools = contentKind == ContentKind.LONG_FORM,
                // v3.1：竖屏短视频常驻「字幕列表」入口（半屏查看全部中英字幕）。
                onSubtitleList = if (contentKind == ContentKind.SHORT_DRAMA) {
                    { showSubtitleListSheet = true }
                } else null,
                currentMask = effectiveMask,
                onMaskSelect = { mode ->
                    maskMode = mode
                    showToast("遮挡模式：${PlayerLabels.mask(mode)}")
                },
            )
        }
        when {
            fullscreen -> Box(
                Modifier.padding(padding).fillMaxSize().background(Color.Black),
            ) {
                videoArea(Modifier.fillMaxSize(), Alignment.Center, selectionFill)
                if (overlayVisible) {
                    // 全屏时两个悬浮层必须分别贴顶/贴底；直接顺序叠放会都挤在顶部。
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.align(Alignment.TopCenter)) { topBarLayer() }
                        Box(Modifier.align(Alignment.BottomCenter)) { deck() }
                    }
                }
            }

            else -> Column(
                Modifier
                    .padding(padding)
                    .statusBarsPadding()
                    .fillMaxSize()
                    .background(VidLingoColors.VideoBackdrop),
            ) {
                if (contentKind == ContentKind.SHORT_DRAMA) {
                    // v3.4 终极：Crop 填满画面，彻底消除大面积暗色无效留白。
                    // 竖屏屏：视频占满控制区以上全部空间并 Crop 铺满（横屏视频裁左右）。
                    // 横屏/大屏：左右分栏——左侧视频填满高度并 Crop（竖屏视频裁上下），
                    // 右侧放引导/字幕区，不再把画面锁成 40% 高缩在中间留两片暗地。
                    if (windowSize == WindowSize.COMPACT) {
                        Box(
                            Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                .background(com.vidlingo.core.ui.theme.VidLingoColors.VideoBackdrop),
                        ) {
                            videoArea(Modifier.fillMaxSize(), Alignment.TopCenter, selectionFill)
                            if (overlayVisible) topBarLayer()
                        }
                        if (showSubtitleGuide) subtitleGuide(Modifier.fillMaxWidth())
                    } else {
                        Row(Modifier.weight(1f).fillMaxWidth()) {
                            Box(
                                Modifier.weight(1.9f).fillMaxHeight()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(com.vidlingo.core.ui.theme.VidLingoColors.VideoBackdrop),
                            ) {
                                videoArea(Modifier.fillMaxSize(), Alignment.Center, selectionFill)
                                if (overlayVisible) topBarLayer()
                            }
                            Column(
                                Modifier.weight(1f).fillMaxHeight()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                if (showSubtitleGuide) {
                                    subtitleGuide(Modifier.fillMaxWidth())
                                } else {
                                    CueContextList(
                                        cues = cues,
                                        currentIndex = cueIndex,
                                        onSeek = viewModel::seekToCue,
                                        onEdit = ::openCueEditor,
                                        onMerge = ::mergeCues,
                                        onExport = ::exportSubtitles,
                                        exportNotice = exportNotice,
                                        modifier = Modifier.fillMaxWidth(),
                                        autoScroll = cueAutoScroll,
                                    )
                                }
                            }
                        }
                    }
                } else {
                // v3.1 P0：视频舞台高度只由尺寸/比例决定并锁定在顶部，字幕列表占满剩余空间独立滚动。
                // 此前竖屏视频走 weight(1f) 与字幕列表的 weight(1f) 竞争，导致画面被挤压变形。
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val ratio = if (videoSize.first > 0 && videoSize.second > 0) {
                        videoSize.first.toFloat() / videoSize.second
                    } else 16f / 9f
                    val stageHeight = com.vidlingo.core.ui.VideoStagePolicy.lockedStageHeight(
                        containerWidth = maxWidth.value,
                        containerHeight = maxHeight.value.coerceAtLeast(1f),
                        videoRatio = ratio,
                    ).let { androidx.compose.ui.unit.Dp(it) }
                    Box(
                        Modifier.fillMaxWidth().height(stageHeight)
                            .clip(RoundedCornerShape(16.dp))
                            .background(com.vidlingo.core.ui.theme.VidLingoColors.VideoBackdrop),
                    ) {
                        videoArea(Modifier.fillMaxSize(), Alignment.Center, selectionFill)
                        if (overlayVisible) topBarLayer()
                    }
                }
                    // v3.1.1：快捷栏上下各 12dp 呼吸留白，独立浮于画面与字幕列表之间。
                    Spacer(Modifier.height(12.dp))
                    // v3.5：快捷栏精简到 5 项；自动滚动/自动分段/编辑收进「更多 → 高级设置」。
                    PlayerQuickActionRow(
                        onFavorite = ::bookmarkCurrentCue,
                        onExplain = { onMoreAction(PlayerMoreAction.ANALYSIS, null) },
                        onVocabulary = { onMoreAction(PlayerMoreAction.LEARNING_PANEL, null) },
                        onSearch = { cueQuery = ""; showCueSearch = true },
                    )
                    Spacer(Modifier.height(12.dp))
                    if (showSubtitleGuide) {
                        subtitleGuide(Modifier.weight(1f))
                    } else {
                        CueContextList(
                            cues = cues,
                            currentIndex = cueIndex,
                            onSeek = viewModel::seekToCue,
                            onEdit = ::openCueEditor,
                            onMerge = ::mergeCues,
                            onExport = ::exportSubtitles,
                            exportNotice = exportNotice,
                            modifier = Modifier.weight(1f),
                            autoScroll = cueAutoScroll,
                            rowHeight = 72.dp,
                        )
                    }
                }
                deck()
            }
        }
    }

    if (showScriptSheet && windowSize != WindowSize.EXPANDED) {
        ModalBottomSheet(
            onDismissRequest = { showScriptSheet = false },
            containerColor = playerSheetSurface(),
        ) {
            ScriptSheet(
                cues = cues,
                currentCue = cue,
                masteredStarts = masteredStarts,
                userLevel = userLevel,
                lexicon = cefrLexicon,
                onSeek = { viewModel.seekToCue(it); showScriptSheet = false },
                onWordClick = { word -> analysisViewModel.lookupWord(word, item.id) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showAnalysisSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAnalysisSheet = false },
            containerColor = playerSheetSurface(),
        ) {
            AnalysisCard(
                result = analysisResult,
                state = analysisState,
                onRetry = analysisViewModel::retry,
                onWordClick = { word -> analysisViewModel.lookupWord(word, item.id) },
                onClearCache = analysisViewModel::clearCurrentCache,
                onFavoriteWord = { word ->
                    cue?.let {
                        analysisViewModel.favoriteWord(word, item.id, it) {
                            showFlowNotice(
                                FlowNotice(
                                    message = "已存入生词本。",
                                    onAction = { onGoToReview(word.word) },
                                ),
                            )
                        }
                    }
                },
                onFavoriteSentence = {
                    cue?.let {
                        analysisViewModel.favoriteSentence(analysisResult?.translation.orEmpty(), item.id, it) {
                            showFlowNotice(
                                FlowNotice(
                                    message = "整句已存入生词本。",
                                    onAction = { onGoToReview(null) },
                                ),
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showClozeSheet) {
        ModalBottomSheet(
            onDismissRequest = { showClozeSheet = false },
            containerColor = playerSheetSurface(),
        ) {
            ClozePanel(
                sentence = cue?.en.orEmpty(),
                result = clozeResult,
                mode = clozeMode,
                onModeChange = clozeViewModel::setMode,
                onGenerate = {
                    val text = cue?.en.orEmpty()
                    if (text.isNotBlank()) clozeViewModel.generate(text, analysisResult?.words.orEmpty())
                },
                onReveal = { word -> cue?.let { clozeViewModel.onRevealed(word, item.id, it) } },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showModeSheet) {
        ModalBottomSheet(
            onDismissRequest = { showModeSheet = false },
            containerColor = playerSheetSurface(),
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("听力模式", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                ListeningModeToolbar(
                    mode = listeningMode,
                    onModeChange = { changeMode(it); showModeSheet = false },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    // v3.5：播放工具改为两级菜单——一级只留 6 个高频入口，低频功能收进二级「高级设置」。
    if (showToolsSheet) {
        PlayerMenuSheet(
            currentSpeed = speed,
            currentMask = maskMode,
            singleCueLoop = singleCueLoop,
            autoScroll = cueAutoScroll,
            hasBbox = hardBbox != null,
            hasHardCues = hardCues.isNotEmpty(),
            hardMaskVisible = hardMaskVisible,
            hasCueAlignment = cueAnchors.isNotEmpty(),
            containerColor = playerSheetSurface(),
            onAction = { action, value -> onMoreAction(action, value) },
            onDismiss = { showToolsSheet = false },
        )
    }

    if (showCueSearch) {
        ModalBottomSheet(
            onDismissRequest = { showCueSearch = false },
            containerColor = playerSheetSurface(),
        ) {
            CueSearchSheetContent(
                query = cueQuery,
                onQueryChange = { cueQuery = it },
                results = cueSearchResults,
                onSeek = { viewModel.seekToCue(it) },
            )
        }
    }

    // v3.1：竖屏短视频的半屏字幕列表——直接看全部中英字幕，无需切换长视频布局。
    if (showSubtitleListSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSubtitleListSheet = false },
            containerColor = playerSheetSurface(),
        ) {
            // v3.1.1：标题与列表共用同一块面板底色，消除白标题 + 黑列表的断层。
            val sheetBg = playerSheetSurface()
            val listCues = if (listShowsHard) hardCueAsCues else cues
            Column(Modifier.fillMaxWidth().navigationBarsPadding().heightIn(max = 520.dp).background(sheetBg)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "全部字幕（${listCues.size} 句）",
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    if (hardCues.isNotEmpty()) {
                        TextButton(onClick = { subtitleListShowsHard = !listShowsHard }) {
                            Text(if (listShowsHard) "常规字幕" else "硬字幕 OCR ${hardCues.size}")
                        }
                    }
                    TextButton(onClick = { cueQuery = ""; showSubtitleListSheet = false; showCueSearch = true }) {
                        Text("查找")
                    }
                }
                if (listCues.isEmpty()) {
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 160.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (listShowsHard) "暂无硬字幕 OCR 结果" else "暂无字幕，请先生成或导入",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                        )
                    }
                } else {
                    CueContextList(
                        cues = listCues,
                        currentIndex = if (listShowsHard) hardCueIndex else cueIndex,
                        onSeek = { viewModel.seekToCue(it); showSubtitleListSheet = false },
                        onEdit = { cue -> if (!listShowsHard) openCueEditor(cue) },
                        onMerge = if (listShowsHard) { _ -> } else ::mergeCues,
                        onExport = ::exportSubtitles,
                        exportNotice = exportNotice,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        autoScroll = true,
                        rowHeight = 72.dp,
                        surfaceColor = sheetBg,
                        activeRowColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                        accentColor = MaterialTheme.colorScheme.primary,
                        primaryTextColor = MaterialTheme.colorScheme.onSurface,
                        secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    // v3.8.5：人工纠错面板——文本 / 说话人 / 光标拆分 / ±0.1s 时间微调。
    editingCue?.let { cue ->
        Dialog(onDismissRequest = { editingCue = null }) {
            Column(
                Modifier
                    .fillMaxWidth(0.94f)
                    .verticalScroll(rememberScrollState())
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(20.dp))
                    .padding(20.dp),
            ) {
                Text("编辑字幕", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = editField,
                    onValueChange = { editField = it },
                    label = { Text("字幕文本（光标位置即拆分点）", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 5,
                )
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = {
                        val at = editField.selection.start
                        viewModel.splitCue(
                            cue,
                            editField.text.substring(0, at),
                            editField.text.substring(at),
                        ) { ok ->
                            showToast(if (ok) "已拆分" else "拆分失败")
                            if (ok) editingCue = null
                        }
                    },
                    enabled = editField.selection.start > 0 &&
                        editField.selection.start < editField.text.length,
                ) { Text("在此处拆分", fontSize = 12.sp) }
                Spacer(Modifier.height(8.dp))
                Box {
                    TextButton(onClick = { speakerMenuExpanded = true }) {
                        Text("说话人：${speakerLabel(editSpeaker)}", fontSize = 13.sp)
                    }
                    DropdownMenu(
                        expanded = speakerMenuExpanded,
                        onDismissRequest = { speakerMenuExpanded = false },
                    ) {
                        speakerOptions(cue.speakerId).forEach { option ->
                            DropdownMenuItem(
                                text = { Text(speakerLabel(option), fontSize = 13.sp) },
                                onClick = {
                                    editSpeaker = option
                                    speakerMenuExpanded = false
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Start", fontSize = 11.sp, modifier = Modifier.width(44.dp))
                    TextButton(
                        onClick = {
                            editStartMs = CueTimeEdit.nudgeStart(
                                editStartMs, editEndMs, -CueTimeEdit.NUDGE_MS,
                            )
                        },
                        modifier = Modifier.compactHit(),
                    ) { Text("-0.1s", fontSize = 11.sp) }
                    TextButton(
                        onClick = {
                            editStartMs = CueTimeEdit.nudgeStart(
                                editStartMs, editEndMs, CueTimeEdit.NUDGE_MS,
                            )
                        },
                        modifier = Modifier.compactHit(),
                    ) { Text("+0.1s", fontSize = 11.sp) }
                    Text(CueTimeEdit.format(editStartMs), fontSize = 11.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("End", fontSize = 11.sp, modifier = Modifier.width(44.dp))
                    TextButton(
                        onClick = {
                            editEndMs = CueTimeEdit.nudgeEnd(
                                editStartMs, editEndMs, -CueTimeEdit.NUDGE_MS,
                            )
                        },
                        modifier = Modifier.compactHit(),
                    ) { Text("-0.1s", fontSize = 11.sp) }
                    TextButton(
                        onClick = {
                            editEndMs = CueTimeEdit.nudgeEnd(
                                editStartMs, editEndMs, CueTimeEdit.NUDGE_MS,
                            )
                        },
                        modifier = Modifier.compactHit(),
                    ) { Text("+0.1s", fontSize = 11.sp) }
                    Text(CueTimeEdit.format(editEndMs), fontSize = 11.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("整句平移", fontSize = 11.sp, modifier = Modifier.width(60.dp))
                    TextButton(
                        onClick = {
                            val shifted = CueTimeEdit.shift(
                                editStartMs, editEndMs, -CueTimeEdit.SHIFT_MS,
                            )
                            editStartMs = shifted.first
                            editEndMs = shifted.second
                        },
                        modifier = Modifier.compactHit(),
                    ) { Text("-1s", fontSize = 11.sp) }
                    TextButton(
                        onClick = {
                            val shifted = CueTimeEdit.shift(
                                editStartMs, editEndMs, CueTimeEdit.SHIFT_MS,
                            )
                            editStartMs = shifted.first
                            editEndMs = shifted.second
                        },
                        modifier = Modifier.compactHit(),
                    ) { Text("+1s", fontSize = 11.sp) }
                    Text("保持时长", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { editingCue = null }) { Text("取消") }
                    TextButton(onClick = {
                        viewModel.updateCue(
                            cue, editField.text, editSpeaker, editStartMs, editEndMs,
                        ) { ok ->
                            if (ok) {
                                showToast("字幕已更新")
                                editingCue = null
                            } else {
                                showToast("保存失败，请重试")
                            }
                        }
                    }) { Text("保存") }
                }
            }
        }
    }

    if (showLearningSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLearningSheet = false },
            containerColor = playerSheetSurface(),
        ) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                sentencePanel()
                panel(Modifier.fillMaxWidth())
            }
        }
    }

    if (showUnmastered) {
        UnmasteredWordsDialog(
            entries = wordEntries,
            masteredWords = masteredWords,
            onDismiss = { showUnmastered = false },
            onAddAll = { pendingAddWords = it },
            onAddOne = { pendingAddWords = listOf(it) },
        )
    }

    if (showDictation) {
        val dictationCue = cue ?: cues.firstOrNull()
        if (dictationCue != null) {
            Dialog(onDismissRequest = { showDictation = false }) {
                // v3.1 P1：限制面板最大高度，内部可滚动，底部按钮不再被屏幕裁掉。
                Box(
                    Modifier.fillMaxWidth(0.94f).heightIn(max = 640.dp)
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(24.dp))
                        .clip(RoundedCornerShape(24.dp)),
                ) {
                    DictationScreen(
                        cues = cues,
                        initialCue = dictationCue,
                        mediaItemId = item.id,
                        onDismiss = { showDictation = false },
                        onXpGained = { amount -> xpToast = amount },
                        // v3.5：听写完成后提示「错词已加入生词本」，并给出「去复习」入口。
                        onRoundCompleted = { wrongCount ->
                            if (wrongCount > 0) {
                                dictationNotice = FlowNotice(
                                    message = "已记录听力盲区，错词已加入生词本。",
                                    onAction = {
                                        dictationNotice = null
                                        showDictation = false
                                        onGoToReview(null)
                                    },
                                )
                            }
                        },
                    )
                    // v3.5：听写提示画在 Dialog 的 Box 里并固定底部——弹窗是独立窗口，
                    // 提示必须在这里才可见；放在滚动内容里会被面板高度裁掉。
                    com.vidlingo.core.ui.FlowSnackbar(
                        notice = dictationNotice,
                        onDismiss = { dictationNotice = null },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp, vertical = 8.dp),
                        fillWidth = true,
                    )
                }
            }
        }
    }

    // v3.4.1：轻量词义浮层放在字幕气泡上方、人物主体下方；点空白即消失。
    // 暂停态不做任何拦截，播放器停住时同样可以点词查词。
    quickGloss?.let { gloss ->
        WordTooltip(
            gloss = gloss,
            bottomOffset = 16.dp + cueBubbleOffset.coerceAtMost(80.dp) + 96.dp
                + (if (fullscreen && overlayVisible) 100.dp else 0.dp),
            onDetails = { analysisViewModel.openFullLookup(gloss.word, item.id) },
            onFavorite = {
                cue?.let { current ->
                    analysisViewModel.favoriteWord(
                        WordInfo(gloss.word, "", gloss.meaning, ""),
                        item.id,
                        current,
                    )
                }
                analysisViewModel.dismissQuickGloss()
                // v3.5：告诉用户收藏去向，并给出「去复习」入口，缝合播放器与生词本/复习。
                showFlowNotice(
                    FlowNotice(
                        message = "已存入生词本。",
                        onAction = { onGoToReview(gloss.word) },
                    ),
                )
            },
            onDismiss = analysisViewModel::dismissQuickGloss,
        )
    }

    wordLookup?.let { lookup ->
        WordLookupDialog(
            lookup = lookup,
            onDismiss = analysisViewModel::dismissWordLookup,
            onJump = { occurrence ->
                viewModel.ensurePlayer().seekTo(occurrence.startMs)
                analysisViewModel.dismissWordLookup()
            },
        )
    }
}

@Composable
private fun PlayerControls(
    isPlaying: Boolean,
    isBuffering: Boolean,
    currentPositionMs: Long,
    durationMs: Long,
    onFullscreenClick: () -> Unit,
    onMoreAction: (PlayerMoreAction) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onScrubStart: (Long) -> Unit,
    onScrubEnd: (Long) -> Unit,
    onTogglePlay: () -> Unit,
) {
    var moreExpanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
        // 控制条位于视频外的底部黑边，背景由外层渐变提供，不再贴“膏药”。
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.22f),
                    )
                    Spacer(Modifier.weight(1f))
                }
                ShadowIconButton(Icons.Rounded.Fullscreen, stringResource(R.string.fullscreen)) { onFullscreenClick() }
                Box {
                    ShadowIconButton(Icons.Rounded.MoreVert, "更多") { moreExpanded = true }
                    DropdownMenu(
                        expanded = moreExpanded,
                        onDismissRequest = { moreExpanded = false },
                        containerColor = playerSheetSurface(),
                    ) {
                        listOf(
                            "听力模式" to PlayerMoreAction.MODE,
                            "字幕脚本" to PlayerMoreAction.SCRIPT,
                            "句子分析" to PlayerMoreAction.ANALYSIS,
                            "挖空练习" to PlayerMoreAction.CLOZE,
                            "听写" to PlayerMoreAction.DICTATION,
                            "未掌握词" to PlayerMoreAction.UNMASTERED,
                            "导入外挂字幕" to PlayerMoreAction.IMPORT_SUBTITLE,
                            "生成字幕（本机）" to PlayerMoreAction.GENERATE_SUBTITLE,
                            "硬字幕拖框" to PlayerMoreAction.HARD_CUE,
                            "识别硬字幕" to PlayerMoreAction.HARD_OCR,
                            "收藏本句" to PlayerMoreAction.BOOKMARK,
                            "重播本句" to PlayerMoreAction.REPLAY,
                            "下一句" to PlayerMoreAction.NEXT_CUE,
                            "字幕查找" to PlayerMoreAction.SEARCH_CUE,
                            "切换播放形态" to PlayerMoreAction.SWITCH_KIND,
                            "学习面板" to PlayerMoreAction.LEARNING_PANEL,
                        ).forEach { (label, action) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = { moreExpanded = false; onMoreAction(action) },
                            )
                        }
                    }
                }
            }
            PlaybackScrubber(currentPositionMs, durationMs, onSeekTo, onScrubStart, onScrubEnd)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShadowIconButton(Icons.Rounded.Replay10, "后退 10 秒") { onSeekBy(-10_000) }
                Spacer(Modifier.width(44.dp))
                MainPlayButton(isPlaying, onTogglePlay)
                Spacer(Modifier.width(44.dp))
                ShadowIconButton(Icons.Rounded.Forward10, "前进 10 秒") { onSeekBy(10_000) }
            }
        }
    }
}

@Composable
private fun MainPlayButton(isPlaying: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .size(62.dp)
            .shadow(14.dp, CircleShape, ambientColor = primary.copy(alpha = 0.55f), spotColor = primary.copy(alpha = 0.35f))
            .clip(CircleShape)
            .background(primary)
            .clickable(onClick = onClick)
            .pressScale(),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (isPlaying) "暂停" else "播放",
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(30.dp),
        )
    }
}

@Composable
private fun CurrentSentencePanel(
    cue: Cue?,
    onGenerate: () -> Unit,
    onReplay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onCloze: () -> Unit,
    hint: String?,
) {
    Box(Modifier.padding(horizontal = 10.dp, vertical = 2.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (cue == null) {
                Text(
                    "点击生成字幕",
                    fontSize = 13.sp,
                    color = Color.White,
                    modifier = Modifier.clickable(onClick = onGenerate).pressScale(),
                )
            } else {
                Text(
                    cue.en,
                    fontSize = 14.sp,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
                if (cue.zh.isNotBlank()) {
                    Text(cue.zh, fontSize = 12.sp, color = Color.White.copy(0.76f), textAlign = TextAlign.Center)
                }
            }
            if (!hint.isNullOrBlank()) {
                Text(hint, fontSize = 10.sp, color = Color.White.copy(0.62f))
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiniIcon(Icons.Rounded.SkipPrevious, "上一句", onPrevious)
                MiniIcon(Icons.Rounded.Replay10, "重播本句", onReplay)
                MiniIcon(Icons.Rounded.SkipNext, "下一句", onNext)
                MiniIcon(Icons.Rounded.MenuBook, "挖空练习", onCloze)
            }
        }
    }
}

@Composable
private fun MiniIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Box(
        Modifier.compactHit().clickable(onClick = onClick).pressScale(),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = Color.White.copy(0.82f),
            modifier = Modifier.size(18.dp),
        )
    }
}

/** v3.1.1：播放器内所有面板统一暖色底，避免 Material 白色 surface 在视频上刺眼。 */
@Composable
private fun playerSheetSurface(): Color =
    if (MaterialTheme.colorScheme.background == VidLingoColors.BackgroundDark) {
        VidLingoColors.SheetDark
    } else {
        VidLingoColors.SheetLight
    }

@Composable
private fun SheetOption(label: String, onClick: () -> Unit) {
    // v3.1.1：去实心浅绿块——透明底 + 绿色描边/绿字，面板保持整块暖色。
    val accent = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .clip(VidLingoShapes.Button)
            .background(Color.Transparent)
            .border(1.dp, accent, VidLingoShapes.Button)
            .clickable(onClick = onClick)
            .pressScale()
            .compactHit()
            .padding(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Text(label, fontSize = 11.sp, color = accent, maxLines = 2)
    }
}

@Composable
private fun MiniPlayerAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.compactHit().clickable(onClick = onClick).pressScale().padding(vertical = 2.dp),
    ) {
        Icon(icon, contentDescription = label, tint = Color.White.copy(0.82f), modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 10.sp, color = Color.White.copy(0.60f), maxLines = 1)
    }
}

@Composable
private fun ShadowIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    size: androidx.compose.ui.unit.Dp = 48.dp,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(size).graphicsLayer { shadowElevation = 8f }.pressScale(),
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(size * 0.62f))
    }
}

@Composable
private fun PlaybackScrubber(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    onScrubStart: (Long) -> Unit,
    onScrubEnd: (Long) -> Unit,
) {
    val fraction = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val thumb = 12.dp
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(20.dp)
            .pointerInput(durationMs) {
                var lastScrubMs = positionMs
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        if (durationMs > 0) {
                            val target = (offset.x / size.width * durationMs).toLong().coerceIn(0L, durationMs)
                            lastScrubMs = target
                            onScrubStart(target)
                        }
                    },
                    onDragEnd = { if (durationMs > 0) onScrubEnd(lastScrubMs) },
                ) { change, _ ->
                    if (durationMs > 0) {
                        val target = (change.position.x / size.width * durationMs).toLong().coerceIn(0L, durationMs)
                        lastScrubMs = target
                        onSeek(target)
                    }
                }
            },
    ) {
        val width = maxWidth
        Box(
            Modifier.align(Alignment.CenterStart).fillMaxWidth().height(4.dp)
                .clip(RoundedCornerShape(2.dp)).background(Color(0xFFB7BEAA).copy(alpha = 0.34f)),
        )
        Box(
            Modifier.align(Alignment.CenterStart).width(width * fraction).height(4.dp)
                .clip(RoundedCornerShape(2.dp)).background(Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.primary, Color(0xFF8FBC8F)))),
        )
        Box(
            Modifier.align(Alignment.CenterStart).offset(x = width * fraction - thumb / 2)
                .size(thumb).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
        )
    }
}

@Composable
private fun IconControl(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    androidx.compose.material3.IconButton(onClick = onClick, modifier = modifier.pressScale()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label, tint = Color.White)
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
        }
    }
}

@Composable
private fun ListeningModeToolbar(
    mode: ListeningMode,
    onModeChange: (ListeningMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .background(MaterialTheme.colorScheme.surfaceVariant, VidLingoShapes.Pill)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        ListeningMode.entries.forEach { entry ->
            val selected = entry == mode
            TextButton(
                onClick = { onModeChange(entry) },
                modifier = Modifier
                    .weight(1f)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        VidLingoShapes.Pill,
                    ),
            ) {
                // v3.2 P1：选中态不靠颜色单独表达，补 ✓ 图标，色弱用户也能辨认。
                if (selected) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = "已选中",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                }
                Text(
                    stringResource(
                        when (entry) {
                            ListeningMode.BLIND -> R.string.mode_blind
                            ListeningMode.VERIFY -> R.string.mode_verify
                            ListeningMode.INTENSIVE -> R.string.mode_intensive
                        },
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (selected) {
                            androidx.compose.ui.text.font.FontWeight.Bold
                        } else {
                            androidx.compose.ui.text.font.FontWeight.Medium
                        },
                    ),
                )
            }
        }
    }
}

@Composable
private fun ControlButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = VidLingoShapes.Button,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.White.copy(alpha = 0.16f),
            contentColor = Color.White,
        ),
    ) {
        Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}

@Composable
private fun LearningPanel(
    cue: Cue?,
    maskMode: MaskMode,
    onMaskChange: (MaskMode) -> Unit,
    loop: LoopRange?,
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    onSetLoop: (Long, Long) -> Unit,
    onClearLoop: () -> Unit,
    onSingleCueLoop: (Boolean) -> Unit,
    onReplay: () -> Unit,
    onImportSubtitle: () -> Unit,
    onAnalyze: () -> Unit,
    onDictation: () -> Unit,
    onShowUnmastered: () -> Unit,
    batchProgress: String,
    analysisCard: @Composable () -> Unit,
    clozePanel: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    CompositionLocalProvider(LocalContentColor provides Color.White) {
    Card(
        modifier = modifier.padding(8.dp),
        shape = VidLingoShapes.Card,
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = VidLingoColors.VideoBackdrop,
            contentColor = Color.White,
        ),
    ) {
    Column(
        Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.current_sentence),
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        Text(
            cue?.en ?: stringResource(R.string.no_cue),
            color = Color.White,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        Text(
            cue?.zh ?: "",
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        Text("遮挡模式：${PlayerLabels.mask(maskMode)} · 倍速：${speed}x")
        if (batchProgress.isNotBlank()) Text(batchProgress)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlButton(stringResource(R.string.replay), Modifier.weight(1f)) { onReplay() }
            ControlButton(stringResource(R.string.single_loop), Modifier.weight(1f)) { onSingleCueLoop(true) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlButton(stringResource(R.string.set_ab), Modifier.weight(1f)) {
                cue?.let { onSetLoop(it.startMs, it.endMs) }
            }
            ControlButton(stringResource(R.string.clear_loop), Modifier.weight(1f)) { onClearLoop() }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlButton(stringResource(R.string.mask), Modifier.weight(1f)) { onMaskChange(MaskCycle.next(maskMode, cue)) }
            ControlButton(stringResource(R.string.import_subtitle), Modifier.weight(1f)) { onImportSubtitle() }
            ControlButton("分析", Modifier.weight(1f)) { onAnalyze() }
            ControlButton("听写", Modifier.weight(1f)) { onDictation() }
            ControlButton("未掌握词", Modifier.weight(1f)) { onShowUnmastered() }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlButton("0.5x", Modifier.weight(1f)) { onSpeedChange(0.5f) }
            ControlButton("1.5x", Modifier.weight(1f)) { onSpeedChange(1.5f) }
        }
        analysisCard()
        clozePanel()
    }
    }
    }
}

private fun applyFullscreen(activity: Activity?, enable: Boolean) {
    val window = activity?.window ?: return
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    if (enable) controller.hide(WindowInsetsCompat.Type.systemBars())
    else controller.show(WindowInsetsCompat.Type.systemBars())
}

private fun Context.videoGestures(
    viewModel: PlayerViewModel,
    onSingleTap: () -> Unit,
    onHint: (GestureHint?) -> Unit,
    enabled: Boolean = true,
): Modifier = Modifier
    .pointerInput(enabled) {
        if (!enabled) return@pointerInput
        var total = 0f
        detectHorizontalDragGestures(
            onDragEnd = {
                if (total > 0) viewModel.seekBy(10_000)
                else if (total < 0) viewModel.seekBy(-10_000)
                total = 0f
            },
        ) { _, amount -> total += amount }
    }
    .pointerInput(enabled) {
        if (!enabled) return@pointerInput
        var pending = 0f
        var leftSide = true
        detectVerticalDragGestures(
            onDragStart = { onHint(currentGestureHint(this@videoGestures, leftSide)) },
            onDragEnd = {
                if (pending != 0f) {
                    applyVerticalStep(this@videoGestures, pending, leftSide)
                    pending = 0f
                }
                onHint(null) // 交给屏幕侧延迟 1 秒淡出
            },
        ) { change, amount ->
            pending += amount
            leftSide = change.position.x < size.width / 2
            if (kotlin.math.abs(pending) >= 48f) {
                applyVerticalStep(this@videoGestures, pending, leftSide)
                pending = 0f
            }
            onHint(currentGestureHint(this@videoGestures, leftSide))
        }
    }
    .pointerInput(enabled) {
        if (!enabled) return@pointerInput
        detectTapGestures(
            onTap = { onSingleTap() },
            onDoubleTap = { viewModel.togglePlay() },
            // v3.2 P1：移除「长按偷偷切 2x」的隐藏手势；倍速已在控制区一级入口。
        )
    }

private fun currentGestureHint(context: Context, brightness: Boolean): GestureHint {
    val level = if (brightness) {
        val activity = context as? Activity
        (activity?.window?.attributes?.screenBrightness?.takeIf { it > 0f } ?: 0.5f)
    } else {
        val manager = context.getSystemService(AudioManager::class.java)
        val max = manager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15
        (manager?.getStreamVolume(AudioManager.STREAM_MUSIC)?.toFloat() ?: 0f) / max.coerceAtLeast(1)
    }
    return GestureHint(brightness, level.coerceIn(0f, 1f))
}

private fun applyVerticalStep(context: Context, delta: Float, leftSide: Boolean) {
    // delta 是屏幕坐标增量（下滑 > 0）；先转成「上滑为正」再应用。
    val upward = PlayerGesturePolicy.upwardDelta(delta)
    if (leftSide) {
        val activity = context as? Activity ?: return
        val attrs = activity.window.attributes
        val current = attrs.screenBrightness.takeIf { it > 0f } ?: 0.5f
        attrs.screenBrightness = (current + upward / 2000f).coerceIn(0.05f, 1f)
        activity.window.attributes = attrs
    } else {
        val manager = context.getSystemService(AudioManager::class.java) ?: return
        manager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            if (PlayerGesturePolicy.isRaise(delta)) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
            0,
        )
    }
}

/** 键盘焦点挂在外层，保证 COMPACT/MEDIUM/EXPANDED 都能收到按键。 */
private fun Modifier.playerKeyScope(
    viewModel: PlayerViewModel,
    mode: ListeningMode,
    onToggleMask: () -> Unit,
    onLookup: () -> Unit,
    onBlindSpace: () -> Unit,
    onToggleVerify: () -> Unit,
): Modifier = composed {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    this.focusRequester(focusRequester).focusable().onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (event.nativeKeyEvent.keyCode) {
            KeyEvent.KEYCODE_SPACE -> when (mode) {
                ListeningMode.BLIND -> onBlindSpace()   // 重播 + 切验证显示字幕
                ListeningMode.VERIFY -> onToggleVerify() // 显示/隐藏字幕
                ListeningMode.INTENSIVE -> viewModel.togglePlay()
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> viewModel.seekBy(-5_000)
            KeyEvent.KEYCODE_DPAD_RIGHT -> viewModel.seekBy(5_000)
            KeyEvent.KEYCODE_D -> onLookup()
            KeyEvent.KEYCODE_M -> onToggleMask()
            KeyEvent.KEYCODE_R -> viewModel.replayCurrentCue()
            else -> {
                val speed = LoopUtils.speedForKey(event.nativeKeyEvent.keyCode)
                if (speed != null) viewModel.setSpeed(speed) else return@onPreviewKeyEvent false
            }
        }
        true
    }
}

// ---------------- Previews：COMPACT / MEDIUM / EXPANDED / 全屏 ----------------

@Preview(widthDp = 390, heightDp = 780, showBackground = true)
@Composable
private fun VideoCompactPreview() = PreviewVideo(WindowSize.COMPACT, false)

@Preview(widthDp = 700, heightDp = 420, showBackground = true)
@Composable
private fun VideoMediumPreview() = PreviewVideo(WindowSize.MEDIUM, false)

@Preview(widthDp = 1024, heightDp = 720, showBackground = true)
@Composable
private fun VideoExpandedPreview() = PreviewVideo(WindowSize.EXPANDED, false)

@Preview(widthDp = 780, heightDp = 360, showBackground = true)
@Composable
private fun VideoFullscreenPreview() = PreviewVideo(WindowSize.MEDIUM, true)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PreviewVideo(windowSize: WindowSize, fullscreen: Boolean) {
    val sample = Cue(1_000, 3_000, "你好，世界。", "Hello, world.", "Hello, world.\n你好，世界。")
    VidLingoTheme {
        ResponsiveScaffold(
            windowSize = windowSize,
            currentDestination = BottomNavDestination.MEDIA,
            onDestinationSelected = {},
            showNavigation = false,
            showTopBar = false,
            topBar = { TopAppBar(title = { Text("lecture_01.mp4") }) },
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize().background(VidLingoColors.VideoBackdrop)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("视频画面（16:9 / 9:16 自适应）", color = Color.White)
                }
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)) {
                    SubtitleOverlay(sample, windowSize, MaskMode.NONE)
                }
            }
        }
    }
}
