package com.vidlingo.core.database

import androidx.room.Entity
import androidx.room.Index

/**
 * 跨集词频：导入字幕时预计算（IO 线程），按 mediaId 先删后插。
 * [tokenizerVersion] 变更时按版本重算；SentenceAnalysis.words 只做释义来源。
 */
@Entity(
    tableName = "word_entry",
    primaryKeys = ["word", "mediaItemId"],
    indices = [
        Index(name = "idx_word_entry_word", value = ["word"]),
        Index(name = "idx_word_entry_media", value = ["mediaItemId"]),
    ],
)
data class WordEntry(
    val word: String,
    val mediaItemId: String,
    val count: Int,
    val tokenizerVersion: Int,
    /** 首次出现的那一句 startMs（旧字段，保留语义） */
    val firstStartMs: Long = 0L,
    /** 最后一次出现的 cue 起点；模块 10 生词详情跳转用 */
    val lastStartMs: Long = 0L,
    /** 该词进入生词本的时间戳；“最近添加”排序用 */
    val touchedAt: Long = 0L,
)
