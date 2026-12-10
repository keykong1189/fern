package com.vidlingo.feature.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vidlingo.core.mastery.CefrLevel
import com.vidlingo.core.network.LlmError
import com.vidlingo.core.network.LlmRepository
import com.vidlingo.core.network.mapToLlmError
import com.vidlingo.feature.backup.BackupRepository
import com.vidlingo.core.storage.SettingsRepository
import com.vidlingo.core.storage.ThemeMode
import com.vidlingo.feature.subtitle.SubtitleFontSize
import com.vidlingo.core.storage.MediaRepository
import com.vidlingo.core.sync.P2pSyncServer
import com.vidlingo.core.sync.SyncRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

sealed interface ConnectionState {
    data object Idle : ConnectionState
    data object Loading : ConnectionState
    data class Success(val latencyMs: Long) : ConnectionState
    data class Failure(val message: String, val auth: Boolean) : ConnectionState
}

sealed interface BackupState {
    data object Idle : BackupState
    data object Working : BackupState
    data class Success(val message: String) : BackupState
    data class Failure(val message: String) : BackupState
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val llmRepository: LlmRepository,
    private val backupRepository: BackupRepository,
    private val syncRepository: SyncRepository,
    private val p2pSyncServer: P2pSyncServer,
    private val mediaRepository: MediaRepository,
) : ViewModel() {
    val themeMode = repository.themeMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ThemeMode.SYSTEM,
    )
    val baseUrl = repository.baseUrl.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = com.vidlingo.core.storage.LlmConfig.DEFAULT_BASE_URL,
    )
    val model = repository.model.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = com.vidlingo.core.storage.LlmConfig.DEFAULT_MODEL,
    )
    val userCefrLevel = repository.userCefrLevel.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CefrLevel.B1,
    )
    val desiredRetention = repository.desiredRetention.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0.9f,
    )

    val lastPermissionCheckVersion = repository.lastPermissionCheckVersion.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0,
    )

    val hapticsEnabled = repository.hapticsEnabled.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = true,
    )
    val subtitleFontSize = repository.subtitleFontSize.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SubtitleFontSize.MEDIUM,
    )
    val subtitleMaskAlpha = repository.subtitleMaskAlpha.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0.22f,
    )
    val cueDelayMs = repository.cueDelayMs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0L,
    )

    fun setCueDelayMs(ms: Long) {
        viewModelScope.launch(Dispatchers.IO) { repository.setCueDelayMs(ms) }
    }

    private val _stagedApiKey = MutableStateFlow("")
    val stagedApiKey: StateFlow<String> = _stagedApiKey.asStateFlow()

    private val _savedKeyMasked = MutableStateFlow("未设置")
    val savedKeyMasked: StateFlow<String> = _savedKeyMasked.asStateFlow()

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Idle)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _includeAnalysisCache = MutableStateFlow(false)
    val includeAnalysisCache: StateFlow<Boolean> = _includeAnalysisCache.asStateFlow()

    private val _backupState = MutableStateFlow<BackupState>(BackupState.Idle)
    val backupState: StateFlow<BackupState> = _backupState.asStateFlow()

    private val _pendingImportUri = MutableStateFlow<Uri?>(null)
    val pendingImportUri: StateFlow<Uri?> = _pendingImportUri.asStateFlow()

    val webDavConfig = repository.webDavConfig.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = com.vidlingo.core.storage.WebDavConfig(),
    )
    private val _syncState = MutableStateFlow("")
    val syncState: StateFlow<String> = _syncState.asStateFlow()

    private val _p2pUrl = MutableStateFlow("")
    val p2pUrl: StateFlow<String> = _p2pUrl.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            _savedKeyMasked.value = com.vidlingo.core.storage.LlmConfig.maskApiKey(repository.apiKeyBlocking())
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setHapticsEnabled(enabled) }
    }

    /** 权限自检完成后记录当前版本，更新后才会再次请求。 */
    fun markPermissionChecked(versionCode: Int) {
        viewModelScope.launch { repository.markPermissionChecked(versionCode) }
    }

    fun setSubtitleFontSize(size: SubtitleFontSize) {
        viewModelScope.launch { repository.setSubtitleFontSize(size) }
    }

    fun setSubtitleMaskAlpha(alpha: Float) {
        viewModelScope.launch { repository.setSubtitleMaskAlpha(alpha) }
    }

    fun stageApiKey(value: String) {
        _stagedApiKey.value = value
    }

    fun saveApiKey() {
        val key = _stagedApiKey.value.trim()
        if (key.isBlank()) return
        repository.setApiKey(key)
        _savedKeyMasked.value = com.vidlingo.core.storage.LlmConfig.maskApiKey(key)
        _stagedApiKey.value = ""
    }

    fun setBaseUrl(url: String) {
        viewModelScope.launch { repository.setBaseUrl(url) }
    }

    fun setModel(name: String) {
        viewModelScope.launch { repository.setModel(name) }
    }

    fun setUserCefrLevel(level: CefrLevel) {
        viewModelScope.launch { repository.setUserCefrLevel(level) }
    }

    fun setDesiredRetention(value: Float) {
        viewModelScope.launch { repository.setDesiredRetention(value) }
    }

    /** 仅 debug 使用：一键切换到本机 mock LLM，便于自动化验收。 */
    fun useLocalMockConfig() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setApiKey("skTEST1234567890abcd")
            repository.setBaseUrl("http://10.0.2.2:8765/v1")
            repository.setModel("gpt-4o-mini")
            _savedKeyMasked.value = com.vidlingo.core.storage.LlmConfig.maskApiKey("skTEST1234567890abcd")
        }
    }

    fun setIncludeAnalysisCache(value: Boolean) {
        _includeAnalysisCache.value = value
    }

    fun exportBackup(treeUri: Uri?) {
        if (treeUri == null) return
        _backupState.value = BackupState.Working
        viewModelScope.launch(Dispatchers.IO) {
            _backupState.value = runCatching {
                val result = backupRepository.exportToTree(treeUri, _includeAnalysisCache.value)
                BackupState.Success(
                    "已导出：${result.fileName}（${result.cardCount} 卡 / ${result.wordCount} 词 / ${result.mediaCount} 视频）",
                )
            }.getOrElse { BackupState.Failure(it.message ?: "导出失败") }
        }
    }

    fun requestImport(uri: Uri?) {
        _pendingImportUri.value = uri
    }

    fun cancelImport() {
        _pendingImportUri.value = null
    }

    fun confirmImport() {
        val uri = _pendingImportUri.value ?: return
        _pendingImportUri.value = null
        _backupState.value = BackupState.Working
        viewModelScope.launch(Dispatchers.IO) {
            _backupState.value = runCatching {
                val result = backupRepository.importFromUri(uri)
                BackupState.Success(
                    "导入完成：${result.cardCount} 卡 / ${result.wordCount} 词 / ${result.mediaCount} 视频 / ${result.blindSpotCount} 盲区",
                )
            }.getOrElse { BackupState.Failure(it.message ?: "导入失败") }
        }
    }

    fun testConnection() {
        _connectionState.value = ConnectionState.Loading
        viewModelScope.launch {
            _connectionState.value = withContext(Dispatchers.IO) {
                runCatching { ConnectionState.Success(llmRepository.ping()) }
                    .getOrElse { error ->
                        val mapped = mapToLlmError(error)
                        ConnectionState.Failure(
                            message = mapped.message ?: "连接失败",
                            auth = mapped is LlmError.AuthError,
                        )
                    }
            }
        }
    }

    fun setWebDavConfig(url: String, username: String, password: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setWebDavConfig(
                com.vidlingo.core.storage.WebDavConfig(url, username, password),
            )
        }
    }

    fun syncNow() {
        _syncState.value = "正在同步…"
        viewModelScope.launch(Dispatchers.IO) {
            _syncState.value = syncRepository.webDavSync().fold(
                onSuccess = { "同步完成：${it.cards.size} 卡 / ${it.words.size} 词" },
                onFailure = { "同步失败：${it.message ?: "未知错误"}" },
            )
        }
    }

    fun startP2p() {
        _p2pUrl.value = p2pSyncServer.start()
        _syncState.value = "已开启局域网配对，扫码即可合并"
    }

    fun mergeFromP2p(url: String) {
        _syncState.value = "正在配对…"
        viewModelScope.launch(Dispatchers.IO) {
            _syncState.value = syncRepository.mergeFromUrl(url).fold(
                onSuccess = { "配对完成：${it.cards.size} 卡 / ${it.words.size} 词" },
                onFailure = { "配对失败：${it.message ?: "未知错误"}" },
            )
        }
    }

    /** v2.5：保存用户授权的视频目录，供同名字幕自动匹配。 */
    fun setMediaTreeUri(uri: Uri) {
        viewModelScope.launch {
            repository.setMediaTreeUri(uri.toString())
            _syncState.value = "已授权视频目录，导入时自动匹配同名字幕"
        }
    }

    val mediaTreeUri = repository.mediaTreeUri

    fun cleanupInvalidMedia() {
        _syncState.value = "正在检查…"
        viewModelScope.launch(Dispatchers.IO) {
            val invalid = mediaRepository.findInvalidMedia()
            if (invalid.isEmpty()) {
                _syncState.value = "未发现失效媒体"
            } else {
                mediaRepository.deleteMedia(invalid.map { it.id })
                _syncState.value = "已清理 ${invalid.size} 个失效媒体"
            }
        }
    }

    override fun onCleared() {
        p2pSyncServer.stop()
        super.onCleared()
    }
}
