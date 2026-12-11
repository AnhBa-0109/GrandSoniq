package ntu.ntth.grandsoniq.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import ntu.ntth.grandsoniq.core.database.dao.CachedFeedDao
import ntu.ntth.grandsoniq.core.database.dao.DownloadedSongDao
import ntu.ntth.grandsoniq.core.database.dao.ListeningEventDao
import ntu.ntth.grandsoniq.core.database.dao.LocalDeviceSongDao
import ntu.ntth.grandsoniq.core.database.dao.PlaybackCacheDao
import ntu.ntth.grandsoniq.core.database.dao.PlayerPreferencesDao
import ntu.ntth.grandsoniq.core.database.dao.RecognitionHistoryDao
import ntu.ntth.grandsoniq.core.database.entity.CachedFeedEntity
import ntu.ntth.grandsoniq.core.database.entity.DownloadedSongEntity
import ntu.ntth.grandsoniq.core.database.entity.ListeningEventEntity
import ntu.ntth.grandsoniq.core.database.entity.LocalDeviceSongEntity
import ntu.ntth.grandsoniq.core.database.entity.PlaybackCacheEntity
import ntu.ntth.grandsoniq.core.database.entity.PlayerPreferencesEntity
import ntu.ntth.grandsoniq.core.database.entity.RecognitionHistoryEntity

/**
 * Cơ sở dữ liệu cục bộ (Room) cho thư viện offline, nhạc thiết bị, cache trình phát và cache danh mục.
 */
@Database(
    entities = [
        DownloadedSongEntity::class,
        LocalDeviceSongEntity::class,
        PlaybackCacheEntity::class,
        PlayerPreferencesEntity::class,
        CachedFeedEntity::class,
        RecognitionHistoryEntity::class,
        ListeningEventEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun downloadedSongDao(): DownloadedSongDao
    abstract fun localDeviceSongDao(): LocalDeviceSongDao
    abstract fun playbackCacheDao(): PlaybackCacheDao
    abstract fun playerPreferencesDao(): PlayerPreferencesDao
    abstract fun cachedFeedDao(): CachedFeedDao
    abstract fun recognitionHistoryDao(): RecognitionHistoryDao
    abstract fun listeningEventDao(): ListeningEventDao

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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `player_preferences` ADD COLUMN `autoplayEnabled` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `player_preferences` ADD COLUMN `gaplessEnabled` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `player_preferences` ADD COLUMN `replayGainEnabled` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `player_preferences` ADD COLUMN `equalizerEnabled` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `recognition_history` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`songId` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`artistName` TEXT NOT NULL, " +
                        "`coverUrl` TEXT NOT NULL, " +
                        "`audioUrl` TEXT NOT NULL, " +
                        "`matchSource` TEXT NOT NULL, " +
                        "`confidence` REAL NOT NULL, " +
                        "`recognizedAt` INTEGER NOT NULL)"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `listening_events` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`userId` TEXT NOT NULL, " +
                        "`songId` TEXT NOT NULL, " +
                        "`songTitle` TEXT NOT NULL, " +
                        "`artistId` TEXT NOT NULL, " +
                        "`artistIdsCsv` TEXT NOT NULL, " +
                        "`artistName` TEXT NOT NULL, " +
                        "`albumId` TEXT NOT NULL, " +
                        "`genre` TEXT NOT NULL, " +
                        "`coverUrl` TEXT NOT NULL, " +
                        "`durationMs` INTEGER NOT NULL, " +
                        "`listenedMs` INTEGER NOT NULL, " +
                        "`playedAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_listening_events_userId_playedAt` " +
                        "ON `listening_events` (`userId`, `playedAt`)"
                )
            }
        }
    }
}
