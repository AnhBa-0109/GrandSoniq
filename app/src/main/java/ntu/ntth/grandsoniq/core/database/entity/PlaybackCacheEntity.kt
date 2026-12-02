package ntu.ntth.grandsoniq.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Bản ghi đơn dòng lưu phiên phát gần nhất và hàng đợi trong bảng Room `playback_cache`.
 */
@Entity(tableName = "playback_cache")
data class PlaybackCacheEntity(
    @PrimaryKey
    val id: Int = SINGLETON_ROW_ID,
    val lastSongId: String,
    val lastPositionMs: Long,
    val queueJson: String,
    val updatedAt: Long
) {
    companion object {
        const val SINGLETON_ROW_ID = 0
    }
}
