package ntu.ntth.grandsoniq.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import ntu.ntth.grandsoniq.core.database.entity.PlayerPreferencesEntity

/**
 * DAO truy vấn bảng cục bộ `player_preferences` (Equalizer, crossfade, hẹn giờ tắt, lặp/ngẫu nhiên).
 */
@Dao
interface PlayerPreferencesDao {

    @Query("SELECT * FROM player_preferences WHERE id = ${PlayerPreferencesEntity.SINGLETON_ROW_ID} LIMIT 1")
    fun observePreferences(): Flow<PlayerPreferencesEntity?>

    @Query("SELECT * FROM player_preferences WHERE id = ${PlayerPreferencesEntity.SINGLETON_ROW_ID} LIMIT 1")
    suspend fun getPreferences(): PlayerPreferencesEntity?

    @Upsert
    suspend fun savePreferences(prefs: PlayerPreferencesEntity)

    @Query(
        "UPDATE player_preferences SET repeatMode = :repeatMode, isShuffle = :isShuffle " +
            "WHERE id = ${PlayerPreferencesEntity.SINGLETON_ROW_ID}"
    )
    suspend fun updatePlaybackModes(repeatMode: String, isShuffle: Boolean)
}
