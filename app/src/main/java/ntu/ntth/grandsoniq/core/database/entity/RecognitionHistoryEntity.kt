package ntu.ntth.grandsoniq.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Lưu lịch sử nhận diện bài hát xung quanh (`recognition_history`).
 */
@Entity(tableName = "recognition_history", indices = [androidx.room.Index("userId", "recognizedAt")])
data class RecognitionHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val songId: String,
    val title: String,
    val artistName: String,
    val coverUrl: String,
    val audioUrl: String,
    val matchSource: String,
    val confidence: Float,
    val recognizedAt: Long,
    val userId: String = ""
)
