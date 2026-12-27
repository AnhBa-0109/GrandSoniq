package ntu.ntth.grandsoniq.core.database.entity

import androidx.room.Entity
import androidx.room.Index

/**
 * Bản ghi bài hát đã tải xuống lưu trong bảng Room `downloaded_songs`.
 */
@Entity(tableName = "downloaded_songs", primaryKeys = ["songId", "version"])
data class DownloadedSongEntity(
    val songId: String,
    val title: String,
    val artistName: String,
    val localAudioPath: String,
    val localCoverPath: String,
    val fileSizeBytes: Long,
    val downloadedAt: Long,
    val version: String,
    val keyId: String,
    val audioBytes: Long
)

@Entity(
    tableName = "download_owners",
    primaryKeys = ["userId", "songId"],
    indices = [Index("songId", "version")]
)
data class DownloadOwner(
    val userId: String,
    val songId: String,
    val version: String,
    val savedAt: Long
)
