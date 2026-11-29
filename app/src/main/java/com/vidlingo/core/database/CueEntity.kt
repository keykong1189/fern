package com.vidlingo.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cue",
    indices = [Index(name = "idx_cue_en", value = ["en"])],
)
data class CueEntity(
    @PrimaryKey val id: String,
    val mediaItemId: String,
    val startMs: Long,
    val endMs: Long,
    val zh: String,
    val en: String,
    val raw: String,
    /** 来源：SUBTITLE=外挂字幕；ASR=Whisper 本地转写。 */
    val source: String = "SUBTITLE",
)
