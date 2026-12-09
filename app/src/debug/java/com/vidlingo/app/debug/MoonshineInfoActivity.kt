package com.vidlingo.app.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import com.vidlingo.core.asr.MoonshineTranscriber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 仅 debug：展示 Moonshine 内置模型状态，并可手动加载到内存。 */
class MoonshineInfoActivity : ComponentActivity() {
    private val state = mutableStateOf(MoonshineInfoUiState())
    private var transcriber: MoonshineTranscriber? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                MoonshineInfoScreen(
                    state = state.value,
                    onLoad = { load() },
                )
            }
        }
        refresh()
    }

    override fun onDestroy() {
        transcriber?.close()
        transcriber = null
        super.onDestroy()
    }

    private fun refresh(
        status: String? = null,
        loadMs: Long? = null,
        error: String? = null,
        busy: Boolean = false,
    ) {
        val dir = File(filesDir, "moonshine/base-en")
        val files = MoonshineTranscriber.MODEL_FILES.map { name ->
            MoonshineFileUi(
                name = name,
                assetBytes = runCatching { assets.openFd("base-en/$name").use { it.length } }.getOrDefault(0L),
                copiedBytes = File(dir, name).let { if (it.exists()) it.length() else 0L },
            )
        }
        state.value = MoonshineInfoUiState(
            copiedDir = dir.absolutePath,
            files = files,
            status = status ?: if (transcriber?.isLoaded() == true) "模型已载入内存" else "模型文件就绪，未加载",
            loadMs = loadMs,
            busy = busy,
            error = error,
        )
    }

    private fun load() {
        lifecycleScope.launch(Dispatchers.IO) {
            refresh(status = "正在复制/加载模型…", busy = true)
            val result = runCatching {
                val engine = transcriber ?: MoonshineTranscriber(applicationContext).also { transcriber = it }
                val cost = engine.load()
                cost to (engine.isLoaded())
            }
            withContext(Dispatchers.Main) {
                result.fold(
                    onSuccess = { (cost, loaded) ->
                        refresh(
                            status = if (loaded) "模型已载入内存" else "load 返回但状态未就绪",
                            loadMs = cost,
                        )
                    },
                    onFailure = { e ->
                        refresh(status = "加载失败", error = e.message ?: e.javaClass.simpleName)
                    },
                )
            }
        }
    }
}
