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

    @Query("SELECT * FROM playback_cache WHERE userId = :uid LIMIT 1")
    fun observeCache(uid: String): Flow<PlaybackCacheEntity?>

    @Query("SELECT * FROM playback_cache WHERE userId = :uid LIMIT 1")
    suspend fun getCache(uid: String): PlaybackCacheEntity?

    @Upsert
    suspend fun saveCache(cache: PlaybackCacheEntity)

    @Query(
        "UPDATE playback_cache SET lastPositionMs = :positionMs, updatedAt = :updatedAt " +
            "WHERE userId = :uid"
    )
    suspend fun updatePosition(uid: String, positionMs: Long, updatedAt: Long)

    @Query("DELETE FROM playback_cache WHERE userId = :uid")
    suspend fun clear(uid: String)
}
