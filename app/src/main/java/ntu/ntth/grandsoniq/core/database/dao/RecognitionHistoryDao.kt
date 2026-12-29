package ntu.ntth.grandsoniq.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import ntu.ntth.grandsoniq.core.database.entity.RecognitionHistoryEntity

/**
 * DAO quản lý lịch sử nhận diện bài hát trong Room.
 */
@Dao
interface RecognitionHistoryDao {

    @Query("SELECT * FROM recognition_history WHERE userId = :uid ORDER BY recognizedAt DESC LIMIT :limit")
    fun observeRecent(uid: String, limit: Int = 50): Flow<List<RecognitionHistoryEntity>>

    @Query("SELECT * FROM recognition_history WHERE userId = :uid ORDER BY recognizedAt DESC LIMIT :limit")
    suspend fun getRecent(uid: String, limit: Int = 50): List<RecognitionHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: RecognitionHistoryEntity): Long

    @Query("DELETE FROM recognition_history WHERE userId = :uid AND id = :id")
    suspend fun deleteById(uid: String, id: Long)

    @Query("DELETE FROM recognition_history WHERE userId = :uid")
    suspend fun clearAll(uid: String)
}
