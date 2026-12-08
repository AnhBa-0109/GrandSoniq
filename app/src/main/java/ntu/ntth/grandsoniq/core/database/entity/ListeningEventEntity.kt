package ntu.ntth.grandsoniq.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Nhật ký phiên nghe nhạc thực tế lưu cục bộ (Room `listening_events`)
 * phục vụ thống kê Music DNA theo tuần và cá nhân hóa gợi ý Trang chủ.
 */
@Entity(
    tableName = "listening_events",
    indices = [Index(value = ["userId", "playedAt"])]
)
data class ListeningEventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val userId: String,
    val songId: String,
    val songTitle: String,
    val artistId: String,
    val artistIdsCsv: String,
    val artistName: String,
    val albumId: String,
    val genre: String,
    val coverUrl: String,
    val durationMs: Long,
    val listenedMs: Long,
    val playedAt: Long
)
