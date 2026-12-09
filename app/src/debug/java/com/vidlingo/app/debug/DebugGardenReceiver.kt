package com.vidlingo.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.room.Room
import com.vidlingo.core.database.AppDatabase
import com.vidlingo.core.database.Migrations
import com.vidlingo.core.database.PlantCollection
import com.vidlingo.core.garden.PlantGrowth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 仅 debug：向温室图鉴写入全部示例花朵，便于出图；不进 release 包。 */
class DebugGardenReceiver : BroadcastReceiver() {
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
                Migrations.MIGRATION_11_12,
            )
            .build()
            val now = System.currentTimeMillis()
            val dao = db.plantDao()
            val existing = dao.observeCollection().first().map { it.varietyName }.toSet()
            PlantGrowth.VARIETIES.forEach { name ->
                if (name !in existing) {
                    dao.addToCollection(PlantCollection(varietyName = name, bloomedAt = now))
                }
            }
            db.close()
        }
    }
}
