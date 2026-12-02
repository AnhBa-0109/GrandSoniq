package ntu.ntth.grandsoniq.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import ntu.ntth.grandsoniq.core.database.entity.CachedFeedEntity

/**
 * DAO lưu và đọc snapshot cache của Trang chủ / Khám phá theo `sectionKey`.
 */
@Dao
interface CachedFeedDao {

    @Query("SELECT * FROM cached_feed WHERE sectionKey = :sectionKey LIMIT 1")
    fun observeByKey(sectionKey: String): Flow<CachedFeedEntity?>

    @Query("SELECT * FROM cached_feed WHERE sectionKey = :sectionKey LIMIT 1")
    suspend fun getByKey(sectionKey: String): CachedFeedEntity?

    @Upsert
    suspend fun upsert(item: CachedFeedEntity)

    @Query("DELETE FROM cached_feed")
    suspend fun clearAll()
}
