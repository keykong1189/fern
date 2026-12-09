package com.vidlingo.core.di

import android.content.Context
import androidx.room.Room
import com.vidlingo.core.database.AnalysisDao
import com.vidlingo.core.database.AppDatabase
import com.vidlingo.core.database.CueDao
import com.vidlingo.core.database.DensityBucketDao
import com.vidlingo.core.database.FolderDao
import com.vidlingo.core.database.HardCueDao
import com.vidlingo.core.database.ListeningBlindSpotDao
import com.vidlingo.core.database.MediaDao
import com.vidlingo.core.database.Migrations
import com.vidlingo.core.database.PlantDao
import com.vidlingo.core.database.ReviewCardDao
import com.vidlingo.core.database.WordEntryDao
import com.vidlingo.core.media.AudioExtractor
import com.vidlingo.core.media.BatchFrameExtractor
import com.vidlingo.core.media.FrameExtractor
import com.vidlingo.core.media.MediaCodecAudioExtractor
import com.vidlingo.core.media.MediaCodecSequentialFrameExtractor
import com.vidlingo.core.media.MediaMetadataFrameExtractor
import com.vidlingo.core.dispatchers.DefaultDispatcherProvider
import com.vidlingo.core.dispatchers.DispatcherProvider
import com.vidlingo.feature.hardsubtitle.MlKitOcrEngine
import com.vidlingo.feature.hardsubtitle.OcrEngine
import com.vidlingo.core.srs.Fsrs
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            AppDatabase.DATABASE_NAME,
        )
            // 迁移链不可跳级：1→2→3→4→5→6→7→8→9→10→11→12（说话人标签），禁止清库。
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

    @Provides
    @Singleton
    fun provideAnalysisDao(database: AppDatabase): AnalysisDao = database.analysisDao()

    @Provides
    @Singleton
    fun provideMediaDao(database: AppDatabase): MediaDao = database.mediaDao()

    @Provides
    @Singleton
    fun provideFolderDao(database: AppDatabase): FolderDao = database.folderDao()

    @Provides
    @Singleton
    fun provideCueDao(database: AppDatabase): CueDao = database.cueDao()

    @Provides
    @Singleton
    fun provideReviewCardDao(database: AppDatabase): ReviewCardDao = database.reviewCardDao()

    @Provides
    @Singleton
    fun provideListeningBlindSpotDao(database: AppDatabase): ListeningBlindSpotDao =
        database.listeningBlindSpotDao()

    @Provides
    @Singleton
    fun provideWordEntryDao(database: AppDatabase): WordEntryDao = database.wordEntryDao()

    @Provides
    @Singleton
    fun provideDensityBucketDao(database: AppDatabase): DensityBucketDao = database.densityBucketDao()

    @Provides
    @Singleton
    fun providePlantDao(database: AppDatabase): PlantDao = database.plantDao()

    @Provides
    @Singleton
    fun provideFrameExtractor(impl: MediaMetadataFrameExtractor): FrameExtractor = impl

    @Provides
    @Singleton
    fun provideBatchFrameExtractor(impl: MediaCodecSequentialFrameExtractor): BatchFrameExtractor = impl

    @Provides
    @Singleton
    fun provideAudioExtractor(impl: MediaCodecAudioExtractor): AudioExtractor = impl

    @Provides
    @Singleton
    fun provideHardCueDao(database: AppDatabase): HardCueDao = database.hardCueDao()

    @Provides
    @Singleton
    fun provideOcrEngine(impl: MlKitOcrEngine): OcrEngine = impl

    @Provides
    @Singleton
    fun provideDispatcherProvider(): DispatcherProvider = DefaultDispatcherProvider()

    /** 未来用真实数据重训权重后，只需在此替换 Fsrs(FsrsWeights.trained(...))。 */
    @Provides
    @Singleton
    fun provideFsrs(): Fsrs = Fsrs()
}
