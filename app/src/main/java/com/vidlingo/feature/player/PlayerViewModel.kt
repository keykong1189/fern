package com.vidlingo.feature.player

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import com.vidlingo.core.database.ContentKind
import com.vidlingo.core.database.DensityBucket
import com.vidlingo.core.database.DensityBucketDao
import com.vidlingo.core.database.HardCue
import com.vidlingo.core.database.HardCueDao
import com.vidlingo.core.database.MediaItem
import com.vidlingo.core.database.MediaSourceType
import com.vidlingo.core.database.WordEntry
import com.vidlingo.core.database.WordEntryDao
import com.vidlingo.core.dispatchers.DispatcherProvider
import com.vidlingo.core.network.NetworkMonitor
import com.vidlingo.core.streaming.StreamingCache
import com.vidlingo.core.model.ListeningMode
import com.vidlingo.core.model.NormalizedBox
import com.vidlingo.core.storage.MediaRepository
import com.vidlingo.core.storage.SettingsRepository
import com.vidlingo.core.storage.SafUtils
import com.vidlingo.core.subtitle.Cue
import com.vidlingo.core.subtitle.SubtitleParser
import com.vidlingo.feature.analysis.AnalysisRepository
import com.vidlingo.feature.analysis.AnalysisWorker
import com.vidlingo.feature.analysis.AnalysisScheduler
import com.vidlingo.feature.hardsubtitle.HardCueAutoLocator
import com.vidlingo.feature.hardsubtitle.HardSubtitleScheduler
import com.vidlingo.feature.hardsubtitle.HardSubtitleWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class HardOcrProgress(
    val percent: Int,
    val running: Boolean,
    val chunk: Int = 0,
    val chunks: Int = 0,
    val phase: com.vidlingo.core.task.TaskPhase = com.vidlingo.core.task.TaskPhase.RUNNING,
) {
    /** v3.1：只有 RUNNING 才渲染进度浮层；终态一律隐藏，杜绝幽灵进度条。 */
    val isVisible: Boolean get() = phase == com.vidlingo.core.task.TaskPhase.RUNNING
}

data class AutoBboxProgress(val running: Boolean = false, val message: String? = null)

/** 媒体库 durationMs 可能为 0（导入时元数据缺失），此时用播放器已解析出的时长兜底。 */
object AutoBboxDurationPolicy {
    fun resolve(metadataMs: Long, playerMs: Long): Long =
        maxOf(metadataMs.coerceAtLeast(0L), playerMs.coerceAtLeast(0L))
}

@HiltViewModel
class PlayerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaRepository: MediaRepository,
    private val dispatchers: DispatcherProvider,
    private val analysisRepository: AnalysisRepository,
    private val analysisScheduler: AnalysisScheduler,
    private val settings: SettingsRepository,
    private val wordEntryDao: WordEntryDao,
    private val densityBucketDao: DensityBucketDao,
    private val hardCueDao: HardCueDao,
    private val hardSubtitleScheduler: HardSubtitleScheduler,
    private val hardCueAutoLocator: HardCueAutoLocator,
    private val streamingCache: StreamingCache,
    private val networkMonitor: NetworkMonitor,
    private val playerController: ExoPlayerController,
) : ViewModel() {
    /** v2.5：UI 可依赖的播放控制契约，ExoPlayer 实例由控制器持有。 */
    val controller: PlayerController get() = playerController
    /** v2.5：实例由 ExoPlayerController 持有，ViewModel 只保留引用便于业务调用。 */
    private val playerInstance: ExoPlayer?
        get() = playerController.player as? ExoPlayer
    private var currentMediaId: String? = null

    /** v3.5.6-hotfix：播放生命周期统一收敛到这里，避免 Activity 作用域 VM 留下后台播放。 */
    private val lifecycleTracker = PlaybackLifecycleTracker(object : PlaybackLifecycleActions {
        override val isPlaying: Boolean get() = playerInstance?.isPlaying == true
        override fun pause() { playerInstance?.pause() }
        override fun resume() { playerInstance?.play() }
        override fun savePosition() { this@PlayerViewModel.savePosition() }
        override fun stopAndRelease() {
            currentMediaId = null
            _isPlaying.value = false
            _isBuffering.value = false
            playerController.release()
        }
    })

    private val _videoSize = MutableStateFlow(Pair(16, 9))
    val videoSize: StateFlow<Pair<Int, Int>> = _videoSize.asStateFlow()

    /** v2.0 播放页形态：prepare 时取媒体库值，菜单切换后持久化。 */
    private val _contentKind = MutableStateFlow(ContentKind.LONG_FORM)
    val contentKind: StateFlow<ContentKind> = _contentKind.asStateFlow()

    private val _cues = MutableStateFlow<List<Cue>>(emptyList())
    val cues: StateFlow<List<Cue>> = _cues.asStateFlow()

    private val _currentCue = MutableStateFlow<Cue?>(null)
    val currentCue: StateFlow<Cue?> = _currentCue.asStateFlow()

    /** v3.8.5：rawCues 为库内原始时间；_cues 为叠加全局延迟后给 UI/播放的时间。 */
    private var rawCues: List<com.vidlingo.core.subtitle.Cue> = emptyList()
    private var cueDelayMs: Long = 0L

    init {
        viewModelScope.launch(dispatchers.io) {
            settings.cueDelayMs.collect { ms ->
                if (cueDelayMs != ms) {
                    cueDelayMs = ms
                    clearCueAlignment()
                    _cues.value = applyDelay(rawCues)
                    tick()
                }
            }
        }
    }

    private fun applyDelay(list: List<com.vidlingo.core.subtitle.Cue>) =
        if (cueDelayMs == 0L) list else list.map {
            it.copy(startMs = it.startMs + cueDelayMs, endMs = it.endMs + cueDelayMs)
        }

    private fun rawCue(cue: com.vidlingo.core.subtitle.Cue) =
        cue.copy(startMs = cue.startMs - cueDelayMs, endMs = cue.endMs - cueDelayMs)

    private fun publishCues(list: List<com.vidlingo.core.subtitle.Cue>) {
        rawCues = list
        _cues.value = applyDelay(list)
    }

    /**
     * 逐句对齐锚点：每条记录「某句字幕应当在哪个媒体时刻出现」。
     * 只作用于「选句用的时刻」，不修改 Cue 时间戳、不写库，
     * 切视频或字幕重生成时清零。锚点之间做分段线性插值。
     */
    private val _cueAnchors = MutableStateFlow<List<com.vidlingo.core.subtitle.CueAnchor>>(emptyList())
    val cueAnchors: StateFlow<List<com.vidlingo.core.subtitle.CueAnchor>> = _cueAnchors.asStateFlow()

    /** 选句用的有效播放时刻：把锚点映射折算进时间轴，不改字幕本身。 */
    private fun effectiveMs(positionMs: Long): Long =
        com.vidlingo.core.subtitle.CueAlignmentPolicy.effectiveMs(positionMs, _cueAnchors.value)

    /** Cue 时间 → 媒体播放时刻，供跳句 / A-B 区间使用。 */
    private fun mediaMs(cueTimeMs: Long): Long =
        com.vidlingo.core.subtitle.CueAlignmentPolicy.mediaMs(cueTimeMs, _cueAnchors.value)

    /**
     * 点一次对齐：[anchorCueStartMs] 是当前气泡显示的句子起点。
     * 该句未锚定则新增；已锚定则取消该句；无当前句则全部恢复。
     */
    fun toggleCueAlignment(anchorCueStartMs: Long?): com.vidlingo.core.subtitle.CueAlignmentPolicy.TapResult {
        val position = playerInstance?.currentPosition
            ?: return com.vidlingo.core.subtitle.CueAlignmentPolicy.TapResult.NOOP
        val (next, result) = com.vidlingo.core.subtitle.CueAlignmentPolicy.tap(
            _cueAnchors.value, anchorCueStartMs, position,
        )
        _cueAnchors.value = next
        // 立刻重选当前句，避免等下一帧才刷新气泡。
        tick()
        return result
    }

    /** 播放工具里的「恢复全部对齐」。 */
    fun resetCueAlignment() = clearCueAlignment()

    private fun clearCueAlignment() {
        _cueAnchors.value = emptyList()
    }

    private val _loopRange = MutableStateFlow<LoopRange?>(null)
    val loopRange: StateFlow<LoopRange?> = _loopRange.asStateFlow()

    private val _speed = MutableStateFlow(1f)
    val speed: StateFlow<Float> = _speed.asStateFlow()

    private val _batchProgress = MutableStateFlow("")
    val batchProgress: StateFlow<String> = _batchProgress.asStateFlow()

    /** 备份恢复后 SAF 权限可能失效；播放器报错时提示用户重新授权。 */
    private val _playbackError = MutableStateFlow<String?>(null)
    val playbackError: StateFlow<String?> = _playbackError.asStateFlow()

    private val _listeningMode = MutableStateFlow(ListeningMode.INTENSIVE)
    val listeningMode: StateFlow<ListeningMode> = _listeningMode.asStateFlow()

    private val _singleCueLoop = MutableStateFlow(false)
    val singleCueLoop: StateFlow<Boolean> = _singleCueLoop.asStateFlow()

    private val _densityBuckets = MutableStateFlow<List<DensityBucket>>(emptyList())
    val densityBuckets: StateFlow<List<DensityBucket>> = _densityBuckets.asStateFlow()

    private val _wordEntries = MutableStateFlow<List<WordEntry>>(emptyList())
    val wordEntries: StateFlow<List<WordEntry>> = _wordEntries.asStateFlow()

    private val _hardSubtitleBbox = MutableStateFlow<NormalizedBox?>(null)
    val hardSubtitleBbox: StateFlow<NormalizedBox?> = _hardSubtitleBbox.asStateFlow()

    private val _autoBboxProgress = MutableStateFlow(AutoBboxProgress())
    val autoBboxProgress: StateFlow<AutoBboxProgress> = _autoBboxProgress.asStateFlow()

    private val _hardCues = MutableStateFlow<List<HardCue>>(emptyList())
    val hardCues: StateFlow<List<HardCue>> = _hardCues.asStateFlow()

    private val _hardOcrProgress = MutableStateFlow<HardOcrProgress?>(null)
    val hardOcrProgress: StateFlow<HardOcrProgress?> = _hardOcrProgress.asStateFlow()
    /** 上次识别进度推进的时间戳；用于 30 秒无进展超时判定。 */
    private var hardOcrLastProgressAt: Long = 0L
    /** OCR 成功后只自动跳到第一句一次，避免 SUCCEEDED 重复发射把用户画面拽回去。 */
    private var hardOcrAutoSeeked: Boolean = false

    private val _currentPositionMs = MutableStateFlow(0L)
    val currentPositionMs: StateFlow<Long> = _currentPositionMs.asStateFlow()
    /** 拖动进度条时暂停 tick 回写，否则旧位置会把预览位置弹回去。 */
    @Volatile
    private var scrubbing = false

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    fun ensurePlayer(): ExoPlayer = playerInstance ?: ExoPlayer.Builder(context)
        // DefaultDataSource 按 URI scheme 分流：content:// → ContentDataSource（本地 SAF），
        // http(s) → cacheDataSourceFactory（OkHttp + 500MB 缓存）。直接把 cache 工厂交给
        // DefaultMediaSourceFactory 会让 content:// 误入 OkHttpDataSource → Malformed URL。
        .setMediaSourceFactory(
            DefaultMediaSourceFactory(DefaultDataSource.Factory(context, streamingCache.cacheDataSourceFactory))
        )
        .build().also { player ->
        player.addListener(object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    _videoSize.value = videoSize.width to videoSize.height
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                _durationMs.value = player.duration.coerceAtLeast(0L)
                _isBuffering.value = playbackState == Player.STATE_BUFFERING
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                val message = when {
                    error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> "文件已失效"
                    error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                        error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                        if (isOnline.value) "视频加载失败或链接已失效" else "已离线，仅可播放已缓存片段"
                    error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> "链接已失效或文件已失效"
                    else -> "文件已失效，请重新授权或检查链接"
                }
                _playbackError.value = message
                _isBuffering.value = false
            }
        })
        playerController.attach(player)
    }

    /** SAF 授权失效后由用户重选文件，更新 URI 并重新起播。 */
    fun reauthorizeMedia(uri: Uri) {
        val id = currentMediaId ?: return
        viewModelScope.launch(dispatchers.io) {
            mediaRepository.reauthorizeMedia(id, uri)
            val refreshed = mediaRepository.observeAll().first().firstOrNull { it.id == id } ?: return@launch
            with(dispatchers.main) { prepare(refreshed, refreshed.subtitleTrackId) }
        }
    }

    fun prepare(item: MediaItem, subtitleUri: String?) {
        lifecycleTracker.onNewPlayback()
        val player = ensurePlayer()
        _playbackError.value = null
        val playbackUri = com.vidlingo.core.media.PlaybackUriResolver.resolve(item).toUri()
        player.setMediaItem(androidx.media3.common.MediaItem.fromUri(playbackUri))
        player.prepare()
        player.seekTo(item.lastPositionMs.coerceAtLeast(0))
        player.playWhenReady = true
        currentMediaId = item.id
        // 切视频必须先清掉上一条的字幕状态：下面各 load 都是异步的，
        // 不清就会出现「新视频画面 + 旧视频字幕」的错位，直到 DB/OCR 结果回来。
        publishCues(emptyList())
        _currentCue.value = null
        clearCueAlignment()
        _hardCues.value = emptyList()
        _hardOcrProgress.value = null
        _contentKind.value = item.contentKind
        viewModelScope.launch(dispatchers.io) {
            _listeningMode.value = settings.listeningMode(item.id).first()
            densityBucketDao.observeForMedia(item.id, com.vidlingo.core.text.EnglishTokenizer.TOKENIZER_VERSION)
                .collect { _densityBuckets.value = it }
        }
        viewModelScope.launch(dispatchers.io) {
            _wordEntries.value = wordEntryDao.forMedia(item.id, com.vidlingo.core.text.EnglishTokenizer.TOKENIZER_VERSION)
        }
        viewModelScope.launch(dispatchers.io) {
            settings.hardSubtitleBbox(item.id).collect {
                if (currentMediaId == item.id) _hardSubtitleBbox.value = it
            }
        }
        viewModelScope.launch(dispatchers.io) {
            hardCueDao.observeForMedia(item.id).collect {
                if (currentMediaId == item.id) _hardCues.value = it
            }
        }
        viewModelScope.launch(dispatchers.io) {
            WorkManager.getInstance(context)
                .getWorkInfosByTagFlow(HardSubtitleWorker.tagFor(item.id))
                .collect { infos ->
                    val info = infos.firstOrNull { it.state == WorkInfo.State.RUNNING } ?: infos.firstOrNull()
                    if (info == null) {
                        _hardOcrProgress.value = null
                        return@collect
                    }
                    val now = System.currentTimeMillis()
                    val runningInfo: WorkInfo = info
                    val phase = when (runningInfo.state) {
                        WorkInfo.State.SUCCEEDED -> com.vidlingo.core.task.TaskPhase.SUCCEEDED
                        WorkInfo.State.FAILED -> com.vidlingo.core.task.TaskPhase.FAILED
                        WorkInfo.State.CANCELLED -> com.vidlingo.core.task.TaskPhase.CANCELLED
                        // ENQUEUED/BLOCKED 尚未真正开始，按 IDLE 处理，不显示 0% 幽灵条。
                        WorkInfo.State.RUNNING ->
                            if (com.vidlingo.core.task.TaskProgressPolicy.isTimedOut(
                                    now,
                                    hardOcrLastProgressAt,
                                    _hardOcrProgress.value?.percent ?: 0,
                                )
                            ) com.vidlingo.core.task.TaskPhase.TIMED_OUT
                            else com.vidlingo.core.task.TaskPhase.RUNNING
                        else -> com.vidlingo.core.task.TaskPhase.IDLE
                    }
                    // 终态/超时/未开始：立即清空 Worker 与进度，避免幽灵条残留。
                    if (phase != com.vidlingo.core.task.TaskPhase.RUNNING) {
                        if (phase.isTerminal) hardSubtitleScheduler.cancel(item.id)
                        _hardOcrProgress.value = null
                        if (phase.isTerminal) hardOcrLastProgressAt = 0L
                        // 识别成功后自动停在首句内：用户不用自己拖进度就能看到气泡。
                        if (phase == com.vidlingo.core.task.TaskPhase.SUCCEEDED &&
                            !hardOcrAutoSeeked && _hardCues.value.isNotEmpty()
                        ) {
                            hardOcrAutoSeeked = true
                            // 必须用展示层规整后的首句：原始首条可能被 prepared() 当同起点变体过滤，
                            // 跳到它的时间会落在气泡空档，用户看到「OCR 完成却没气泡」。
                            val firstStart = com.vidlingo.feature.hardsubtitle.HardCueDisplay
                                .asCues(_hardCues.value).firstOrNull()?.startMs
                            // WorkManager flow 跑在 IO；ExoPlayer 必须在主线程访问，否则崩溃。
                            if (firstStart != null) {
                                withContext(dispatchers.main) { seekTo(firstStart + 100L) }
                            }
                        }
                        // v3.5.4：识别失败/超时自动清框，红色框不会永久粘在画面上。
                        if (phase == com.vidlingo.core.task.TaskPhase.FAILED ||
                            phase == com.vidlingo.core.task.TaskPhase.TIMED_OUT
                        ) {
                            clearBboxFor(item.id)
                        }
                        return@collect
                    }
                    val percent = runningInfo.progress.getInt(HardSubtitleWorker.PROGRESS, 0)
                    // 同一百分比期间（尤其 100% 收尾）也要刷新心跳，否则 30s 后会被误判卡死。
                    if (percent >= (_hardOcrProgress.value?.percent ?: -1)) hardOcrLastProgressAt = now
                    _hardOcrProgress.value = HardOcrProgress(
                        percent = percent,
                        running = true,
                        chunk = runningInfo.progress.getInt(HardSubtitleWorker.CHUNK, 0),
                        chunks = runningInfo.progress.getInt(HardSubtitleWorker.CHUNKS, 0),
                        phase = phase,
                    )
                }
        }
        // 30 秒心跳：即使 Worker 因异常不推进进度，也要独立触发超时清理。
        viewModelScope.launch(dispatchers.io) {
            while (true) {
                delay(5_000L)
                val current = _hardOcrProgress.value
                val mediaId = currentMediaId
                if (current?.phase == com.vidlingo.core.task.TaskPhase.RUNNING && mediaId != null &&
                    com.vidlingo.core.task.TaskProgressPolicy.isTimedOut(
                        System.currentTimeMillis(),
                        hardOcrLastProgressAt,
                        current.percent,
                    )
                ) {
                    hardSubtitleScheduler.cancel(mediaId)
                    _hardOcrProgress.value = null
                    clearBboxFor(mediaId)
                    hardOcrLastProgressAt = 0L
                }
            }
        }
        if (!subtitleUri.isNullOrBlank()) {
            loadSubtitles(subtitleUri.toUri(), SafUtils.displayName(context, subtitleUri.toUri()))
        } else {
            loadCuesFromDb(item.id)
        }
    }

    /** 生成完成后由页面调用，刷新字幕列表，避免用户看不到刚生成的结果。 */
    fun reloadCues() {
        currentMediaId?.let(::loadCuesFromDb)
    }

    /**
     * v3.8.5 用户人工纠错：改文本与说话人标签，不改时间轴。
     * 写库成功后立即同步内存列表与当前句，播放无需重新载入即读到新内容。
     */
    fun updateCue(
        cue: com.vidlingo.core.subtitle.Cue,
        newText: String,
        speakerId: Int?,
        startMs: Long = cue.startMs,
        endMs: Long = cue.endMs,
        onDone: (Boolean) -> Unit = {},
    ) {
        val mediaId = currentMediaId ?: run { onDone(false); return }
        val raw = rawCue(cue)
        val rawStart = startMs - cueDelayMs
        val rawEnd = endMs - cueDelayMs
        viewModelScope.launch(dispatchers.io) {
            val ok = analysisRepository.updateCue(
                mediaId, raw, newText, speakerId, rawStart, rawEnd,
            )
            if (ok) {
                val text = newText.trim()
                val updated = rawCues.map { existing ->
                    if (existing.startMs == raw.startMs && existing.endMs == raw.endMs) {
                        existing.copy(
                            en = text,
                            raw = AnalysisRepository.composeEditedRaw(text, existing.zh),
                            speakerId = speakerId,
                            startMs = rawStart,
                            endMs = rawEnd,
                        )
                    } else existing
                }
                publishCues(updated)
                _currentCue.value = _cues.value.firstOrNull {
                    it.startMs == rawStart + cueDelayMs && it.endMs == rawEnd + cueDelayMs
                }
            }
            withContext(dispatchers.main) { onDone(ok) }
        }
    }

    /** v3.8.5：合并相邻 cue（入参为 UI 显示时间，写库前还原为原始时间）。 */
    fun mergeCues(selected: List<com.vidlingo.core.subtitle.Cue>, onDone: (Boolean) -> Unit = {}) {
        val mediaId = currentMediaId ?: run { onDone(false); return }
        if (selected.size < 2) { onDone(false); return }
        viewModelScope.launch(dispatchers.io) {
            val ok = analysisRepository.mergeCues(mediaId, selected.map(::rawCue))
            if (ok) refreshCuesFromDb(mediaId)
            withContext(dispatchers.main) { onDone(ok) }
        }
    }

    /** v3.8.5：在光标处拆分；时间按左右字符数比例估算。 */
    fun splitCue(
        cue: com.vidlingo.core.subtitle.Cue,
        leftText: String,
        rightText: String,
        onDone: (Boolean) -> Unit = {},
    ) {
        val mediaId = currentMediaId ?: run { onDone(false); return }
        val left = leftText.trim()
        val right = rightText.trim()
        val total = (left.length + right.length).coerceAtLeast(1)
        val splitMs = cue.startMs + ((cue.endMs - cue.startMs) * left.length / total)
        viewModelScope.launch(dispatchers.io) {
            val ok = analysisRepository.splitCue(mediaId, rawCue(cue), left, right, splitMs - cueDelayMs)
            if (ok) refreshCuesFromDb(mediaId)
            withContext(dispatchers.main) { onDone(ok) }
        }
    }

    private suspend fun refreshCuesFromDb(mediaId: String) {
        if (currentMediaId != mediaId) return
        publishCues(analysisRepository.cuesForMedia(mediaId).map { entity ->
            com.vidlingo.core.subtitle.Cue(
                startMs = entity.startMs,
                endMs = entity.endMs,
                zh = entity.zh,
                en = entity.en,
                raw = entity.raw,
                speakerId = entity.speakerId,
            )
        })
    }

    /** v3.8.5：导出当前（含全局延迟与人工纠错）字幕到系统下载目录。 */
    fun exportSrt(fileName: String, onDone: (String?) -> Unit) {
        viewModelScope.launch(dispatchers.io) {
            val content = com.vidlingo.core.subtitle.SrtExporter.format(_cues.value)
            val saved = com.vidlingo.core.subtitle.SrtExporter.save(context, fileName, content)
            withContext(dispatchers.main) { onDone(saved) }
        }
    }

    /** 无外挂字幕时加载本地生成的 Cue（ASR 写入 DB）。 */
    private fun loadCuesFromDb(mediaId: String) {
        viewModelScope.launch(dispatchers.io) {
            val dbCues = analysisRepository.cuesForMedia(mediaId)
            // 切视频后旧协程可能才返回，不能让它把旧字幕写回新视频。
            if (currentMediaId != mediaId) return@launch
            Log.d(TAG, "loadCuesFromDb mediaId=$mediaId count=${dbCues.size}")
            clearCueAlignment()
            publishCues(dbCues.map { entity ->
                com.vidlingo.core.subtitle.Cue(
                    startMs = entity.startMs,
                    endMs = entity.endMs,
                    zh = entity.zh,
                    en = entity.en,
                    raw = entity.raw,
                    speakerId = entity.speakerId,
                )
            })
        }
    }

    fun loadSubtitles(uri: Uri, displayName: String) {
        viewModelScope.launch(dispatchers.io) {
            // SAF 授权可能失效（文件被覆盖/权限回收），读取失败时静默降级为空字幕
            val parsed = runCatching {
                SubtitleParser.parse(displayName, SafUtils.readText(context, uri))
            }.getOrNull()
            val id = currentMediaId ?: return@launch
            if (parsed != null) {
                clearCueAlignment()
                publishCues(parsed)
                mediaRepository.updateSubtitle(id, uri.toString())
                analysisRepository.saveCues(id, parsed)
                analysisScheduler.enqueue(id)
                observeBatchProgress(id)
            }
        }
    }

    fun togglePlay() {
        val player = playerInstance ?: return
        if (player.isPlaying) {
            player.pause()
            return
        }
        // 播完后 ExoPlayer 停在末尾，直接 play() 无反应；回到 0 再播。
        if (PlaybackControlPolicy.shouldRestart(player.playbackState, player.currentPosition, player.duration)) {
            player.seekTo(0L)
            _currentPositionMs.value = 0L
        }
        player.play()
    }

    fun seekBy(deltaMs: Long) {
        val player = playerInstance ?: return
        player.seekTo((player.currentPosition + deltaMs).coerceAtLeast(0))
    }

    /** 进度条拖动/点击跳转，集中走此处避免直接触碰 ExoPlayer 实例。 */
    fun seekTo(positionMs: Long) {
        val player = playerInstance ?: return
        val duration = player.duration
        val target = if (duration > 0) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
        player.seekTo(target)
        _currentPositionMs.value = target
    }

    /** 拖动开始：冻结播放器位置回写，并立即 seek 到按下点。 */
    fun beginScrub(positionMs: Long) {
        scrubbing = true
        seekTo(positionMs)
    }

    /** 拖动中：每帧都同步画面与当前句，暂停 tick 不会把位置弹回。 */
    fun scrubTo(positionMs: Long) = seekTo(positionMs)

    /** 松手：提交最终位置并恢复位置回写。 */
    fun endScrub(positionMs: Long) {
        seekTo(positionMs)
        scrubbing = false
    }

    /** 从生词本/盲区跳转：seek 到目标位置并开始播放。 */
    fun jumpTo(startMs: Long) {
        val player = ensurePlayer()
        player.seekTo(startMs.coerceAtLeast(0))
        player.playWhenReady = true
    }

    fun replayCurrentCue() {
        _currentCue.value?.let { playerInstance?.seekTo(mediaMs(it.startMs)) }
    }

    /** 列表点句跳转：把 Cue 时间换算回媒体时刻，保证对齐后点哪句跳哪句。 */
    fun seekToCue(cueStartMs: Long) {
        seekTo(mediaMs(cueStartMs))
    }

    fun setSpeed(value: Float) {
        val coerced = value.coerceIn(0.25f, 2f)
        playerInstance?.playbackParameters = PlaybackParameters(coerced, 1f) // pitch=1f 变速不变调
        _speed.value = coerced
    }

    /** 入参为 Cue 时间（字幕时间轴），内部换算成媒体时刻；循环在媒体时间轴上生效。 */
    fun setLoop(aMs: Long, bMs: Long) {
        val a = mediaMs(aMs)
        val b = mediaMs(bMs)
        _loopRange.value = if (b > a) LoopRange(a, b) else null
    }

    fun clearLoop() {
        _loopRange.value = null
    }

    fun setSingleCueLoop(enabled: Boolean) {
        _singleCueLoop.value = enabled
        if (enabled) _loopRange.value = null
    }

    /** 三档模式：立即更新 UI，并异步写回 per-video DataStore 偏好。 */
    fun setListeningMode(mode: ListeningMode) {
        _listeningMode.value = mode
        val id = currentMediaId ?: return
        viewModelScope.launch(dispatchers.io) { settings.setListeningMode(id, mode) }
    }

    fun setHardSubtitleBbox(box: NormalizedBox?) {
        val id = currentMediaId ?: return
        _hardSubtitleBbox.value = box
        viewModelScope.launch(dispatchers.io) { settings.setHardSubtitleBbox(id, box) }
    }

    /** 框选错了可以清除后重新拖，不用等 OCR 结果将错就错。 */
    fun clearHardSubtitleBbox() {
        currentMediaId?.let(::clearBboxFor)
    }

    private fun clearBboxFor(id: String) {
        _hardSubtitleBbox.value = null
        viewModelScope.launch(dispatchers.io) { settings.setHardSubtitleBbox(id, null) }
    }

    /** 清除已识别的硬字幕遮挡数据（保留视频与外挂字幕）。 */
    fun clearHardSubtitleCues() {
        val id = currentMediaId ?: return
        viewModelScope.launch(dispatchers.io) { hardCueDao.deleteForMedia(id) }
    }

    /** 清除本机语音识别字幕（source=ASR），保留外挂字幕与硬字幕 OCR；删完立即刷新列表。 */
    fun clearAsrCues(onDone: (Boolean) -> Unit = {}) {
        val id = currentMediaId ?: run { onDone(false); return }
        viewModelScope.launch(dispatchers.io) {
            analysisRepository.deleteAsrCues(id)
            val dbCues = analysisRepository.cuesForMedia(id)
            clearCueAlignment()
            publishCues(dbCues.map { entity ->
                com.vidlingo.core.subtitle.Cue(
                    startMs = entity.startMs,
                    endMs = entity.endMs,
                    zh = entity.zh,
                    en = entity.en,
                    raw = entity.raw,
                    speakerId = entity.speakerId,
                )
            })
            _currentCue.value = null
            onDone(dbCues.isNotEmpty())
        }
    }

    /** 自动定位：多帧全画面 OCR → 覆盖全部字幕的框 → 直接开始识别。 */
    fun autoDetectHardSubtitle(mediaId: String) {
        viewModelScope.launch(dispatchers.io) {
            _autoBboxProgress.value = AutoBboxProgress(true, "正在自动识别字幕位置…")
            val media = mediaRepository.getById(mediaId)
            if (media == null) {
                _autoBboxProgress.value = AutoBboxProgress(false, "自动定位失败：视频不存在")
                return@launch
            }
            val durationMs = AutoBboxDurationPolicy.resolve(media.durationMs, _durationMs.value)
            if (durationMs <= 0L) {
                _autoBboxProgress.value = AutoBboxProgress(false, "自动定位失败：视频时长未知，请手动框选")
                return@launch
            }
            val box = hardCueAutoLocator.detect(media.uri, durationMs)
            if (box == null) {
                _autoBboxProgress.value = AutoBboxProgress(false, "自动定位失败，请手动框选")
                return@launch
            }
            settings.setHardSubtitleBbox(mediaId, box)
            _hardSubtitleBbox.value = box
            startHardSubtitleOcr()
            _autoBboxProgress.value = AutoBboxProgress(false, "已自动定位字幕区域，正在识别画面字幕")
            delay(3_000)
            _autoBboxProgress.value = AutoBboxProgress()
        }
    }

    fun startHardSubtitleOcr() {
        val id = currentMediaId ?: return
        hardOcrAutoSeeked = false
        hardOcrLastProgressAt = System.currentTimeMillis()
        _hardOcrProgress.value = HardOcrProgress(
            percent = 0, running = true, phase = com.vidlingo.core.task.TaskPhase.RUNNING,
        )
        hardSubtitleScheduler.enqueue(id)
    }

    /** v3.1 P0：离开播放页 / 用户取消时强制回到 Idle，彻底移除进度浮层。 */
    fun clearHardOcrProgress() {
        currentMediaId?.let { hardSubtitleScheduler.cancel(it) }
        _hardOcrProgress.value = null
        hardOcrLastProgressAt = 0L
        hardOcrAutoSeeked = false
    }

    /** 当前实际用于显示的句子列表：常规字幕为空时回退硬字幕 OCR，保证气泡/跳句同源。 */
    private fun activeCues(): List<com.vidlingo.core.subtitle.Cue> =
        _cues.value.ifEmpty { com.vidlingo.feature.hardsubtitle.HardCueDisplay.asCues(_hardCues.value) }

    /** 盲听「下一句」：跳到当前 cue 之后的下一条 start；没有则不动。 */
    fun nextCue() {
        val player = playerInstance ?: return
        val effective = effectiveMs(player.currentPosition)
        val next = activeCues().firstOrNull { it.startMs > effective + 50L } ?: return
        player.seekTo(mediaMs(next.startMs))
    }

    /** 播放页悬浮小图标：跳到当前 cue 之前一条的 start；没有则回到 0。 */
    fun previousCue() {
        val player = playerInstance ?: return
        val effective = effectiveMs(player.currentPosition)
        val previous = activeCues().lastOrNull { it.startMs < effective - 200L }
        player.seekTo(previous?.let { mediaMs(it.startMs) } ?: 0L)
    }

    /** 进度条 UI 刷新节流：60fps 全量重组会拖慢整个 App，50ms 一次足够平滑。 */
    private var lastUiPublishAtMs = 0L

    /** 由 Choreographer 每帧调用；UI 进度 50ms 节流，cue 变化时立即写 state。 */
    fun tick() {
        val player = playerInstance ?: return
        if (scrubbing) return
        val position = player.currentPosition
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastUiPublishAtMs >= 50L && position != _currentPositionMs.value) {
            lastUiPublishAtMs = now
            _currentPositionMs.value = position
        }
        LoopUtils.nextPosition(position, _loopRange.value)?.let { player.seekTo(it) }
        val effective = effectiveMs(position)
        // 极短 cue（如独立 "what"）至少停留 1.5s，避免一闪而过。
        val held = _currentCue.value?.takeIf { current ->
            current.endMs - current.startMs < MIN_SHORT_CUE_HOLD_MS &&
                effective >= current.startMs &&
                effective < current.startMs + MIN_SHORT_CUE_HOLD_MS
        }
        val cue = held ?: SubtitleParser.findCue(_cues.value, effective)
        LoopUtils.cueLoopPosition(
            position, mediaMs(cue?.startMs ?: 0), mediaMs(cue?.endMs ?: 0),
            _singleCueLoop.value && cue != null,
        )
            // LoopUtils 返回的是换算后的媒体时刻，不要再转一次。
            ?.let { player.seekTo(it) }
        if (cue?.startMs != _currentCue.value?.startMs) _currentCue.value = cue
    }

    private fun observeBatchProgress(mediaId: String) {
        viewModelScope.launch(dispatchers.io) {
            flow {
                while (true) {
                    emit(WorkManager.getInstance(context).getWorkInfosByTag(AnalysisWorker.tagFor(mediaId)).get())
                    delay(1_000)
                }
            }.collect { infos ->
                    val info = infos.firstOrNull { it.state == androidx.work.WorkInfo.State.RUNNING }
                        ?: infos.firstOrNull()
                    val progress = info?.progress
                    val percent = progress?.getInt(AnalysisWorker.PROGRESS, 0) ?: 0
                    val chunk = progress?.getInt(AnalysisWorker.CHUNK, 0) ?: 0
                    val chunks = progress?.getInt(AnalysisWorker.CHUNKS, 0) ?: 0
                    _batchProgress.value = if (info == null) {
                        ""
                    } else {
                        "批量分析 $percent% · 第 $chunk/$chunks 批 · ${info.state}"
                    }
                }
        }
    }

    /** 播放页菜单手动切换形态；写入 DB 供下次进入沿用。 */
    fun setContentKind(kind: ContentKind) {
        _contentKind.value = kind
        val id = currentMediaId ?: return
        viewModelScope.launch(dispatchers.io) { mediaRepository.setContentKind(id, kind) }
    }

    fun savePosition() {
        val id = currentMediaId ?: return
        // 先同步取位置再落库：退出时会立刻 release，异步里再读会拿到已释放的 Player。
        val position = playerInstance?.currentPosition ?: return
        viewModelScope.launch(dispatchers.io) { mediaRepository.updatePosition(id, position) }
    }

    /** 宿主进入后台：暂停并记位置。 */
    fun onHostStop() = lifecycleTracker.onHostStop()

    /** 宿主回到前台：仅在后台前确实在播放时恢复。 */
    fun onHostStart() = lifecycleTracker.onHostStart()

    /** 离开播放页（返回首页、跳转复习、视频被移除）：立即停播并释放。 */
    fun onExit(mediaId: String? = null) = lifecycleTracker.onExit(mediaId, currentMediaId)

    /** 媒体库删除视频时调用；只有删掉当前视频才停播。 */
    fun stopIfCurrent(mediaId: String) = lifecycleTracker.onMediaRemoved(mediaId, currentMediaId)

    /**
     * v3.5 首次引导：进入播放器时判断是否需要浮出「点字幕可查词收藏」指引。
     * 只展示一次，标记写入 DataStore，卸载重装前不会再出现。
     */
    val guideNeeded = MutableStateFlow(false)

    fun loadGuideState() {
        viewModelScope.launch(dispatchers.io) {
            guideNeeded.value = !settings.playerGuideShown.first()
        }
    }

    fun dismissGuide() {
        viewModelScope.launch(dispatchers.io) {
            settings.setPlayerGuideShown(true)
            guideNeeded.value = false
        }
    }

    /** v3.9：字幕来源弹窗按媒体独立记忆，每个视频只在首次无字幕时自动打开。 */
    suspend fun subtitleGuideShown(mediaId: String): Boolean = withContext(dispatchers.io) {
        settings.subtitleGuideShown(mediaId).first()
    }

    fun markSubtitleGuideShown(mediaId: String) {
        viewModelScope.launch(dispatchers.io) { settings.markSubtitleGuideShown(mediaId) }
    }

    override fun onCleared() {
        playerController.release()
        super.onCleared()
    }

    private companion object {
        const val TAG = "PlayerViewModel"
        const val MIN_SHORT_CUE_HOLD_MS = 1_500L
    }
}
