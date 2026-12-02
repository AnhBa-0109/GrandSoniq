package ntu.ntth.grandsoniq.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Bản ghi cache JSON cho các section Trang chủ / Khám phá giúp hiển thị dữ liệu gần nhất khi offline.
 */
@Entity(tableName = "cached_feed")
data class CachedFeedEntity(
    @PrimaryKey
    val sectionKey: String,
    val payloadJson: String,
    val updatedAt: Long
)
