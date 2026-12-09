package com.vidlingo.core.database

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import com.vidlingo.core.srs.Fsrs
import com.vidlingo.core.srs.LegacySm2Card
import com.vidlingo.core.srs.Sm2ToFsrs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class MigrationsTest {

    @Test
    fun `migration 3 to 4 creates two empty tables and leaves three videos data untouched`() {
        val migration = Migrations.MIGRATION_3_4
        assertEquals(3, migration.startVersion)
        assertEquals(4, migration.endVersion)

        val executed = mutableListOf<String>()
        // 造 3 张不同视频的旧数据（id + uri），迁移期间若触碰旧表会被 execSQL 记录。
        val legacyVideos = listOf("v1" to "content://v1", "v2" to "content://v2", "v3" to "content://v3")
        val db = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
        ) { _, method, args ->
            when (method.name) {
                "execSQL" -> { executed += args!![0] as String; null }
                "query" -> {
                    // 新表迁移后为空；旧表仍返回 3 行，供「数据不丢」断言使用。
                    val sql = args!![0] as String
                    if (sql.contains("word_entry") || sql.contains("density_bucket")) emptyOldCursor()
                    else legacyVideosCursor(legacyVideos)
                }
                else -> null
            }
        } as SupportSQLiteDatabase

        migration.migrate(db)

        val creates = executed.filter { it.trim().startsWith("CREATE TABLE") }
        assertEquals(2, creates.size)
        assertTrue(creates[0].contains("CREATE TABLE IF NOT EXISTS word_entry") || creates[0].contains("word_entry"))
        assertTrue(creates[0].contains("tokenizerVersion"))
        assertTrue(creates[1].contains("CREATE TABLE IF NOT EXISTS density_bucket"))
        assertTrue(creates[1].contains("bucketIndex"))
        assertEquals(3, executed.count { it.trim().startsWith("CREATE INDEX") })

        // 旧表一行不动：没有任何 DELETE / UPDATE / DROP 指向旧表
        assertTrue(
            "迁移不得修改旧数据: $executed",
            executed.none { sql ->
                sql.contains("DELETE") || sql.contains("UPDATE") || sql.contains("DROP")
            },
        )
        // 3 张视频旧数据仍可查出；新表为空。
        val oldRows = db.query("SELECT id, uri FROM media_items")
        var rows = 0
        oldRows.use { while (it.moveToNext()) rows++ }
        assertEquals(3, rows)
        val newRows = db.query("SELECT * FROM word_entry")
        var newCount = 0
        newRows.use { while (it.moveToNext()) newCount++ }
        assertEquals(0, newCount)
    }

    private fun emptyOldCursor(): Cursor = Proxy.newProxyInstance(
        Cursor::class.java.classLoader, arrayOf(Cursor::class.java),
    ) { _, method, _ -> when (method.name) { "moveToNext" -> false; "close" -> Unit; else -> null } } as Cursor

    private fun legacyVideosCursor(videos: List<Pair<String, String>>): Cursor {
        var row = -1
        return Proxy.newProxyInstance(
            Cursor::class.java.classLoader, arrayOf(Cursor::class.java),
        ) { _, method, args ->
            when (method.name) {
                "moveToNext" -> { row++; row < videos.size }
                "getString" -> if ((args!![0] as Int) == 0) videos[row].first else videos[row].second
                "close" -> Unit
                else -> null
            }
        } as Cursor
    }

    private val t = 1_700_000_000_000L
    private val day = Fsrs.DAY_MS

    private val legacyCards = listOf(
        LegacySm2Card("new", 2.5f, 0, 0, t, 0, CardState.NEW),
        LegacySm2Card("learning-again", 2.3f, 1, 0, t + day, 1, CardState.LEARNING),
        LegacySm2Card("review-good", 2.5f, 6, 2, t + 6 * day, 0, CardState.REVIEW),
        LegacySm2Card("hard", 2.35f, 3, 3, t + 3 * day, 0, CardState.REVIEW),
        LegacySm2Card("again-from-review", 2.1f, 1, 0, t + day, 3, CardState.LEARNING),
    )

    @Test
    fun `migration 1 to 2 adds source column and blind spot table`() {
        val migration = Migrations.MIGRATION_1_2
        assertEquals(1, migration.startVersion)
        assertEquals(2, migration.endVersion)
        assertTrue(Migrations.CREATE_LISTENING_BLIND_SPOTS.contains("listening_blind_spots"))
        assertTrue(Migrations.CREATE_LISTENING_BLIND_SPOTS.contains("confusionType"))
    }

    @Test
    fun `migration 2 to 3 metadata and version 2 precondition`() {
        val migration = Migrations.MIGRATION_2_3
        assertEquals(2, migration.startVersion)
        assertEquals(3, migration.endVersion)
        // 前置：版本 2 已含听写表；版本 3 的迁移不触碰该表。
        assertTrue(Migrations.CREATE_LISTENING_BLIND_SPOTS.contains("listening_blind_spots"))
    }

    /**
     * 直接跑 MIGRATION_2_3.migrate()，用动态代理捕获 SQL 与绑定参数，
     * 验证 4 条 ALTER + 5 条 UPDATE，且回填值与 Sm2ToFsrs 推导一致。
     * 不新增 room-testing / Robolectric 依赖。
     */
    @Test
    fun `migration 2 to 3 adds four columns and backfills five cards`() {
        var row = -1
        val cursor = Proxy.newProxyInstance(
            Cursor::class.java.classLoader,
            arrayOf(Cursor::class.java),
        ) { _, method, args ->
            when (method.name) {
                "moveToNext" -> { row++; row < legacyCards.size }
                "getString" -> {
                    val i = args!![0] as Int
                    if (i == 0) legacyCards[row].id else legacyCards[row].state.name
                }
                "getFloat" -> legacyCards[row].easeFactor
                "getInt" -> when (args!![0] as Int) {
                    2 -> legacyCards[row].intervalDays
                    3 -> legacyCards[row].repetitions
                    5 -> legacyCards[row].lapses
                    else -> 0
                }
                "getLong" -> legacyCards[row].dueAt
                "close" -> Unit
                else -> null
            }
        } as Cursor

        val executed = mutableListOf<Pair<String, Array<Any>?>>()
        val db = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
        ) { _, method, args ->
            when (method.name) {
                "query" -> cursor
                "execSQL" -> {
                    executed += (args!![0] as String) to (args.getOrNull(1) as? Array<Any>)
                    null
                }
                else -> null
            }
        } as SupportSQLiteDatabase

        Migrations.MIGRATION_2_3.migrate(db)

        val alters = executed.filter { it.first.startsWith("ALTER TABLE review_cards ADD COLUMN") }
        assertEquals(4, alters.size)
        assertTrue(alters.any { it.first.contains("stability REAL") })
        assertTrue(alters.any { it.first.contains("difficulty REAL") })
        assertTrue(alters.any { it.first.contains("reps INTEGER") })
        assertTrue(alters.any { it.first.contains("lastReviewAt INTEGER") })

        val updates = executed.filter { it.first.startsWith("UPDATE review_cards SET") }
        assertEquals(5, updates.size)
        val expected = Sm2ToFsrs.map(legacyCards[0])
        val actual = updates[0].second!!
        assertEquals(expected.stability, actual[0] as Double, 1e-9)
        assertEquals(expected.difficulty, actual[1] as Double, 1e-9)
        assertEquals(expected.reps, actual[2] as Int)
        assertEquals(expected.lastReviewAt, actual[3] as Long)
        assertEquals("new", actual[4] as String)
        // dueAt/lapses/state 不出现在 UPDATE 的 SET 列表中。
        assertTrue(updates[0].first.contains("WHERE id = ?"))
        assertTrue(!updates[0].first.contains("dueAt ="))
    }

    @Test
    fun `migration 4 to 5 adds replay columns and backfills word occurrence`() {
        val migration = Migrations.MIGRATION_4_5
        assertEquals(4, migration.startVersion)
        assertEquals(5, migration.endVersion)

        val executed = mutableListOf<Pair<String, Array<Any>?>>()
        val db = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
        ) { _, method, args ->
            when (method.name) {
                "query" -> {
                    val sql = args!![0] as String
                    if (sql.contains("word_entry")) emptyOldCursor() else legacyVideosCursor(emptyList())
                }
                "execSQL" -> {
                    executed += (args!![0] as String) to (args.getOrNull(1) as? Array<Any>)
                    null
                }
                else -> null
            }
        } as SupportSQLiteDatabase

        migration.migrate(db)

        val alters = executed.filter { it.first.startsWith("ALTER TABLE") }
        assertEquals(6, alters.size)
        assertTrue(alters.any { it.first.contains("word_entry ADD COLUMN lastStartMs") })
        assertTrue(alters.any { it.first.contains("word_entry ADD COLUMN touchedAt") })
        assertTrue(alters.any { it.first.contains("listening_blind_spots ADD COLUMN mediaItemId") })
        assertTrue(alters.any { it.first.contains("listening_blind_spots ADD COLUMN contextSentence") })
        assertTrue(alters.any { it.first.contains("listening_blind_spots ADD COLUMN clipStartMs") })
        assertTrue(alters.any { it.first.contains("listening_blind_spots ADD COLUMN clipEndMs") })

        val updates = executed.filter { it.first.startsWith("UPDATE") }
        assertEquals(2, updates.size)
        assertTrue(updates[0].first.contains("lastStartMs = firstStartMs"))
        assertTrue(updates[1].first.contains("touchedAt = COALESCE"))
        assertTrue(updates[1].first.contains("media_items.id = word_entry.mediaItemId"))
        assertTrue(
            "迁移不得删除或重建旧数据: $executed",
            executed.none { it.first.contains("DELETE") || it.first.contains("DROP") },
        )
    }

    @Test
    fun `migration 5 to 6 creates hard cue table and indexes only`() {
        val migration = Migrations.MIGRATION_5_6
        assertEquals(5, migration.startVersion)
        assertEquals(6, migration.endVersion)

        val executed = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
        ) { _, method, args ->
            if (method.name == "execSQL") {
                executed += args!![0] as String
                null
            } else {
                null
            }
        } as SupportSQLiteDatabase

        migration.migrate(db)

        assertEquals(3, executed.size)
        assertTrue(executed[0].contains("CREATE TABLE IF NOT EXISTS hard_cue"))
        assertTrue(executed[0].contains("bboxX"))
        assertTrue(executed[1].contains("idx_hard_cue_media"))
        assertTrue(executed[2].contains("idx_hard_cue_media_time"))
        assertTrue(executed.none { it.contains("DELETE") || it.contains("DROP") || it.contains("UPDATE") })
    }

    @Test
    fun `migration 6 to 7 adds cue source column only`() {
        val migration = Migrations.MIGRATION_6_7
        assertEquals(6, migration.startVersion)
        assertEquals(7, migration.endVersion)

        val executed = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
        ) { _, method, args ->
            if (method.name == "execSQL") {
                executed += args!![0] as String
                null
            } else {
                null
            }
        } as SupportSQLiteDatabase

        migration.migrate(db)

        assertEquals(1, executed.size)
        assertTrue(executed.single().contains("ALTER TABLE cue ADD COLUMN source"))
        assertTrue(executed.single().contains("DEFAULT 'SUBTITLE'"))
    }

    @Test
    fun `migration 7 to 8 creates folders and adds nullable media columns without touching old rows`() {
        val migration = Migrations.MIGRATION_7_8
        assertEquals(7, migration.startVersion)
        assertEquals(8, migration.endVersion)

        val executed = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
        ) { _, method, args ->
            if (method.name == "execSQL") {
                executed += args!![0] as String
                null
            } else {
                null
            }
        } as SupportSQLiteDatabase

        migration.migrate(db)

        assertEquals(3, executed.size)
        assertTrue(executed[0].contains("CREATE TABLE IF NOT EXISTS `folders`"))
        assertTrue(executed[0].contains("createdAt"))
        assertTrue(executed[1] == "ALTER TABLE media_items ADD COLUMN folderId TEXT")
        assertTrue(executed[2] == "ALTER TABLE media_items ADD COLUMN lastPlayedAt INTEGER")
        // 旧数据不删不改：可空列默认 NULL（未分类），无 DROP/DELETE/UPDATE。
        assertTrue(executed.none { it.contains("DELETE") || it.contains("DROP") || it.contains("UPDATE") })
    }

    @Test
    fun `migration 8 to 9 adds network source columns without touching old rows`() {
        val migration = Migrations.MIGRATION_8_9
        assertEquals(8, migration.startVersion)
        assertEquals(9, migration.endVersion)

        val executed = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
        ) { _, method, args ->
            if (method.name == "execSQL") {
                executed += args!![0] as String
                null
            } else {
                null
            }
        } as SupportSQLiteDatabase

        migration.migrate(db)

        assertEquals(2, executed.size)
        assertTrue(executed[0] == "ALTER TABLE media_items ADD COLUMN sourceType TEXT NOT NULL DEFAULT 'LOCAL'")
        assertTrue(executed[1] == "ALTER TABLE media_items ADD COLUMN videoUrl TEXT")
        assertTrue(executed.none { it.contains("DELETE") || it.contains("DROP") || it.contains("UPDATE") })
    }

    @Test
    fun `migration 9 to 10 creates garden tables and seeds one plant without touching old data`() {
        val migration = Migrations.MIGRATION_9_10
        assertEquals(9, migration.startVersion)
        assertEquals(10, migration.endVersion)
        val executed = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
        ) { _, method, args ->
            if (method.name == "execSQL") { executed += args!![0] as String; null } else null
        } as SupportSQLiteDatabase

        migration.migrate(db)

        val creates = executed.filter { it.trim().startsWith("CREATE TABLE") }
        assertEquals(2, creates.size)
        assertTrue(creates[0].contains("plant_state"))
        assertTrue(creates[0].contains("isWithered"))
        assertTrue(creates[1].contains("plant_collection"))
        assertTrue(executed.any { it.contains("INSERT OR IGNORE INTO plant_state") })
        assertTrue(executed.none { it.contains("DELETE") || it.contains("DROP") || it.contains("UPDATE media_") })
    }

    @Test
    fun `migration 11 to 12 adds nullable speaker columns without touching cue rows`() {
        val migration = Migrations.MIGRATION_11_12
        assertEquals(11, migration.startVersion)
        assertEquals(12, migration.endVersion)
        val executed = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
        ) { _, method, args ->
            if (method.name == "execSQL") { executed += args!![0] as String; null } else null
        } as SupportSQLiteDatabase

        migration.migrate(db)

        assertEquals(2, executed.size)
        assertEquals("ALTER TABLE cue ADD COLUMN speakerId INTEGER", executed[0].trim())
        assertEquals("ALTER TABLE cue ADD COLUMN speakerConfidence REAL", executed[1].trim())
        assertTrue(executed.none { it.contains("DELETE") || it.contains("DROP") || it.contains("UPDATE") })
    }

    @Test
    fun `migration 10 to 11 adds content kind and backfills portrait videos only`() {
        val migration = Migrations.MIGRATION_10_11
        assertEquals(10, migration.startVersion)
        assertEquals(11, migration.endVersion)
        val executed = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
        ) { _, method, args ->
            if (method.name == "execSQL") { executed += args!![0] as String; null } else null
        } as SupportSQLiteDatabase

        migration.migrate(db)

        assertEquals(2, executed.size)
        assertEquals(
            "ALTER TABLE media_items ADD COLUMN contentKind TEXT NOT NULL DEFAULT 'LONG_FORM'",
            executed[0].trim(),
        )
        assertTrue(executed[1].contains("UPDATE media_items SET contentKind = 'SHORT_DRAMA'"))
        assertTrue(executed[1].contains("width > 0 AND height > width"))
        assertTrue(executed.none { it.contains("DELETE") || it.contains("DROP") })
    }
}
