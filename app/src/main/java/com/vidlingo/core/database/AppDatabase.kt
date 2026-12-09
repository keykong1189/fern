package com.vidlingo.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/** 版本 12：cue 加 speakerId / speakerConfidence（Diarization 标签）；旧数据不丢。 */
@Database(
    entities = [
        MediaItem::class,
        Folder::class,
        SentenceAnalysis::class,
        CueEntity::class,
        ReviewCard::class,
        ListeningBlindSpot::class,
        WordEntry::class,
        DensityBucket::class,
        HardCue::class,
        PlantState::class,
        PlantCollection::class,
    ],
    version = 12,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao

    abstract fun folderDao(): FolderDao

    abstract fun analysisDao(): AnalysisDao

    abstract fun cueDao(): CueDao

    abstract fun reviewCardDao(): ReviewCardDao

    abstract fun listeningBlindSpotDao(): ListeningBlindSpotDao

    abstract fun wordEntryDao(): WordEntryDao

    abstract fun densityBucketDao(): DensityBucketDao

    abstract fun hardCueDao(): HardCueDao

    abstract fun plantDao(): PlantDao

    companion object {
        const val DATABASE_NAME = "vidlingo.db"
    }
}
