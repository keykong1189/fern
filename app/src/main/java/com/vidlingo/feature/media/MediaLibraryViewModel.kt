package com.vidlingo.feature.media

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vidlingo.core.database.CueDao
import com.vidlingo.core.garden.GardenRepository
import com.vidlingo.core.database.Folder
import com.vidlingo.core.database.MediaItem
import com.vidlingo.core.storage.MediaRepository
import com.vidlingo.core.storage.XpManager
import com.vidlingo.core.storage.XpState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** 选中「未分类」时使用的哨兵值；null 表示「全部」。 */
const val FOLDER_UNCATEGORIZED = "__uncategorized__"

@HiltViewModel
class MediaLibraryViewModel @Inject constructor(
    private val repository: MediaRepository,
    private val cueDao: CueDao,
    private val xpManager: XpManager,
    private val garden: GardenRepository,
) : ViewModel() {
    val items = repository.observeAll().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val folders = repository.observeFolders().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _selectedFolder = MutableStateFlow<String?>(null)
    val selectedFolder = _selectedFolder.asStateFlow()

    val visibleItems = combine(items, selectedFolder) { all, folder ->
        when (folder) {
            null -> all
            FOLDER_UNCATEGORIZED -> all.filter { it.folderId == null }
            else -> all.filter { it.folderId == folder }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** 最近真正播放过的视频；从未播放时不显示「继续学习」。 */
    val recentItem = items
        .map { list -> list.filter { it.lastPositionMs > 0 && it.lastPlayedAt != null }.maxByOrNull { it.lastPlayedAt!! } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val xpState = xpManager.state.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = XpState(),
    )

    val plant = garden.plant.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )
    val collection = garden.collection.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )
    private val _gardenMessage = MutableStateFlow("今天你灌溉了我")
    val gardenMessage = _gardenMessage.asStateFlow()

    private val _asrMediaIds = MutableStateFlow<Set<String>>(emptySet())
    val asrMediaIds = _asrMediaIds.asStateFlow()

    init {
        items.onEach { _asrMediaIds.value = cueDao.asrMediaIds().toSet() }.launchIn(viewModelScope)
        viewModelScope.launch(Dispatchers.IO) {
            garden.refreshWither()
            // XP 是唯一水源：每 10 XP 1 滴，每日上限由 Repository 幂等结算。
            xpManager.state.distinctUntilChanged().collect { garden.syncXp(it.todayXp) }
        }
    }

    fun waterPlant() {
        viewModelScope.launch(Dispatchers.IO) {
            val result = garden.water()
            withContext(kotlinx.coroutines.Dispatchers.Main) { _gardenMessage.value = result.message }
        }
    }

    fun import(uri: Uri, displayName: String) {
        viewModelScope.launch { repository.import(uri, displayName) }
    }

    fun importNetwork(url: String, displayName: String) {
        viewModelScope.launch { repository.importNetwork(url, displayName) }
    }

    private val _invalidMedia = MutableStateFlow<List<MediaItem>>(emptyList())
    val invalidMedia = _invalidMedia.asStateFlow()

    /** v2.5：检测失效媒体并弹窗引导重新绑定；只更新 URI，学习进度原样保留。 */
    fun checkInvalidMedia() {
        viewModelScope.launch(Dispatchers.IO) {
            _invalidMedia.value = repository.findInvalidMedia()
        }
    }

    fun rebindMedia(id: String, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.reauthorizeMedia(id, uri)
            _invalidMedia.value = _invalidMedia.value.filterNot { it.id == id }
        }
    }

    fun dismissInvalidMedia() { _invalidMedia.value = emptyList() }

    fun cleanupInvalidMedia() {
        viewModelScope.launch {
            val ids = repository.findInvalidMedia().map { it.id }
            if (ids.isNotEmpty()) repository.deleteMedia(ids)
        }
    }

    fun setSelectedFolder(folderId: String?) {
        _selectedFolder.value = folderId
    }

    fun createFolder(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repository.createFolder(name) }
    }

    /** 删除分类：内部视频转为未分类，不清视频文件。 */
    fun deleteFolder(id: String) {
        viewModelScope.launch {
            repository.deleteFolder(id)
            if (_selectedFolder.value == id) _selectedFolder.value = null
        }
    }

    fun moveToFolder(mediaId: String, folderId: String?) {
        viewModelScope.launch { repository.moveToFolder(mediaId, folderId) }
    }

    fun deleteMedia(id: String) {
        viewModelScope.launch { repository.deleteMedia(id) }
    }
}
