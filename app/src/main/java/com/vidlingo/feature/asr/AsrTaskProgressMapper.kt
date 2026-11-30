package com.vidlingo.feature.asr

import com.vidlingo.core.task.TaskPhase
import com.vidlingo.core.task.TaskProgress

/** 把 ASR 进度接入通用任务进度条（与硬字幕 OCR 复用同一浮层）。 */
object AsrTaskProgressMapper {
    fun map(progress: AsrProgress?): TaskProgress? = progress?.let {
        TaskProgress(
            phase = when {
                it.running -> TaskPhase.RUNNING
                it.cancelled -> TaskPhase.IDLE
                it.done && it.failed -> TaskPhase.FAILED
                it.done -> TaskPhase.SUCCEEDED
                else -> TaskPhase.IDLE
            },
            percent = it.percent,
            label = it.stage,
        )
    }
}
