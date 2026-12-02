package ntu.ntth.grandsoniq.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Bản ghi bài hát đã tải xuống lưu trong bảng Room `downloaded_songs`.
 */
@Entity(tableName = "downloaded_songs")
data class DownloadedSongEntity(
    @PrimaryKey
    val songId: String,
    val title: String,
    val artistName: String,
    val localAudioPath: String,
    val localCoverPath: String,
    val fileSizeBytes: Long,
    val downloadedAt: Long
)
