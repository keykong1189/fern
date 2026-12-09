package com.vidlingo.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.room.Room
import com.vidlingo.core.database.AppDatabase
import com.vidlingo.core.database.Migrations
import com.vidlingo.core.database.MediaItem
import com.vidlingo.core.database.MediaSourceType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** 仅 debug：插入一条网络测试视频，便于播放页截图；不进 release。 */
class DebugPlayerSeedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val uri = intent.getStringExtra("uri") ?: intent.data?.toString()
        uri?.let { raw ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    Uri.parse(raw), Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }
        val name = intent.getStringExtra("name") ?: "测试视频.mp4"
        val id = intent.getStringExtra("id") ?: if (uri == null) "debug_player_seed" else "debug_local_seed"
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            val db = Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                AppDatabase.DATABASE_NAME,
            )
            .addMigrations(
                Migrations.MIGRATION_1_2,
                Migrations.MIGRATION_2_3,
                Migrations.MIGRATION_3_4,
                Migrations.MIGRATION_4_5,
                Migrations.MIGRATION_5_6,
                Migrations.MIGRATION_6_7,
                Migrations.MIGRATION_7_8,
                Migrations.MIGRATION_8_9,
                Migrations.MIGRATION_9_10,
                Migrations.MIGRATION_10_11,
                Migrations.MIGRATION_11_12,
            )
            .build()
            val item = if (uri != null) {
                MediaItem(
                    id = id,
                    uri = uri,
                    displayName = name,
                    sourceType = MediaSourceType.LOCAL,
                )
            } else {
                MediaItem(
                    id = id,
                    uri = "http://10.0.2.2:8899/hard_subtitle_demo.mp4",
                    displayName = name,
                    sourceType = MediaSourceType.NETWORK,
                    videoUrl = "http://10.0.2.2:8899/hard_subtitle_demo.mp4",
                )
            }
            db.mediaDao().upsert(item)
            db.close()
        }
    }
}
