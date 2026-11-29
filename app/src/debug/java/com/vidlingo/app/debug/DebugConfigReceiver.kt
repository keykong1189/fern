package com.vidlingo.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.vidlingo.core.storage.SettingsRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** 仅 debug 构建：便于自动化验收写入 LLM 配置，release 不包含。 */
class DebugConfigReceiver : BroadcastReceiver() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface DebugEntryPoint {
        fun settingsRepository(): SettingsRepository
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val pending = goAsync()
        val repository = EntryPointAccessors.fromApplication(
            context.applicationContext,
            DebugEntryPoint::class.java,
        ).settingsRepository()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                intent.getStringExtra("key")?.let { repository.setApiKey(it) }
                intent.getStringExtra("url")?.let { repository.setBaseUrl(it) }
                intent.getStringExtra("model")?.let { repository.setModel(it) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION = "com.vidlingo.app.DEBUG_CONFIG"
    }
}
