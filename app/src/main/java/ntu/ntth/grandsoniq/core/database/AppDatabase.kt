package ntu.ntth.grandsoniq.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import ntu.ntth.grandsoniq.core.database.dao.DownloadedSongDao
import ntu.ntth.grandsoniq.core.database.dao.LocalDeviceSongDao
import ntu.ntth.grandsoniq.core.database.dao.PlaybackCacheDao
import ntu.ntth.grandsoniq.core.database.dao.PlayerPreferencesDao
import ntu.ntth.grandsoniq.core.database.entity.DownloadedSongEntity
import ntu.ntth.grandsoniq.core.database.entity.LocalDeviceSongEntity
import ntu.ntth.grandsoniq.core.database.entity.PlaybackCacheEntity
import ntu.ntth.grandsoniq.core.database.entity.PlayerPreferencesEntity

/**
 * Cơ sở dữ liệu cục bộ (Room) cho thư viện offline, nhạc thiết bị và cache trình phát.
 */
@Database(
    entities = [
        DownloadedSongEntity::class,
        LocalDeviceSongEntity::class,
        PlaybackCacheEntity::class,
        PlayerPreferencesEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun downloadedSongDao(): DownloadedSongDao
    abstract fun localDeviceSongDao(): LocalDeviceSongDao
    abstract fun playbackCacheDao(): PlaybackCacheDao
    abstract fun playerPreferencesDao(): PlayerPreferencesDao

    companion object {
        const val DATABASE_NAME = "grandsoniq_local.db"
    }
}
