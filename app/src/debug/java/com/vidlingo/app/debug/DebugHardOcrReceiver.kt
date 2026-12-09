package com.vidlingo.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.vidlingo.core.model.NormalizedBox
import com.vidlingo.core.storage.SettingsRepository
import com.vidlingo.feature.hardsubtitle.HardSubtitleScheduler
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** 仅 debug 验收：直接给指定媒体设置字幕框并入队硬字幕 OCR。 */
class DebugHardOcrReceiver : BroadcastReceiver() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface DebugEntryPoint {
        fun settingsRepository(): SettingsRepository
        fun hardSubtitleScheduler(): HardSubtitleScheduler
    }

    override fun onReceive(context: Context, intent: Intent) {
        val mediaId = intent.getStringExtra("media_id") ?: return
        val ep = EntryPointAccessors.fromApplication(
            context.applicationContext,
            DebugEntryPoint::class.java,
        )
        val box = NormalizedBox(
            intent.getFloatExtra("x", 0.04f),
            intent.getFloatExtra("y", 0.62f),
            intent.getFloatExtra("w", 0.92f),
            intent.getFloatExtra("h", 0.28f),
        )
        val forceMmr = intent.getBooleanExtra("force_mmr", true)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            ep.settingsRepository().setHardSubtitleBbox(mediaId, box)
            ep.hardSubtitleScheduler().enqueue(mediaId, forceMmr = forceMmr)
        }
    }

    companion object {
        const val ACTION = "com.vidlingo.app.DEBUG_HARD_OCR"
    }
}
