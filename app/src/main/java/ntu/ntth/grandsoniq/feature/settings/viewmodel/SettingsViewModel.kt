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
import ntu.ntth.grandsoniq.core.auth.PermissionCheckResult
import ntu.ntth.grandsoniq.feature.auth.data.AuthRepository
import ntu.ntth.grandsoniq.feature.player.service.PlaybackController
import ntu.ntth.grandsoniq.feature.settings.data.SettingsRepository
import javax.inject.Inject

/**
 * ViewModel quản lý cài đặt phát nhạc và thông tin tài khoản.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val playbackController: PlaybackController,
    private val accessControlManager: AccessControlManager
) : ViewModel() {

    private val showQualityDialog = MutableStateFlow(false)
    private val showEqPresetDialog = MutableStateFlow(false)

    private val _events = MutableSharedFlow<SettingsUiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<SettingsUiEvent> = _events.asSharedFlow()

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.audioQuality,
        settingsRepository.observePlayerPreferences(),
        authRepository.observeCurrentUser(),
        showQualityDialog,
        showEqPresetDialog
    ) { quality, playerPrefs, user, qualityDialog, eqDialog ->
        SettingsUiState(
            audioQuality = quality,
            eqPreset = playerPrefs.eqPreset,
            crossfadeSeconds = playerPrefs.crossfadeSeconds,
            isSignedIn = user != null,
            userName = user?.displayName.orEmpty(),
            userEmail = user?.email.orEmpty(),
            showQualityDialog = qualityDialog,
            showEqPresetDialog = eqDialog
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

    fun signOut() = authRepository.signOut()

    fun setQualityDialogVisible(visible: Boolean) {
        showQualityDialog.value = visible
    }

    fun setEqPresetDialogVisible(visible: Boolean) {
        showEqPresetDialog.value = visible
    }



    companion object {
        val EQ_PRESETS = listOf("Flat", "Bass Boost", "Vocal", "Acoustic", "Pop", "Rock")
    }
}
