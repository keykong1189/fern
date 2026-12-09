package com.vidlingo.app.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.vidlingo.core.ui.VidLingoTheme
import com.vidlingo.feature.asr.AsrDialog

/** 仅 debug：直接展示生产 AsrDialog，验收 Moonshine-only 文案；不进入 release。 */
class AsrDialogGalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            VidLingoTheme {
                AsrDialog(
                    progress = null,
                    onStart = {},
                    onCancel = {},
                    onDismiss = {},
                    onViewSubtitles = {},
                    onUseHardSubtitleOcr = {},
                )
            }
        }
    }
}
