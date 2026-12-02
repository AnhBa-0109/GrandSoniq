package ntu.ntth.grandsoniq.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import ntu.ntth.grandsoniq.core.database.entity.PlaybackCacheEntity

/**
 * DAO truy vấn bảng cục bộ `playback_cache` (khôi phục bài nghe dở, queue cho Widget/Android Auto).
 */
@Dao
interface PlaybackCacheDao {

    @Query("SELECT * FROM playback_cache WHERE id = ${PlaybackCacheEntity.SINGLETON_ROW_ID} LIMIT 1")
    fun observeCache(): Flow<PlaybackCacheEntity?>

    @Query("SELECT * FROM playback_cache WHERE id = ${PlaybackCacheEntity.SINGLETON_ROW_ID} LIMIT 1")
    suspend fun getCache(): PlaybackCacheEntity?

    @Upsert
    suspend fun saveCache(cache: PlaybackCacheEntity)

    @Query(
        "UPDATE playback_cache SET lastPositionMs = :positionMs, updatedAt = :updatedAt " +
            "WHERE id = ${PlaybackCacheEntity.SINGLETON_ROW_ID}"
    )
    suspend fun updatePosition(positionMs: Long, updatedAt: Long)

    @Query("DELETE FROM playback_cache")
    suspend fun clear()
}
