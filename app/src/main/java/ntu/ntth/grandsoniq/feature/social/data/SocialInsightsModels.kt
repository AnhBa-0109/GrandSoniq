package ntu.ntth.grandsoniq.feature.social.data

internal data class WeeklyMusicDna(
    val weekKey: String,
    val totalValidPlays: Int = 0,
    val totalListeningMinutes: Int = 0,
    val topArtists: List<String> = emptyList(),
    val topGenres: List<String> = emptyList(),
    val peakHourLabel: String = "21:00 - 23:00",
    val friendCompatibilityPercent: Int = 0,
    val genreShares: List<Pair<String, Int>> = emptyList()
)

internal data class WordTimestamp(
    val word: String,
    val startMs: Long,
    val endMs: Long
)

internal data class LyricLine(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val words: List<WordTimestamp> = emptyList()
) {
    val hasWordSync: Boolean get() = words.isNotEmpty()
}
