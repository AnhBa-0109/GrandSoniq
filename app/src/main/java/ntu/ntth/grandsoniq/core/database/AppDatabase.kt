package ntu.ntth.grandsoniq.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import ntu.ntth.grandsoniq.core.database.dao.CachedFeedDao
import ntu.ntth.grandsoniq.core.database.dao.DownloadedSongDao
import ntu.ntth.grandsoniq.core.database.dao.LocalDeviceSongDao
import ntu.ntth.grandsoniq.core.database.dao.PlaybackCacheDao
import ntu.ntth.grandsoniq.core.database.dao.PlayerPreferencesDao
import ntu.ntth.grandsoniq.core.database.entity.CachedFeedEntity
import ntu.ntth.grandsoniq.core.database.entity.DownloadedSongEntity
import ntu.ntth.grandsoniq.core.database.entity.LocalDeviceSongEntity
import ntu.ntth.grandsoniq.core.database.entity.PlaybackCacheEntity
import ntu.ntth.grandsoniq.core.database.entity.PlayerPreferencesEntity

/**
 * Cơ sở dữ liệu cục bộ (Room) cho thư viện offline, nhạc thiết bị, cache trình phát và cache danh mục.
 */
@Database(
    entities = [
        DownloadedSongEntity::class,
        LocalDeviceSongEntity::class,
        PlaybackCacheEntity::class,
        PlayerPreferencesEntity::class,
        CachedFeedEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun downloadedSongDao(): DownloadedSongDao
    abstract fun localDeviceSongDao(): LocalDeviceSongDao
    abstract fun playbackCacheDao(): PlaybackCacheDao
    abstract fun playerPreferencesDao(): PlayerPreferencesDao
    abstract fun cachedFeedDao(): CachedFeedDao

    companion object {
        const val DATABASE_NAME = "grandsoniq_local.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cached_feed` (" +
                        "`sectionKey` TEXT NOT NULL, " +
                        "`payloadJson` TEXT NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`sectionKey`))"
                )
            }
        }
    }
}
