package ntu.ntth.grandsoniq.feature.offline.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.model.AudioUrls
import ntu.ntth.grandsoniq.core.model.DownloadedSong
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.network.NetworkMonitor
import ntu.ntth.grandsoniq.core.network.NetworkStatus
import ntu.ntth.grandsoniq.feature.offline.data.OfflineRepository
import ntu.ntth.grandsoniq.feature.offline.data.StorageManager
import ntu.ntth.grandsoniq.feature.player.service.PlaybackController
import ntu.ntth.grandsoniq.feature.settings.data.SettingsRepository
import java.io.File
import javax.inject.Inject

/**
 * ViewModel điều phối tải nhạc offline, cài đặt tải qua Wi-Fi và quản lý dung lượng.
 */
@HiltViewModel
class OfflineViewModel @Inject constructor(
    private val offlineRepository: OfflineRepository,
    private val settingsRepository: SettingsRepository,
    private val storageManager: StorageManager,
    private val networkMonitor: NetworkMonitor,
    private val playbackController: PlaybackController
) : ViewModel() {

    private val showQualityDialog = MutableStateFlow(false)
    private val showClearAllDialog = MutableStateFlow(false)

    private val _events = MutableSharedFlow<OfflineUiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<OfflineUiEvent> = _events.asSharedFlow()

    private val storageAndSettingsFlow = combine(
        offlineRepository.observeTotalSizeBytes(),
        settingsRepository.wifiOnlyDownload,
        settingsRepository.audioQuality,
        networkMonitor.status
    ) { usedBytes, wifiOnly, quality, netStatus ->
        StoragePrefsBundle(usedBytes, wifiOnly, quality, netStatus)
    }

    private val dialogAndPlaybackFlow = combine(
        showQualityDialog,
        showClearAllDialog,
        playbackController.snapshot
    ) { qualityDialog, clearDialog, snapshot ->
        Triple(qualityDialog, clearDialog, snapshot.currentSong?.id)
    }

    val uiState: StateFlow<OfflineUiState> = combine(
        offlineRepository.observeDownloadedSongs(),
        offlineRepository.downloadingSongIds,
        storageAndSettingsFlow,
        dialogAndPlaybackFlow
    ) { songs, downloadingIds, storagePrefs, dialogAndPlaying ->
        OfflineUiState(
            downloadedSongs = songs,
            downloadingSongIds = downloadingIds,
            usedBytes = storagePrefs.usedBytes,
            freeDeviceBytes = storageManager.availableDeviceBytes(),
            totalDeviceBytes = storageManager.totalDeviceBytes(),
            wifiOnlyDownload = storagePrefs.wifiOnly,
            audioQuality = storagePrefs.quality,
            isOnline = storagePrefs.networkStatus.isOnline,
            isWifiConnected = storagePrefs.networkStatus.isWifi,
            currentPlayingSongId = dialogAndPlaying.third,
            showQualityDialog = dialogAndPlaying.first,
            showClearAllDialog = dialogAndPlaying.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = OfflineUiState(
            freeDeviceBytes = storageManager.availableDeviceBytes(),
            totalDeviceBytes = storageManager.totalDeviceBytes()
        )
    )

    fun toggleWifiOnly(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setWifiOnlyDownload(enabled)
        }
    }

    fun selectAudioQuality(quality: AudioQuality) {
        viewModelScope.launch {
            settingsRepository.setAudioQuality(quality)
            showQualityDialog.value = false
        }
    }

    fun setQualityDialogVisible(visible: Boolean) {
        showQualityDialog.value = visible
    }

    fun setClearAllDialogVisible(visible: Boolean) {
        showClearAllDialog.value = visible
    }

    fun playDownloadedSong(target: DownloadedSong) {
        val currentList = uiState.value.downloadedSongs
        val queue = currentList.map { it.toOfflinePlayableSong() }
        val targetSong = target.toOfflinePlayableSong()
        playbackController.playSong(
            song = targetSong,
            queue = queue.ifEmpty { listOf(targetSong) },
            sourceTitle = "Đã tải xuống"
        )
    }

    fun deleteDownloadedSong(item: DownloadedSong) {
        viewModelScope.launch {
            offlineRepository.deleteDownloadedSong(item.songId)
            _events.tryEmit(OfflineUiEvent.ShowMessage("Đã xóa \"${item.title}\" khỏi bộ nhớ máy"))
        }
    }

    fun clearAllDownloads() {
        viewModelScope.launch {
            offlineRepository.clearAllDownloads()
            showClearAllDialog.value = false
            _events.tryEmit(OfflineUiEvent.ShowMessage("Đã xóa toàn bộ nhạc đã tải xuống"))
        }
    }

    private data class StoragePrefsBundle(
        val usedBytes: Long,
        val wifiOnly: Boolean,
        val quality: AudioQuality,
        val networkStatus: NetworkStatus
    )
}

internal fun DownloadedSong.toOfflinePlayableSong(): Song {
    val audioUri = toOfflinePlayableUri(localAudioPath)
    val coverUri = toOfflinePlayableUri(localCoverPath)
    return Song(
        id = songId,
        title = title,
        artistName = artistName,
        audioUrl = audioUri,
        audioUrls = AudioUrls(normal = audioUri, high = audioUri, lossless = audioUri),
        coverUrl = coverUri
    )
}

internal fun toOfflinePlayableUri(rawPath: String): String {
    val trimmed = rawPath.trim()
    if (trimmed.isEmpty()) return ""
    return if (trimmed.contains("://")) trimmed else File(trimmed).toURI().toString()
}
