package com.vidlingo.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import com.vidlingo.app.ui.VidLingoApp
import com.vidlingo.core.ui.AppErrorBoundary
import com.vidlingo.core.ui.VidLingoTheme
import com.vidlingo.feature.settings.SettingsViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val settingsViewModel: SettingsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // v1.6.3 全面屏：状态栏完全透明，内容延伸到状态栏/导航栏，各页面自己处理安全区。
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge()
        setContent {
            val themeMode by settingsViewModel.themeMode.collectAsState()
            VidLingoTheme(themeMode = themeMode) {
                AppErrorBoundary { VidLingoApp() }
            }
        }
    }
}
