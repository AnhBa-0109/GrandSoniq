package ntu.ntth.grandsoniq.feature.offline.viewmodel

import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.model.DownloadedSong
import ntu.ntth.grandsoniq.core.auth.OfflinePlaybackAccess

/**
 * StateFlow UiState cho màn hình Quản lý tải xuống / Offline & Quản lý dung lượng.
 */
data class OfflineUiState(
    val downloadedSongs: List<DownloadedSong> = emptyList(),
    val downloadingSongIds: Set<String> = emptySet(),
    val usedBytes: Long = 0L,
    val freeDeviceBytes: Long = 0L,
    val totalDeviceBytes: Long = 0L,
    val wifiOnlyDownload: Boolean = true,
    val audioQuality: AudioQuality = AudioQuality.HIGH,
    val isOnline: Boolean = true,
    val isWifiConnected: Boolean = false,
    val currentPlayingSongId: String? = null,
    val isPlaybackActive: Boolean = false,
    val showQualityDialog: Boolean = false,
    val showClearAllDialog: Boolean = false,
    val offlinePlaybackAccess: OfflinePlaybackAccess? = null
)

sealed interface OfflineUiEvent {
    data class ShowMessage(val message: String) : OfflineUiEvent
}
