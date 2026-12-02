package ntu.ntth.grandsoniq.feature.player.viewmodel

import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.audio.SleepTimerState
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.feature.media.data.LyricLine
import ntu.ntth.grandsoniq.feature.player.service.RepeatMode

/**
 * UI State tổng hợp cho Flow 4 (PlayerScreen, MiniPlayerBar, KaraokeLyricsView, Bottom Sheets).
 */
data class PlayerUiState(
    val currentSong: Song? = null,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isShuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val progress: Float = 0f,
    val sourceTitle: String = "",
    val audioQuality: AudioQuality = AudioQuality.HIGH,
    val isFavorite: Boolean = false,
    val favoriteSongIds: Set<String> = emptySet(),
    val downloadedSongIds: Set<String> = emptySet(),
    val downloadingSongIds: Set<String> = emptySet(),
    val isOnline: Boolean = true,
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val lyrics: List<LyricLine> = emptyList(),
    val hasSyncedLyrics: Boolean = false,
    val activeLyricIndex: Int = -1,
    val userPlaylists: List<Playlist> = emptyList(),
    val isLoadingPlaylists: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Sự kiện một lần từ [PlayerViewModel] (hiển thị Snackbar hoặc mở Intent chia sẻ hệ thống).
 */
sealed interface PlayerUiEvent {
    data class ShowMessage(val message: String) : PlayerUiEvent
    data class ShareSong(val shareText: String) : PlayerUiEvent
}
