package com.vidlingo.app

import android.app.Application
import android.content.Intent
import android.util.Log
import com.vidlingo.core.asr.MoonshineTranscriber
import com.vidlingo.core.crash.CrashLogStore
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@HiltAndroidApp
class VidLingoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e("VidLingoCrash", "uncaught on ${thread.name}", throwable)
            CrashLogStore.append(this, thread, throwable)
            // 恢复页本身若再出错，交回系统默认处理，避免死循环。
            if (throwable.stackTrace.any { it.className.contains("RecoveryActivity") }) {
                previous?.uncaughtException(thread, throwable)
                return@setDefaultUncaughtExceptionHandler
            }
            runCatching {
                startActivity(Intent(this, RecoveryActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                })
            }
            // 不主动退出进程：留一个可重试的界面，本地数据不受影响。
        }
        // 后台预热 141MB 模型资产：用户点「开始生成」时只做 load，不再等复制。
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { MoonshineTranscriber(applicationContext).warmUpAssets() }
                .onFailure { Log.w("VidLingoWarmUp", "model assets warm-up failed", it) }
        }
    }
}
