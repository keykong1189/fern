package com.vidlingo.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.vidlingo.feature.asr.AsrSubtitleScheduler
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/** 仅 debug 验收：跳过 UI 模型状态，直接入队 ASR Worker。 */
class DebugAsrReceiver : BroadcastReceiver() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface DebugEntryPoint {
        fun asrSubtitleScheduler(): AsrSubtitleScheduler
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val mediaId = intent.getStringExtra("media_id") ?: return
        val scheduler = EntryPointAccessors.fromApplication(
            context.applicationContext,
            DebugEntryPoint::class.java,
        ).asrSubtitleScheduler()
        scheduler.enqueue(mediaId)
    }

    companion object {
        const val ACTION = "com.vidlingo.app.DEBUG_ASR"
    }
}
