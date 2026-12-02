package ntu.ntth.grandsoniq.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import ntu.ntth.grandsoniq.core.database.entity.DownloadedSongEntity

/**
 * DAO truy vấn bảng cục bộ `downloaded_songs` (nhạc đã tải offline).
 */
@Dao
interface DownloadedSongDao {

    @Query("SELECT * FROM downloaded_songs ORDER BY downloadedAt DESC")
    fun observeAll(): Flow<List<DownloadedSongEntity>>

    @Query("SELECT * FROM downloaded_songs WHERE songId = :songId LIMIT 1")
    fun observeById(songId: String): Flow<DownloadedSongEntity?>

    @Query("SELECT songId FROM downloaded_songs")
    fun observeDownloadedSongIds(): Flow<List<String>>

    @Query("SELECT COALESCE(SUM(fileSizeBytes), 0) FROM downloaded_songs")
    fun observeTotalSizeBytes(): Flow<Long>

    @Query("SELECT * FROM downloaded_songs WHERE songId = :songId LIMIT 1")
    suspend fun getById(songId: String): DownloadedSongEntity?

    @Query("SELECT * FROM downloaded_songs")
    suspend fun getAll(): List<DownloadedSongEntity>

    @Upsert
    suspend fun upsert(item: DownloadedSongEntity)

    @Query("DELETE FROM downloaded_songs WHERE songId = :songId")
    suspend fun deleteById(songId: String)

    @Query("DELETE FROM downloaded_songs")
    suspend fun deleteAll()
}
