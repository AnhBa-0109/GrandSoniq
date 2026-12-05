package ntu.ntth.grandsoniq.core.audio

import ntu.ntth.grandsoniq.core.model.Song

/**
 * Các mức chất lượng âm thanh tương ứng với `songs.audioUrls` trên Firestore.
 */
enum class AudioQuality(
    val key: String,
    val label: String,
    val description: String
) {
    NORMAL("normal", "Thường", "128 kbps · Tiết kiệm dữ liệu"),
    HIGH("high", "Cao", "320 kbps · Cân bằng độ chi tiết"),
    LOSSLESS("lossless", "Lossless", "Chất lượng gốc phòng thu");

    companion object {
        fun fromKey(key: String?): AudioQuality =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: HIGH

        fun effectiveStreamQuality(preferred: AudioQuality, dataSaverEnabled: Boolean): AudioQuality =
            if (dataSaverEnabled) NORMAL else preferred
    }
}

/**
 * Chọn URL stream hợp lệ nhất từ [Song] theo mức [preferred], tự fallback nếu mức ưu tiên bị trống.
 */
fun Song.resolveAudioUrl(preferred: AudioQuality = AudioQuality.HIGH): String {
    val preferredUrl = when (preferred) {
        AudioQuality.NORMAL -> audioUrls.normal
        AudioQuality.HIGH -> audioUrls.high
        AudioQuality.LOSSLESS -> audioUrls.lossless
    }
    val candidates = listOf(
        preferredUrl,
        audioUrl,
        audioUrls.high,
        audioUrls.normal,
        audioUrls.lossless
    )
    return candidates.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
}

fun Song.availableAudioQualities(): List<AudioQuality> = buildList {
    if (audioUrls.normal.isNotBlank() || audioUrl.isNotBlank()) add(AudioQuality.NORMAL)
    if (audioUrls.high.isNotBlank() || audioUrl.isNotBlank()) add(AudioQuality.HIGH)
    if (audioUrls.lossless.isNotBlank()) add(AudioQuality.LOSSLESS)
    if (isEmpty()) add(AudioQuality.HIGH)
}
