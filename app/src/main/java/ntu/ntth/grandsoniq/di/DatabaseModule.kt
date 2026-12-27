package ntu.ntth.grandsoniq.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import ntu.ntth.grandsoniq.core.database.AppDatabase
import ntu.ntth.grandsoniq.core.database.dao.CachedFeedDao
import ntu.ntth.grandsoniq.core.database.dao.DownloadedSongDao
import ntu.ntth.grandsoniq.core.database.dao.ListeningEventDao
import ntu.ntth.grandsoniq.core.database.dao.LocalDeviceSongDao
import ntu.ntth.grandsoniq.core.database.dao.PlaybackCacheDao
import ntu.ntth.grandsoniq.core.database.dao.PlayerPreferencesDao
import ntu.ntth.grandsoniq.core.database.dao.RecognitionHistoryDao
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context
    ): AppDatabase = Room.databaseBuilder(
        context,
        AppDatabase::class.java,
        AppDatabase.DATABASE_NAME
    )
        .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5)
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()

    @Provides
    fun provideDownloadedSongDao(database: AppDatabase): DownloadedSongDao =
        database.downloadedSongDao()

    @Provides
    fun provideLocalDeviceSongDao(database: AppDatabase): LocalDeviceSongDao =
        database.localDeviceSongDao()

    @Provides
    fun providePlaybackCacheDao(database: AppDatabase): PlaybackCacheDao =
        database.playbackCacheDao()

    @Provides
    fun providePlayerPreferencesDao(database: AppDatabase): PlayerPreferencesDao =
        database.playerPreferencesDao()

    @Provides
    fun provideCachedFeedDao(database: AppDatabase): CachedFeedDao =
        database.cachedFeedDao()

    @Provides
    fun provideRecognitionHistoryDao(database: AppDatabase): RecognitionHistoryDao =
        database.recognitionHistoryDao()

    @Provides
    fun provideListeningEventDao(database: AppDatabase): ListeningEventDao =
        database.listeningEventDao()
}
