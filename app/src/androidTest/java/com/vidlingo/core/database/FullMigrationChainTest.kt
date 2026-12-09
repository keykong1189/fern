package com.vidlingo.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

/**
 * v2.5：DB v1 → v12 全链路升级，验证真实数据零丢失。
 * 使用导出的 schema JSON 逐版本迁移，禁止跳级、禁止清库。
 */
@RunWith(AndroidJUnit4::class)
class FullMigrationChainTest {
    private val dbName = "vidlingo_full_migration_test.db"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList<androidx.room.migration.AutoMigrationSpec>(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    @Test
    @Throws(IOException::class)
    fun migrateV1ToV12_preservesCoreData() {
        val mediaId = "media-fixed-1"
        val cueId = "cue-fixed-1"
        val cardId = "card-fixed-1"
        val analysisHash = "hash-fixed-1"

        helper.createDatabase(dbName, 1).use { db ->
            db.execSQL(
                "INSERT INTO media_items(id,uri,displayName,durationMs,width,height,importedAt,lastPositionMs,subtitleTrackId) " +
                    "VALUES(?,?,?,?,?,?,?,?,?)",
                arrayOf<Any?>(mediaId, "content://test/re.mp4", "re.mp4", 90_000, 720, 1280, 1L, 12_345L, null),
            )
            db.execSQL(
                "INSERT INTO cue(id,mediaItemId,startMs,endMs,zh,en,raw) VALUES(?,?,?,?,?,?,?)",
                arrayOf<Any?>(cueId, mediaId, 1_000, 2_000, "你好", "hello", "raw"),
            )
            db.execSQL(
                "INSERT INTO review_cards(id,type,front,back,mediaItemId,clipStartMs,clipEndMs,contextSentence," +
                    "easeFactor,interval,repetitions,dueAt,lapses,state) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                arrayOf<Any?>(cardId, "WORD", "hello", "你好", mediaId, 1_000, 2_000, "hello world",
                    2.5, 6, 3, 9_999_999L, 0, 3),
            )
            db.execSQL(
                "INSERT INTO sentence_analysis(sentenceHash,sentence,json,createdAt,status) VALUES(?,?,?,?,?)",
                arrayOf<Any?>(analysisHash, "hello", "{}", 1L, "SUCCESS"),
            )
        }

        val migrations = arrayOf(
            Migrations.MIGRATION_1_2, Migrations.MIGRATION_2_3, Migrations.MIGRATION_3_4,
            Migrations.MIGRATION_4_5, Migrations.MIGRATION_5_6, Migrations.MIGRATION_6_7,
            Migrations.MIGRATION_7_8, Migrations.MIGRATION_8_9, Migrations.MIGRATION_9_10,
            Migrations.MIGRATION_10_11, Migrations.MIGRATION_11_12,
        )
        var migrated: androidx.sqlite.db.SupportSQLiteDatabase? = null
        for (v in 2..12) {
            migrated?.close()
            migrated = helper.runMigrationsAndValidate(dbName, v, true, *migrations)
        }

        migrated!!.use { db ->
            db.query("SELECT displayName,lastPositionMs,contentKind,sourceType FROM media_items WHERE id=?", arrayOf(mediaId)).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("re.mp4", c.getString(0))
                assertEquals(12_345L, c.getLong(1))
                assertEquals(ContentKind.SHORT_DRAMA.name, c.getString(2))
                assertEquals(MediaSourceType.LOCAL.name, c.getString(3))
            }
            db.query("SELECT source,zh,en,speakerId,speakerConfidence FROM cue WHERE id=?", arrayOf(cueId)).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("SUBTITLE", c.getString(0))
                assertEquals("你好", c.getString(1))
                assertEquals("hello", c.getString(2))
                assertTrue("旧字幕迁移后不应被贴上说话人", c.isNull(3))
                assertTrue("旧字幕迁移后不应有置信度", c.isNull(4))
            }
            db.query("SELECT stability,reps,state FROM review_cards WHERE id=?", arrayOf(cardId)).use { c ->
                assertTrue(c.moveToFirst())
                assertTrue(c.getDouble(0) > 0)
                assertEquals(3, c.getInt(1))
                assertEquals(3, c.getInt(2))
            }
            db.query("SELECT json FROM sentence_analysis WHERE sentenceHash=?", arrayOf(analysisHash)).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("{}", c.getString(0))
            }
        }
    }
}
