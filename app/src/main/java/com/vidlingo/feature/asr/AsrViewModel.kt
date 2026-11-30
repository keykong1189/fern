package com.vidlingo.feature.asr

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.vidlingo.core.storage.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AsrProgress(
    val percent: Int,
    val stage: String,
    val running: Boolean,
    val done: Boolean = false,
    val failed: Boolean = false,
    val cancelled: Boolean = false,
    val cueCount: Int = 0,
)

@HiltViewModel
class AsrViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val modelManager: AsrModelManager,
    private val settings: SettingsRepository,
    private val scheduler: AsrSubtitleScheduler,
) : ViewModel() {
    val selectedModel: StateFlow<AsrModel> = settings.asrModelName
        .map { AsrModel.fromName(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AsrModel.BASE)

    val downloadStates: StateFlow<List<AsrDownloadState>> = modelManager.observeDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun selectModel(model: AsrModel) {
        viewModelScope.launch { settings.setAsrModelName(model.name) }
    }

    fun download(model: AsrModel) {
        modelManager.requestDownload(model)
    }

    fun start(mediaId: String): Boolean {
        val model = selectedModel.value
        if (!modelManager.isDownloaded(model)) {
            modelManager.requestDownload(model)
            return false
        }
        scheduler.enqueue(mediaId)
        return true
    }

    fun cancel(mediaId: String) = scheduler.cancel(mediaId)

    fun progress(mediaId: String): Flow<AsrProgress?> =
        WorkManager.getInstance(context)
            .getWorkInfosByTagFlow(AsrSubtitleWorker.tagFor(mediaId)).map { infos ->
                val byPhase = infos.map { info -> info to statePhase(info.state) }
                val preferredPhase = AsrWorkSelectionPolicy.preferred(byPhase.map { it.second })
                    ?: return@map null
                val info = byPhase.first { it.second == preferredPhase }.first
                val phase = when (preferredPhase) {
                    AsrWorkPhase.PENDING -> AsrPhase.PENDING
                    AsrWorkPhase.RUNNING -> AsrPhase.RUNNING
                    AsrWorkPhase.SUCCEEDED -> AsrPhase.SUCCEEDED
                    AsrWorkPhase.FAILED -> AsrPhase.FAILED
                    AsrWorkPhase.CANCELLED -> AsrPhase.CANCELLED
                }
                AsrProgressMapper.map(
                    AsrWorkSnapshot(
                        phase = phase,
                        percent = info.progress.getInt(AsrSubtitleWorker.PROGRESS, 0),
                        stage = info.progress.getString(AsrSubtitleWorker.STAGE) ?: "准备中",
                        cueCount = info.outputData.getInt(AsrSubtitleWorker.KEY_CUE_COUNT, 0),
                    ),
                )
            }

    private fun statePhase(state: WorkInfo.State): AsrWorkPhase = when (state) {
        WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> AsrWorkPhase.PENDING
        WorkInfo.State.RUNNING -> AsrWorkPhase.RUNNING
        WorkInfo.State.SUCCEEDED -> AsrWorkPhase.SUCCEEDED
        WorkInfo.State.FAILED -> AsrWorkPhase.FAILED
        WorkInfo.State.CANCELLED -> AsrWorkPhase.CANCELLED
    }
}
