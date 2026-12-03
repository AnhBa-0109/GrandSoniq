package ntu.ntth.grandsoniq.feature.settings.viewmodel

import ntu.ntth.grandsoniq.core.audio.AudioQuality

data class SettingsUiState(
    val audioQuality: AudioQuality = AudioQuality.HIGH,
    val wifiOnlyDownload: Boolean = true,
    val dataSaver: Boolean = false,
    val darkModeEnabled: Boolean = true,
    val privateListeningEnabled: Boolean = false,
    val hideFriendsWidgetOnLockScreen: Boolean = true,
    val eqPreset: String = "Flat",
    val crossfadeSeconds: Int = 0,
    val downloadedCount: Int = 0,
    val downloadedBytes: Long = 0L,
    val hasPlaybackCache: Boolean = false,
    val isSignedIn: Boolean = false,
    val userName: String = "",
    val userEmail: String = "",
    val showQualityDialog: Boolean = false,
    val showEqPresetDialog: Boolean = false,
    val showClearCacheDialog: Boolean = false
)

sealed interface SettingsUiEvent {
    data class ShowMessage(val message: String) : SettingsUiEvent
}
