package com.vidlingo.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.vidlingo.app.BuildConfig
import com.vidlingo.app.R
import com.vidlingo.core.storage.FirstRunPermissionPolicy
import com.vidlingo.core.storage.SafUtils
import com.vidlingo.core.ui.BottomNavDestination
import com.vidlingo.core.ui.HapticPulse
import com.vidlingo.core.ui.LocalCoverVisibilityScope
import com.vidlingo.core.ui.LocalHapticsEnabled
import com.vidlingo.core.ui.LocalIsDarkTheme
import com.vidlingo.core.ui.LocalSharedTransitionScope
import com.vidlingo.core.ui.ResponsiveScaffold
import com.vidlingo.core.ui.VidLingoTheme
import com.vidlingo.core.ui.soft.LocalSoftPalette
import com.vidlingo.core.ui.soft.SoftShapes
import com.vidlingo.core.ui.soft.SoftTheme
import com.vidlingo.core.ui.soft.SoftTypography
import com.vidlingo.core.ui.soft.softColorScheme
import com.vidlingo.core.ui.rememberWindowSize
import com.vidlingo.feature.asr.AsrViewModel
import com.vidlingo.feature.media.InvalidMediaDialog
import com.vidlingo.feature.media.MediaLibraryScreen
import com.vidlingo.feature.media.MediaLibraryViewModel
import com.vidlingo.feature.player.PlayerViewModel
import com.vidlingo.feature.player.VideoPlayerScreen
import com.vidlingo.feature.review.ReviewScreen
import com.vidlingo.feature.review.ReviewViewModel
import com.vidlingo.feature.settings.SettingsScreen
import com.vidlingo.feature.settings.SettingsViewModel
import com.vidlingo.feature.subtitle.SubtitleFontSize
import com.vidlingo.feature.vocabulary.VocabularyScreen
import com.vidlingo.feature.vocabulary.BlindSpotScreen
import com.vidlingo.feature.vocabulary.SoftVocabularyScreen
import com.vidlingo.feature.vocabulary.VocabularyViewModel
import com.vidlingo.feature.vocabulary.WordDetailSheet

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun VidLingoApp(modifier: Modifier = Modifier) {
    val windowSize = rememberWindowSize()
    val context = LocalContext.current
    // 保存 ID 而非对象：旋转/重建后仍能回到播放页，播放器由 ViewModel 保留，位置不丢。
    var activeItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSeekMs by rememberSaveable { mutableStateOf<Long?>(null) }
    // v3.5：播放器里点「去复习」→ 关闭播放页并切到复习 Tab；[pendingReviewWord] 用于定位到具体词卡。
    var pendingReviewJump by rememberSaveable { mutableStateOf(false) }
    var pendingReviewWord by rememberSaveable { mutableStateOf<String?>(null) }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: BottomNavDestination.MEDIA.route
    val currentDestination = BottomNavDestination.entries.firstOrNull { it.route == currentRoute }
        ?: BottomNavDestination.MEDIA

    val mediaViewModel: MediaLibraryViewModel = viewModel()
    val settingsViewModel: SettingsViewModel = viewModel()
    val vocabularyViewModel: VocabularyViewModel = viewModel()
    val reviewViewModel: ReviewViewModel = viewModel()
    val asrViewModel: AsrViewModel = viewModel()
    // v3.5.6-hotfix：与播放页共用同一 Activity 作用域实例，删除视频时可直接停播。
    val playerViewModel: PlayerViewModel = viewModel()
    val playerDeps = com.vidlingo.app.di.PlayerDeps.from(context.applicationContext)
    val themeMode by settingsViewModel.themeMode.collectAsState()
    val lastPermissionCheckVersion by settingsViewModel.lastPermissionCheckVersion.collectAsState()
    var showPermissionDenied by remember { mutableStateOf(false) }
    val items by mediaViewModel.items.collectAsState()
    val asrMediaIds by mediaViewModel.asrMediaIds.collectAsState()
    val folders by mediaViewModel.folders.collectAsState()
    val selectedFolderId by mediaViewModel.selectedFolder.collectAsState()
    val visibleItems by mediaViewModel.visibleItems.collectAsState()
    val recentItem by mediaViewModel.recentItem.collectAsState()
    val xpState by mediaViewModel.xpState.collectAsState()
    val plantState by mediaViewModel.plant.collectAsState()
    val gardenCollection by mediaViewModel.collection.collectAsState()
    val gardenMessage by mediaViewModel.gardenMessage.collectAsState()
    val invalidMedia by mediaViewModel.invalidMedia.collectAsState()
    // v3.8.6：启动即查 SAF 授权，避免只有进媒体库 Tab 才发现视频不可读。
    LaunchedEffect(Unit) { mediaViewModel.checkInvalidMedia() }
    // v3.9：新装/更新后首次启动自检运行时权限；只请求一次，之后按版本记录。
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        settingsViewModel.markPermissionChecked(BuildConfig.VERSION_CODE)
        showPermissionDenied = results.values.any { !it }
    }
    LaunchedEffect(lastPermissionCheckVersion) {
        if (!FirstRunPermissionPolicy.shouldCheck(lastPermissionCheckVersion, BuildConfig.VERSION_CODE)) return@LaunchedEffect
        val required = FirstRunPermissionPolicy.requiredPermissions(Build.VERSION.SDK_INT)
        val granted = required.associateWith { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }
        val missing = FirstRunPermissionPolicy.missingPermissions(granted, Build.VERSION.SDK_INT)
        if (missing.isEmpty()) {
            settingsViewModel.markPermissionChecked(BuildConfig.VERSION_CODE)
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }
    val hapticsEnabled by settingsViewModel.hapticsEnabled.collectAsState()
    // 全局 Indication 在主题外层创建，无法直接读内层 Provider；用同步值让开关立即生效。
    SideEffect { HapticPulse.enabled = hapticsEnabled }
    val subtitleFontSize by settingsViewModel.subtitleFontSize.collectAsState()
    val subtitleMaskAlpha by settingsViewModel.subtitleMaskAlpha.collectAsState()
    val cueDelayMs by settingsViewModel.cueDelayMs.collectAsState()

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) mediaViewModel.import(uri, SafUtils.displayName(context, uri))
    }
    val backupTreeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        settingsViewModel.exportBackup(uri)
    }
    val mediaTreeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            settingsViewModel.setMediaTreeUri(uri)
        }
    }
    val backupImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        settingsViewModel.requestImport(uri)
    }

    val active = items.firstOrNull { it.id == activeItemId }
    // v1.8：封面共享转场。SharedTransitionLayout 提供共享元素；任何作用域缺失时
    // CoverTransition.sharedCover 自动退化为普通 Modifier，整体仍由 Crossfade 兜底。
    SharedTransitionLayout {
        val sharedScope = this
        CompositionLocalProvider(LocalHapticsEnabled provides hapticsEnabled) {
            // AnimatedContent 实现与 Crossfade 相同的淡入淡出，但提供 AnimatedVisibilityScope，
            // 是共享元素转场的必需作用域；共享作用域缺失时自然降级为纯淡入淡出。
            AnimatedContent(
                targetState = active?.id,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
            ) { targetId ->
                val visibilityScope: AnimatedVisibilityScope = this
                CompositionLocalProvider(
                    LocalSharedTransitionScope provides sharedScope,
                    LocalCoverVisibilityScope provides visibilityScope,
                ) {
    if (targetId != null && active != null) {
        // v3.8.6：进入播放页再查一次，运行期间授权被撤销也能立刻提示。
        LaunchedEffect(activeItemId) { mediaViewModel.checkInvalidMedia() }
        VideoPlayerScreen(
            item = active,
            viewModel = playerViewModel,
            analysisViewModel = viewModel(),
            clozeViewModel = viewModel(),
            cefrLexicon = playerDeps.cefrLexicon(),
            srsRepository = playerDeps.srsRepository(),
            onBack = { activeItemId = null },
            windowSize = windowSize,
            pendingSeekMs = pendingSeekMs,
            onSeekConsumed = { pendingSeekMs = null },
            asrViewModel = asrViewModel,
            subtitleFontSize = subtitleFontSize,
            subtitleMaskAlpha = subtitleMaskAlpha,
            // v3.5：播放器里点「去复习」→ 退出播放页并切到复习 Tab，目标词优先展示。
            onGoToReview = { word ->
                pendingReviewWord = word
                pendingReviewJump = true
                activeItemId = null
            },
            onBeforeAsrStart = { mediaViewModel.checkInvalidMedia() },
            modifier = modifier,
        )
    } else {
    // v3.5：播放器里点「去复习」→ 退出播放页后切到复习 Tab，并让目标词置顶。
    // 标记在此统一消费，避免复习页内的 effect 与导航 effect 争抢造成重复导航。
    LaunchedEffect(pendingReviewJump) {
        if (pendingReviewJump) {
            pendingReviewJump = false
            reviewViewModel.focusWord(pendingReviewWord)
            pendingReviewWord = null
            navController.navigate(BottomNavDestination.REVIEW.route) {
                popUpTo(BottomNavDestination.MEDIA.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
    ResponsiveScaffold(
        windowSize = windowSize,
        currentDestination = currentDestination,
        onDestinationSelected = { destination ->
            navController.navigate(destination.route) {
                popUpTo(BottomNavDestination.MEDIA.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        },
        modifier = modifier,
        // 媒体库页使用 v1.4 自带大标题，去掉旧 TopAppBar；其余页面保留。
        // v1.6.3 全局去冗：所有页面不使用默认 TopAppBar，页面自己决定标题与安全区。
        showTopBar = false,
        topBar = {
            TopAppBar(
                modifier = Modifier.statusBarsPadding(),
                title = {
                    Text(
                        stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = BottomNavDestination.MEDIA.route,
            enterTransition = { fadeIn(animationSpec = tween(220)) },
            exitTransition = { fadeOut(animationSpec = tween(120)) },
            popEnterTransition = { fadeIn(animationSpec = tween(220)) },
            popExitTransition = { fadeOut(animationSpec = tween(120)) },
        ) {
            composable(BottomNavDestination.MEDIA.route) {
                androidx.compose.runtime.LaunchedEffect(Unit) { mediaViewModel.checkInvalidMedia() }
                MediaLibraryScreen(
                    items = items,
                    asrMediaIds = asrMediaIds,
                    folders = folders,
                    selectedFolderId = selectedFolderId,
                    visibleItems = visibleItems,
                    recentItem = recentItem,
                    xpState = xpState,
                    plant = plantState,
                    collection = gardenCollection,
                    gardenMessage = gardenMessage,
                    onWaterPlant = mediaViewModel::waterPlant,
                    onSelectFolder = mediaViewModel::setSelectedFolder,
                    onCreateFolder = mediaViewModel::createFolder,
                    onDeleteFolder = { mediaViewModel.deleteFolder(it.id) },
                    onMoveToFolder = { media, folderId -> mediaViewModel.moveToFolder(media.id, folderId) },
                    onDeleteMedia = { media ->
                        // v3.5.6-hotfix：删掉正在播放的视频时立即停播，避免残留声音。
                        playerViewModel.stopIfCurrent(media.id)
                        if (activeItemId == media.id) activeItemId = null
                        mediaViewModel.deleteMedia(media.id)
                    },
                    onImportNetwork = { url, name -> mediaViewModel.importNetwork(url, name) },
                    onImportClick = { importLauncher.launch(arrayOf("video/*")) },
                    onOpen = { activeItemId = it.id; pendingSeekMs = null },
                    modifier = Modifier.padding(padding),
                )
            }

            composable(BottomNavDestination.REVIEW.route) {
                ReviewScreen(reviewViewModel, Modifier.padding(padding))
            }

            composable(BottomNavDestination.VOCABULARY.route) {
                val words by vocabularyViewModel.words.collectAsState()
                val summary by vocabularyViewModel.summary.collectAsState()
                val sort by vocabularyViewModel.sort.collectAsState()
                val headline by vocabularyViewModel.headline.collectAsState()
                val blindTypes by vocabularyViewModel.blindTypes.collectAsState()
                val selectedType by vocabularyViewModel.selectedType.collectAsState()
                val blindRecords by vocabularyViewModel.blindRecords.collectAsState()
                val detail by vocabularyViewModel.detail.collectAsState()
                val jump: (String, Long) -> Unit = { mediaId, startMs ->
                    activeItemId = mediaId
                    pendingSeekMs = startMs
                }
                SoftVocabularyScreen(
                    words = words,
                    summary = summary,
                    sort = sort,
                    headline = headline,
                    blindTypes = blindTypes,
                    selectedType = selectedType,
                    blindRecords = blindRecords,
                    onSortChange = vocabularyViewModel::setSort,
                    onWordClick = vocabularyViewModel::openWord,
                    onJump = jump,
                    onTypeClick = vocabularyViewModel::selectType,
                    onRefresh = vocabularyViewModel::refresh,
                    modifier = Modifier.padding(padding),
                    blindContent = {
                        BlindSpotScreen(
                            headline = headline,
                            types = blindTypes,
                            selectedType = selectedType,
                            records = blindRecords,
                            onTypeClick = vocabularyViewModel::selectType,
                            onReplay = jump,
                        )
                    },
                )
                detail?.let { current ->
                    WordDetailSheet(
                        detail = current,
                        onPlay = jump,
                        onForget = vocabularyViewModel::forgetWord,
                        onDismiss = vocabularyViewModel::closeWord,
                    )
                }
            }

            composable(BottomNavDestination.SETTINGS.route) {
                val stagedKey by settingsViewModel.stagedApiKey.collectAsState()
                val savedKeyMasked by settingsViewModel.savedKeyMasked.collectAsState()
                val baseUrl by settingsViewModel.baseUrl.collectAsState()
                val model by settingsViewModel.model.collectAsState()
                val connection by settingsViewModel.connectionState.collectAsState()
                val desiredRetention by settingsViewModel.desiredRetention.collectAsState()
                val userCefrLevel by settingsViewModel.userCefrLevel.collectAsState()
                val includeAnalysisCache by settingsViewModel.includeAnalysisCache.collectAsState()
                val backupState by settingsViewModel.backupState.collectAsState()
                val pendingImportUri by settingsViewModel.pendingImportUri.collectAsState()
                val webDavConfig by settingsViewModel.webDavConfig.collectAsState()
                val syncState by settingsViewModel.syncState.collectAsState()
                val p2pUrl by settingsViewModel.p2pUrl.collectAsState()
                SoftTheme(isDark = LocalIsDarkTheme.current) {
                val softPalette = LocalSoftPalette.current
                MaterialTheme(
                    colorScheme = softColorScheme(softPalette, LocalIsDarkTheme.current),
                    shapes = SoftShapes,
                    typography = SoftTypography,
                ) {
                SettingsScreen(
                    themeMode = themeMode,
                    onThemeModeChange = settingsViewModel::setThemeMode,
                    hapticsEnabled = hapticsEnabled,
                    onHapticsEnabledChange = settingsViewModel::setHapticsEnabled,
                    subtitleFontSize = subtitleFontSize,
                    onSubtitleFontSizeChange = settingsViewModel::setSubtitleFontSize,
                    subtitleMaskAlpha = subtitleMaskAlpha,
                    onSubtitleMaskAlphaChange = settingsViewModel::setSubtitleMaskAlpha,
                    cueDelayMs = cueDelayMs,
                    onCueDelayMsChange = settingsViewModel::setCueDelayMs,
                    baseUrl = baseUrl,
                    onBaseUrlChange = settingsViewModel::setBaseUrl,
                    model = model,
                    onModelChange = settingsViewModel::setModel,
                    desiredRetention = desiredRetention,
                    onDesiredRetentionChange = settingsViewModel::setDesiredRetention,
                    userCefrLevel = userCefrLevel,
                    onUserCefrLevelChange = settingsViewModel::setUserCefrLevel,
                    stagedKey = stagedKey,
                    savedKeyMasked = savedKeyMasked,
                    onKeyChange = settingsViewModel::stageApiKey,
                    onSaveKey = settingsViewModel::saveApiKey,
                    connectionState = connection,
                    onTestConnection = settingsViewModel::testConnection,
                    onUseLocalMockConfig = settingsViewModel::useLocalMockConfig,
                    includeAnalysisCache = includeAnalysisCache,
                    onIncludeAnalysisCacheChange = settingsViewModel::setIncludeAnalysisCache,
                    backupState = backupState,
                    onExportBackup = { backupTreeLauncher.launch(null) },
                    onImportBackup = { backupImportLauncher.launch(arrayOf("application/json", "*/*")) },
                    pendingImport = pendingImportUri != null,
                    onConfirmImport = settingsViewModel::confirmImport,
                    onCancelImport = settingsViewModel::cancelImport,
                    webDavConfig = webDavConfig,
                    onWebDavConfigChange = settingsViewModel::setWebDavConfig,
                    syncState = syncState,
                    p2pUrl = p2pUrl,
                    onWebDavSync = settingsViewModel::syncNow,
                    onP2pStart = settingsViewModel::startP2p,
                    onP2pScan = settingsViewModel::mergeFromP2p,
                    onCleanupInvalidMedia = settingsViewModel::cleanupInvalidMedia,
                    onAuthorizeMediaTree = { mediaTreeLauncher.launch(null) },
                    modifier = Modifier.padding(padding),
                )
                }
                }
            }
        }
    }
}
                }
            }
        }
    }
    if (showPermissionDenied) {
        val palette = LocalSoftPalette.current
        AlertDialog(
            onDismissRequest = { showPermissionDenied = false },
            containerColor = palette.card,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("需要手机授权") },
            text = {
                Text(
                    "视频/音频读取与通知权限未全部开启。没有读取权限时无法导入本地视频；" +
                        "关闭通知后，字幕生成进度不会显示在通知栏。可在系统设置中开启。",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPermissionDenied = false
                        runCatching {
                            context.startActivity(
                                Intent(
                                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${context.packageName}"),
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                ) { Text("去设置") }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDenied = false }) { Text("稍后") }
            },
        )
    }
    // v3.8.6：全局提示，任意页面都能重新授权；稍后只关本次，进播放页/媒体库会再查。
    InvalidMediaDialog(
        invalidMedia = invalidMedia,
        onDismiss = mediaViewModel::dismissInvalidMedia,
        onRebind = { media, uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            mediaViewModel.rebindMedia(media.id, uri)
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun VidLingoAppPreview() {
    VidLingoTheme { VidLingoApp() }
}
