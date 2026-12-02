package ntu.ntth.grandsoniq.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import ntu.ntth.grandsoniq.core.database.entity.LocalDeviceSongEntity

/**
 * DAO truy vấn bảng cục bộ `local_device_songs` (nhạc quét từ bộ nhớ thiết bị).
 */
@Dao
interface LocalDeviceSongDao {

    @Query("SELECT * FROM local_device_songs ORDER BY title ASC")
    fun observeAll(): Flow<List<LocalDeviceSongEntity>>

    @Query("SELECT * FROM local_device_songs ORDER BY title ASC")
    suspend fun getAll(): List<LocalDeviceSongEntity>

    @Upsert
    suspend fun upsertAll(items: List<LocalDeviceSongEntity>)

    @Query("DELETE FROM local_device_songs")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(items: List<LocalDeviceSongEntity>) {
        clearAll()
        if (items.isNotEmpty()) {
            upsertAll(items)
        }
    }
}
