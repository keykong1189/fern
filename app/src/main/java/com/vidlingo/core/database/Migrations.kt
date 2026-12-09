package com.vidlingo.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.vidlingo.core.srs.LegacySm2Card
import com.vidlingo.core.srs.Sm2ToFsrs

/** 迁移集合。2 听写；3 FSRS；4 词频/难度桶；5 生词本跳转/盲区回放；6 硬字幕 OCR 结果。 */
object Migrations {
    const val CREATE_LISTENING_BLIND_SPOTS = """
        CREATE TABLE IF NOT EXISTS listening_blind_spots (
            id TEXT NOT NULL PRIMARY KEY,
            confusionType TEXT NOT NULL,
            wrong TEXT NOT NULL,
            correct TEXT NOT NULL,
            count INTEGER NOT NULL,
            lastAt INTEGER NOT NULL
        )
    """

    /** 1→2：听写来源字段 + 听力盲点聚合表（模块 6，已交付）。 */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE review_cards ADD COLUMN source TEXT NOT NULL DEFAULT ''")
            db.execSQL(CREATE_LISTENING_BLIND_SPOTS)
        }
    }

    /**
     * 2→3：SM-2 → FSRS-4.5。
     *
     * 前置校验：版本 2 已含 listening_blind_spots（见 MIGRATION_1_2），本迁移不触碰该表。
     * 只做两件事：
     *   1) review_cards 增加 4 个 FSRS 列（stability/difficulty/reps/lastReviewAt）；
     *   2) 逐卡按 Sm2ToFsrs 推导映射回填，dueAt/lapses/state 原值不动。
     * 严禁清库重建；SM-2 旧列保留为历史快照。
     */
    const val CREATE_WORD_ENTRIES = """
        CREATE TABLE IF NOT EXISTS word_entry (
            word TEXT NOT NULL,
            mediaItemId TEXT NOT NULL,
            count INTEGER NOT NULL,
            tokenizerVersion INTEGER NOT NULL,
            firstStartMs INTEGER NOT NULL,
            PRIMARY KEY (word, mediaItemId)
        )
    """

    const val CREATE_DENSITY_BUCKETS = """
        CREATE TABLE IF NOT EXISTS density_bucket (
            mediaItemId TEXT NOT NULL,
            bucketIndex INTEGER NOT NULL,
            difficultyScore REAL NOT NULL,
            wordCount INTEGER NOT NULL,
            newWordCount INTEGER NOT NULL,
            tokenizerVersion INTEGER NOT NULL,
            PRIMARY KEY (mediaItemId, bucketIndex)
        )
    """

    /** 3→4：新增跨集词频表与难度桶表，两张新表初始为空；旧表一行不动。 */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(CREATE_WORD_ENTRIES)
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_word_entry_word ON word_entry (word)")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_word_entry_media ON word_entry (mediaItemId)")
            db.execSQL(CREATE_DENSITY_BUCKETS)
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_density_media ON density_bucket (mediaItemId)")
        }
    }

    /**
     * 4→5：模块 10。只加列，不建新表、不清数据。
     * - word_entry：补最后出现位置与进入生词本时间；旧行用 firstStartMs / media_items.importedAt 回填。
     * - listening_blind_spots：补最近一次错误所在视频、原句与片段边界；旧行保持空值，不可回放但不丢数据。
     */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE word_entry ADD COLUMN lastStartMs INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE word_entry ADD COLUMN touchedAt INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE word_entry SET lastStartMs = firstStartMs")
            db.execSQL(
                "UPDATE word_entry SET touchedAt = COALESCE(" +
                    "(SELECT importedAt FROM media_items WHERE media_items.id = word_entry.mediaItemId), 0)",
            )
            db.execSQL("ALTER TABLE listening_blind_spots ADD COLUMN mediaItemId TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE listening_blind_spots ADD COLUMN contextSentence TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE listening_blind_spots ADD COLUMN clipStartMs INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE listening_blind_spots ADD COLUMN clipEndMs INTEGER NOT NULL DEFAULT 0")
        }
    }

    /**
     * 5→6：模块 11 硬字幕 OCR 结果。
     * 改了什么：新建 hard_cue 表和两个查询索引。
     * 为什么：2fps OCR 结果需要按媒体/时间查询并在播放时定位遮挡区域；不复用 cue 表，避免污染外挂字幕数据。
     * 旧表一行不动，不清库。
     */
    const val CREATE_HARD_CUE = """
        CREATE TABLE IF NOT EXISTS hard_cue (
            id TEXT NOT NULL PRIMARY KEY,
            mediaItemId TEXT NOT NULL,
            startMs INTEGER NOT NULL,
            endMs INTEGER NOT NULL,
            text TEXT NOT NULL,
            bboxX REAL NOT NULL,
            bboxY REAL NOT NULL,
            bboxW REAL NOT NULL,
            bboxH REAL NOT NULL
        )
    """

    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(CREATE_HARD_CUE)
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_hard_cue_media ON hard_cue (mediaItemId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_hard_cue_media_time ON hard_cue (mediaItemId, startMs)")
        }
    }

    /**
     * 6→7：模块 12 ASR 字幕来源标记。
     * 改了什么：cue 表加 source 列，默认 SUBTITLE，旧外挂字幕保持原语义。
     * 为什么：ASR 生成的 Cue 需要标记为 ASR，便于区分/覆盖且不污染外挂字幕。
     */
    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE cue ADD COLUMN source TEXT NOT NULL DEFAULT 'SUBTITLE'")
        }
    }

    /**
     * 7→8：v1.5 视频分类 + 继续学习时间。
     * 改了什么：新建 folders 表；media_items 加 folderId（可空，NULL=未分类）与 lastPlayedAt（可空）。
     * 为什么：分类胶囊与「继续学习」主卡需要真实字段；旧视频不删不改，全部落为未分类、无播放时间。
     * 未做：没有 DROP/DELETE，旧行完整保留；迁移链不可跳级。
     */
    private const val CREATE_FOLDERS = """
        CREATE TABLE IF NOT EXISTS `folders` (
            `id` TEXT NOT NULL,
            `name` TEXT NOT NULL,
            `createdAt` INTEGER NOT NULL,
            PRIMARY KEY(`id`)
        )
    """

    val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(CREATE_FOLDERS)
            db.execSQL("ALTER TABLE media_items ADD COLUMN folderId TEXT")
            db.execSQL("ALTER TABLE media_items ADD COLUMN lastPlayedAt INTEGER")
        }
    }

    /**
     * 8→9：v1.6 网络直链。
     * 改了什么：media_items 加 sourceType（默认 LOCAL）与 videoUrl（可空）。
     * 为什么：同一张表同时承载本地 SAF 视频与公开 HTTP(S) 直链；旧视频仍是本地源，不删不改。
     */
    val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE media_items ADD COLUMN sourceType TEXT NOT NULL DEFAULT 'LOCAL'")
            db.execSQL("ALTER TABLE media_items ADD COLUMN videoUrl TEXT")
        }
    }

    /**
     * 9→10：v1.8 知识养花。
     * 改了什么：新建 plant_state（全局唯一盆栽 id=1，初始蕨芽）与 plant_collection（已开花图鉴）。
     * 为什么：学习数据（XP/复习/媒体）属于用户资产，必须原地保留；新增玩法只加表，不改旧表。
     */
    val MIGRATION_9_10 = object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS plant_state (
                    id INTEGER NOT NULL,
                    currentLevel INTEGER NOT NULL,
                    currentXp INTEGER NOT NULL,
                    waterDrops INTEGER NOT NULL,
                    plantType TEXT NOT NULL,
                    lastWateredAt INTEGER NOT NULL,
                    isWithered INTEGER NOT NULL,
                    dropsEarnedToday INTEGER NOT NULL,
                    dropDate TEXT,
                    PRIMARY KEY(id)
                )
                """.trimIndent(),
            )
            db.execSQL(
                "INSERT OR IGNORE INTO plant_state " +
                    "(id, currentLevel, currentXp, waterDrops, plantType, lastWateredAt, isWithered, dropsEarnedToday, dropDate) " +
                    "VALUES (1, 1, 0, 0, '蕨芽', ${System.currentTimeMillis()}, 0, 0, NULL)",
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS plant_collection (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    varietyName TEXT NOT NULL,
                    bloomedAt INTEGER NOT NULL
                )
                """.trimIndent(),
            )
        }
    }

    /**
     * 10→11：v2.0 播放页形态分流。
     * 改了什么：media_items 加 contentKind（默认 LONG_FORM），竖屏旧视频回填 SHORT_DRAMA。
     * 为什么：长视频/短剧各用一套布局；旧用户库按已有 width/height 自动归类，不需重新导入。
     * 未做：没有 DROP/DELETE；用户手动覆盖过的形态在迁移后仍可再改。
     */
    val MIGRATION_10_11 = object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE media_items ADD COLUMN contentKind TEXT NOT NULL DEFAULT 'LONG_FORM'")
            db.execSQL("UPDATE media_items SET contentKind = 'SHORT_DRAMA' WHERE width > 0 AND height > width")
        }
    }

    /**
     * 11→12：cue 增加说话人标签列。旧字幕保持 NULL（不贴标签），
     * 不做 UPDATE/DROP/DELETE，字幕文本与时间轴一行不动。
     */
    val MIGRATION_11_12 = object : Migration(11, 12) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE cue ADD COLUMN speakerId INTEGER")
            db.execSQL("ALTER TABLE cue ADD COLUMN speakerConfidence REAL")
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE review_cards ADD COLUMN stability REAL NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE review_cards ADD COLUMN difficulty REAL NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE review_cards ADD COLUMN reps INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE review_cards ADD COLUMN lastReviewAt INTEGER NOT NULL DEFAULT 0")

            val updates = mutableListOf<Array<Any>>()
            db.query(
                "SELECT id, easeFactor, interval, repetitions, dueAt, lapses, state FROM review_cards",
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val legacy = LegacySm2Card(
                        id = cursor.getString(0),
                        easeFactor = cursor.getFloat(1),
                        intervalDays = cursor.getInt(2),
                        repetitions = cursor.getInt(3),
                        dueAt = cursor.getLong(4),
                        lapses = cursor.getInt(5),
                        state = runCatching { CardState.valueOf(cursor.getString(6)) }
                            .getOrDefault(CardState.NEW),
                    )
                    val fsrs = Sm2ToFsrs.map(legacy)
                    updates += arrayOf(
                        fsrs.stability,
                        fsrs.difficulty,
                        fsrs.reps,
                        fsrs.lastReviewAt,
                        legacy.id,
                    )
                }
            }
            // 先读完再写，避免在同一 cursor 遍历期间更新表。
            updates.forEach { args ->
                db.execSQL(
                    "UPDATE review_cards SET stability = ?, difficulty = ?, reps = ?, lastReviewAt = ? WHERE id = ?",
                    args,
                )
            }
        }
    }
}
