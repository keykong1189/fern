package com.vidlingo.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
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
            )
            .build()
            db.mediaDao().upsert(
                MediaItem(
                    id = "debug_player_seed",
                    uri = "http://10.0.2.2:8899/hard_subtitle_demo.mp4",
                    displayName = "测试视频.mp4",
                    sourceType = MediaSourceType.NETWORK,
                    videoUrl = "http://10.0.2.2:8899/hard_subtitle_demo.mp4",
                ),
            )
            db.close()
        }
    }
}
