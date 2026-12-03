package ntu.ntth.grandsoniq.feature.settings.viewmodel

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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.auth.AppPermission
import ntu.ntth.grandsoniq.core.auth.PermissionCheckResult
import ntu.ntth.grandsoniq.feature.auth.data.AuthRepository
import ntu.ntth.grandsoniq.feature.offline.data.OfflineRepository
import ntu.ntth.grandsoniq.feature.player.service.PlaybackController
import ntu.ntth.grandsoniq.feature.settings.data.SettingsRepository
import javax.inject.Inject

/**
 * ViewModel quản lý cài đặt phát nhạc, tải offline, giao diện tối và bộ nhớ đệm phiên phát.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val offlineRepository: OfflineRepository,
    private val authRepository: AuthRepository,
    private val playbackController: PlaybackController,
    private val accessControlManager: AccessControlManager
) : ViewModel() {

    private val showQualityDialog = MutableStateFlow(false)
    private val showEqPresetDialog = MutableStateFlow(false)
    private val showClearCacheDialog = MutableStateFlow(false)

    private val _events = MutableSharedFlow<SettingsUiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<SettingsUiEvent> = _events.asSharedFlow()

    private val dataStoreFlow = combine(
        combine(
            settingsRepository.audioQuality,
            settingsRepository.wifiOnlyDownload,
            settingsRepository.dataSaver,
            settingsRepository.darkModeEnabled
        ) { quality, wifiOnly, dataSaver, darkMode ->
            DataStoreBundle(quality, wifiOnly, dataSaver, darkMode)
        },
        settingsRepository.privateListeningEnabled,
        settingsRepository.hideFriendsWidgetOnLockScreen
    ) { base, privateListening, hideFriendsOnLock ->
        base.copy(
            privateListeningEnabled = privateListening,
            hideFriendsWidgetOnLockScreen = hideFriendsOnLock
        )
    }

    private val localRoomFlow = combine(
        settingsRepository.observePlayerPreferences(),
        offlineRepository.observeDownloadedSongs(),
        offlineRepository.observeTotalSizeBytes(),
        settingsRepository.observeHasPlaybackCache()
    ) { playerPrefs, songs, totalBytes, hasCache ->
        LocalRoomBundle(playerPrefs.eqPreset, playerPrefs.crossfadeSeconds, songs.size, totalBytes, hasCache)
    }

    private val dialogFlow = combine(
        showQualityDialog,
        showEqPresetDialog,
        showClearCacheDialog
    ) { qualityDialog, eqDialog, clearCacheDialog ->
        Triple(qualityDialog, eqDialog, clearCacheDialog)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        dataStoreFlow,
        localRoomFlow,
        authRepository.observeCurrentUser(),
        dialogFlow
    ) { ds, room, user, dialogs ->
        SettingsUiState(
            audioQuality = ds.quality,
            wifiOnlyDownload = ds.wifiOnly,
            dataSaver = ds.dataSaver,
            darkModeEnabled = ds.darkMode,
            privateListeningEnabled = ds.privateListeningEnabled,
            hideFriendsWidgetOnLockScreen = ds.hideFriendsWidgetOnLockScreen,
            eqPreset = room.eqPreset,
            crossfadeSeconds = room.crossfadeSeconds,
            downloadedCount = room.downloadedCount,
            downloadedBytes = room.downloadedBytes,
            hasPlaybackCache = room.hasPlaybackCache,
            isSignedIn = user != null,
            userName = user?.displayName.orEmpty(),
            userEmail = user?.email.orEmpty(),
            showQualityDialog = dialogs.first,
            showEqPresetDialog = dialogs.second,
            showClearCacheDialog = dialogs.third
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState()
    )

    fun setAudioQuality(quality: AudioQuality) {
        val permission = accessControlManager.checkAudioQuality(quality, emitDenialEvent = true)
        if (permission is PermissionCheckResult.Denied) {
            showQualityDialog.value = false
            _events.tryEmit(SettingsUiEvent.ShowMessage(permission.message))
            return
        }
        viewModelScope.launch {
            settingsRepository.setAudioQuality(quality)
            playbackController.setAudioQuality(quality)
            showQualityDialog.value = false
            _events.tryEmit(SettingsUiEvent.ShowMessage("Đã chọn chất lượng âm thanh: ${quality.label}"))
        }
    }

    fun setWifiOnlyDownload(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setWifiOnlyDownload(enabled)
        }
    }

    fun setDataSaver(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setDataSaver(enabled)
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setDarkMode(enabled)
            if (!enabled) {
                _events.tryEmit(
                    SettingsUiEvent.ShowMessage("Đã lưu tùy chọn. Hiện app đang giữ chủ đề tối đồng bộ.")
                )
            }
        }
    }

    fun setPrivateListening(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setPrivateListening(enabled)
            _events.tryEmit(
                SettingsUiEvent.ShowMessage(
                    if (enabled) "Đã bật chế độ nghe riêng tư" else "Đã tắt chế độ nghe riêng tư"
                )
            )
        }
    }

    fun setHideFriendsWidgetOnLockScreen(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setHideFriendsWidgetOnLockScreen(enabled)
        }
    }

    fun selectEqPreset(preset: String) {
        viewModelScope.launch {
            val current = settingsRepository.observePlayerPreferences().first()
            settingsRepository.savePlayerPreferences(current.copy(eqPreset = preset))
            showEqPresetDialog.value = false
            _events.tryEmit(SettingsUiEvent.ShowMessage("Đã lưu Equalizer: $preset"))
        }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, 12)
        viewModelScope.launch {
            val current = settingsRepository.observePlayerPreferences().first()
            settingsRepository.savePlayerPreferences(current.copy(crossfadeSeconds = clamped))
        }
    }

    fun clearPlaybackCache() {
        viewModelScope.launch {
            settingsRepository.clearPlaybackCache()
            showClearCacheDialog.value = false
            _events.tryEmit(SettingsUiEvent.ShowMessage("Đã xóa bộ nhớ đệm phiên phát"))
        }
    }

    fun setQualityDialogVisible(visible: Boolean) {
        showQualityDialog.value = visible
    }

    fun setEqPresetDialogVisible(visible: Boolean) {
        showEqPresetDialog.value = visible
    }

    fun setClearCacheDialogVisible(visible: Boolean) {
        showClearCacheDialog.value = visible
    }

    private data class DataStoreBundle(
        val quality: AudioQuality,
        val wifiOnly: Boolean,
        val dataSaver: Boolean,
        val darkMode: Boolean,
        val privateListeningEnabled: Boolean = false,
        val hideFriendsWidgetOnLockScreen: Boolean = true
    )

    private data class LocalRoomBundle(
        val eqPreset: String,
        val crossfadeSeconds: Int,
        val downloadedCount: Int,
        val downloadedBytes: Long,
        val hasPlaybackCache: Boolean
    )

    companion object {
        val EQ_PRESETS = listOf("Flat", "Bass Boost", "Vocal", "Acoustic", "Pop", "Rock")
    }
}
