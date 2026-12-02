package ntu.ntth.grandsoniq.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Bản ghi bài hát quét từ bộ nhớ thiết bị trong bảng Room `local_device_songs`.
 */
@Entity(tableName = "local_device_songs")
data class LocalDeviceSongEntity(
    @PrimaryKey
    val localId: String,
    val title: String,
    val artistName: String,
    val filePath: String,
    val durationMs: Long,
    val scannedAt: Long
)
