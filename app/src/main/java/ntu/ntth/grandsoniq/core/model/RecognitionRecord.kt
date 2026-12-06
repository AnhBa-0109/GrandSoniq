package ntu.ntth.grandsoniq.core.model

/**
 * Bản ghi lịch sử nhận diện bài hát cục bộ (`recognition_history`).
 */
data class RecognitionRecord(
    val id: Long = 0L,
    val songId: String = "",
    val title: String = "",
    val artistName: String = "",
    val coverUrl: String = "",
    val audioUrl: String = "",
    val matchSource: String = "audio_match",
    val confidence: Float = 1f,
    val recognizedAt: Long = System.currentTimeMillis()
)
