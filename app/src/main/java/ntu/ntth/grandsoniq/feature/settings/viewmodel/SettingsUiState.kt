package ntu.ntth.grandsoniq.feature.settings.viewmodel

import ntu.ntth.grandsoniq.core.audio.AudioQuality

/**
 * StateFlow UiState cho màn hình Cài đặt.
 */
data class SettingsUiState(
    val audioQuality: AudioQuality = AudioQuality.HIGH,
    val eqPreset: String = "Flat",
    val crossfadeSeconds: Int = 0,
    val isSignedIn: Boolean = false,
    val userName: String = "",
    val userEmail: String = "",
    val showQualityDialog: Boolean = false,
    val showEqPresetDialog: Boolean = false
)

sealed interface SettingsUiEvent {
    data class ShowMessage(val message: String) : SettingsUiEvent
}
