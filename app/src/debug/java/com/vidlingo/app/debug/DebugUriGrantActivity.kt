package com.vidlingo.app.debug

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.room.Room
import com.vidlingo.core.database.AppDatabase
import com.vidlingo.core.database.MediaItem
import com.vidlingo.core.database.Migrations
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Debug-only URI grant + seed. MIUI blocks adb `input tap`, and broadcast URI grants
 * are unreliable; `am start --grant-read-uri-permission` into this activity is.
 */
class DebugUriGrantActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent.data ?: run { finish(); return }
        val flags = intent.flags and (
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        )
        runCatching { contentResolver.takePersistableUriPermission(uri, flags) }
        val name = intent.getStringExtra("name") ?: "bro.mp4"
        val id = intent.getStringExtra("id") ?: "p14-bro-full"
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val db = Room.databaseBuilder(
                applicationContext, AppDatabase::class.java, AppDatabase.DATABASE_NAME,
            ).addMigrations(
                Migrations.MIGRATION_1_2, Migrations.MIGRATION_2_3, Migrations.MIGRATION_3_4,
                Migrations.MIGRATION_4_5, Migrations.MIGRATION_5_6, Migrations.MIGRATION_6_7,
                Migrations.MIGRATION_7_8, Migrations.MIGRATION_8_9, Migrations.MIGRATION_9_10,
                Migrations.MIGRATION_10_11, Migrations.MIGRATION_11_12,
            ).build()
            db.mediaDao().upsert(MediaItem(id = id, uri = uri.toString(), displayName = name))
            db.close()
        }
        finish()
    }
}
