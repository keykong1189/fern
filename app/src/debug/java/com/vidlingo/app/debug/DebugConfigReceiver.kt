package com.vidlingo.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.vidlingo.core.storage.MediaRepository
import com.vidlingo.core.storage.SettingsRepository
import com.vidlingo.feature.asr.AsrKeytermsPolicy
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 仅 debug 构建：便于自动化验收写入 LLM 配置，release 不包含。 */
class DebugConfigReceiver : BroadcastReceiver() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface DebugEntryPoint {
        fun settingsRepository(): SettingsRepository
        fun mediaRepository(): MediaRepository
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION && intent.action != ACTION_SET_KEYTERMS) return
        val pending = goAsync()
        val entry = EntryPointAccessors.fromApplication(
            context.applicationContext,
            DebugEntryPoint::class.java,
        )
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (intent.action == ACTION_SET_KEYTERMS) {
                    val mediaId = intent.getStringExtra("mediaId")
                        ?: entry.mediaRepository().observeAll().first().firstOrNull()?.id
                        ?: return@launch
                    entry.settingsRepository().setAsrKeyterms(
                        mediaId,
                        AsrKeytermsPolicy.parse(intent.getStringExtra("keyterms").orEmpty()),
                    )
                } else {
                    intent.getStringExtra("key")?.let { entry.settingsRepository().setApiKey(it) }
                    intent.getStringExtra("url")?.let { entry.settingsRepository().setBaseUrl(it) }
                    intent.getStringExtra("model")?.let { entry.settingsRepository().setModel(it) }
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION = "com.vidlingo.app.DEBUG_CONFIG"
        const val ACTION_SET_KEYTERMS = "com.vidlingo.app.DEBUG_SET_KEYTERMS"
    }
}
