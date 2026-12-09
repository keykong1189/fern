package com.vidlingo.app.debug.v20

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.room.Room
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.view.WindowCompat
import com.vidlingo.core.database.ContentKind
import com.vidlingo.core.database.MediaItem
import com.vidlingo.core.database.CueEntity
import com.vidlingo.core.database.MediaSourceType
import com.vidlingo.core.database.Migrations
import com.vidlingo.core.storage.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import com.vidlingo.core.ui.VidLingoTheme
import com.vidlingo.core.ui.rememberWindowSize
import com.vidlingo.feature.analysis.AnalysisViewModel
import com.vidlingo.feature.asr.AsrViewModel
import com.vidlingo.feature.cloze.ClozeViewModel
import com.vidlingo.feature.player.PlayerDepsViewModel
import com.vidlingo.feature.player.PlayerViewModel
import com.vidlingo.feature.player.VideoPlayerScreen
import dagger.hilt.android.AndroidEntryPoint

/**
 * v2.0 真实验收入口（仅 debug）：用真实 MediaItem + 真实 ExoPlayer 打开播放页。
 * adb: am start -n com.vidlingo.app/com.vidlingo.app.debug.v20.V20PlayerGallery \
 *      --es kind LONG_FORM|SHORT_DRAMA --ez dark true --es url http://...
 */
@AndroidEntryPoint
class V20PlayerGallery : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val kind = runCatching {
            ContentKind.valueOf(intent.getStringExtra("kind") ?: "LONG_FORM")
        }.getOrDefault(ContentKind.LONG_FORM)
        val url = intent.getStringExtra("url")
            ?: if (kind == ContentKind.SHORT_DRAMA) {
                "http://10.0.2.2:8899/vertical_sample.mp4"
            } else {
                "http://10.0.2.2:8899/hard_subtitle_demo.mp4"
            }
        val dark = intent.getBooleanExtra("dark", true)
        val noCues = intent.getBooleanExtra("noCues", false)
        val item = MediaItem(
            id = "debug_v20_${kind.name}",
            uri = url,
            displayName = if (kind == ContentKind.SHORT_DRAMA) "短剧·测试的秘密 · 2" else "The quiet power of stories.mp4",
            sourceType = MediaSourceType.NETWORK,
            videoUrl = url,
            width = if (kind == ContentKind.SHORT_DRAMA) 720 else 960,
            height = if (kind == ContentKind.SHORT_DRAMA) 1280 else 540,
            contentKind = kind,
        )
        // 静态验收字幕：真实 cue 表数据，确保多句对照/自动滚动来自真实数据链路。
        runBlocking(Dispatchers.IO) {
            val db = Room.databaseBuilder(
                applicationContext,
                com.vidlingo.core.database.AppDatabase::class.java,
                com.vidlingo.core.database.AppDatabase.DATABASE_NAME,
            ).addMigrations(
                Migrations.MIGRATION_1_2, Migrations.MIGRATION_2_3, Migrations.MIGRATION_3_4,
                Migrations.MIGRATION_4_5, Migrations.MIGRATION_5_6, Migrations.MIGRATION_6_7,
                Migrations.MIGRATION_7_8, Migrations.MIGRATION_8_9, Migrations.MIGRATION_9_10,
                Migrations.MIGRATION_10_11,
                Migrations.MIGRATION_11_12,
            ).build()
            val lines: List<Pair<String, String>> = if (noCues) emptyList() else listOf(
                "So why do we tell stories?" to "那么我们为什么要讲故事？",
                "Stories are how we make sense of a chaotic world." to "故事是我们理解混沌世界的方式。",
                "They let us step into someone else's shoes." to "它们让我们站在他人的立场上。",
                "And in that moment, something shifts inside us." to "就在那一刻，我们内心发生了某种转变。",
                "A story can change the way we see ourselves." to "一个故事可以改变我们看待自己的方式。",
                "It can change the way we treat one another." to "它也能改变我们彼此相待的方式。",
                "That is the quiet power of a good story." to "这就是一个好故事安静的力量。",
                "And it starts with listening." to "而这一切，始于倾听。",
            )
            db.cueDao().deleteForMedia(item.id)
            db.cueDao().insertAll(lines.mapIndexed { index, (en, zh) ->
                CueEntity(
                    id = "${item.id}_cue_$index",
                    mediaItemId = item.id,
                    startMs = index * 1_200L,
                    endMs = (index + 1) * 1_200L,
                    en = en,
                    zh = zh,
                    raw = en,
                )
            })
            db.close()
        }
        setContent {
            VidLingoTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
                Player(item = item)
            }
        }
    }
}

@Composable
private fun Player(item: MediaItem) {
    val activity = LocalContext.current as? ComponentActivity
    val deps: PlayerDepsViewModel = viewModel()
    VideoPlayerScreen(
        item = item,
        viewModel = viewModel(),
        analysisViewModel = viewModel(),
        clozeViewModel = viewModel(),
        cefrLexicon = deps.cefrLexicon,
        srsRepository = deps.srsRepository,
        asrViewModel = viewModel<AsrViewModel>(),
        onBack = { activity?.finish() },
        windowSize = rememberWindowSize(),
    )
}
