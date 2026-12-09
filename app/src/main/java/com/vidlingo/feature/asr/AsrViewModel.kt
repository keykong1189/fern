package com.vidlingo.feature.asr

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.vidlingo.core.storage.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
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

/** Moonshine Base 随包内置；ViewModel 只负责启动/取消与进度呈现。 */
@HiltViewModel
class AsrViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scheduler: AsrSubtitleScheduler,
    private val settings: SettingsRepository,
) : ViewModel() {
    /** 无 LLM Key 时翻译结果为空，对话框需要提前告知用户。 */
    val translationAvailable: Boolean get() = settings.apiKeyBlocking().isNotBlank()

    fun keyterms(mediaId: String): Flow<String> = settings.asrKeytermsRaw(mediaId)

    suspend fun setKeyterms(mediaId: String, raw: String) {
        settings.setAsrKeyterms(mediaId, AsrKeytermsPolicy.parse(raw))
    }

    fun start(mediaId: String): Boolean {
        scheduler.enqueue(mediaId)
        return true
    }

    fun cancel(mediaId: String) = scheduler.cancel(mediaId)

    /** 删除已生成字幕后调用：清掉旧 Work 记录，让对话框回到「尚未开始生成」。 */
    fun clearHistory(mediaId: String) = scheduler.clearHistory(mediaId)

    fun progress(mediaId: String): Flow<AsrProgress?> =
        WorkManager.getInstance(context)
            .getWorkInfosByTagFlow(AsrSubtitleWorker.tagFor(mediaId)).map { infos ->
                val candidates = infos.map { info ->
                    info to AsrWorkCandidate(
                        phase = statePhase(info.state),
                        generation = info.generation,
                        cueCount = info.outputData.getInt(AsrSubtitleWorker.KEY_CUE_COUNT, 0),
                        failureReason = info.outputData.getString(AsrSubtitleWorker.KEY_FAILURE_REASON),
                    )
                }
                val selected = AsrWorkSelectionPolicy.preferred(candidates.map { it.second })
                    ?: return@map null
                val info = candidates.first { it.second == selected }.first
                val phase = when (selected.phase) {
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
                        stage = if (phase == AsrPhase.FAILED) {
                            selected.failureReason
                                ?: info.progress.getString(AsrSubtitleWorker.STAGE)
                                ?: "生成失败"
                        } else {
                            info.progress.getString(AsrSubtitleWorker.STAGE) ?: "准备中"
                        },
                        cueCount = selected.cueCount,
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
