package ntu.ntth.grandsoniq.feature.settings.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.feature.settings.data.SettingsRepository
import ntu.ntth.grandsoniq.integration.widget.GrandSoniqWidgetType
import ntu.ntth.grandsoniq.integration.widget.WidgetAccentColor
import ntu.ntth.grandsoniq.integration.widget.WidgetBlurMode
import ntu.ntth.grandsoniq.integration.widget.WidgetCornerStyle
import ntu.ntth.grandsoniq.integration.widget.WidgetCustomizationConfig
import ntu.ntth.grandsoniq.integration.widget.WidgetLayoutStyle
import ntu.ntth.grandsoniq.integration.widget.WidgetPlaybackCache
import ntu.ntth.grandsoniq.integration.widget.WidgetPlaybackState
import ntu.ntth.grandsoniq.integration.widget.WidgetSyncManager
import ntu.ntth.grandsoniq.integration.widget.WidgetThemeMode
import ntu.ntth.grandsoniq.integration.widget.activeWidgetCount
import javax.inject.Inject

data class WidgetManagerUiState(
    val selectedWidget: GrandSoniqWidgetType = GrandSoniqWidgetType.NOW_PLAYING,
    val savedConfig: WidgetCustomizationConfig = WidgetCustomizationConfig(),
    val draftConfig: WidgetCustomizationConfig = WidgetCustomizationConfig(),
    val savedHideFriendsOnLockScreen: Boolean = true,
    val draftHideFriendsOnLockScreen: Boolean = true,
    val liveWidgetState: WidgetPlaybackState = WidgetPlaybackState(),
    val placedCounts: Map<GrandSoniqWidgetType, Int> = emptyMap()
) {
    val hasUnsavedChanges: Boolean
        get() = draftConfig != savedConfig ||
            draftHideFriendsOnLockScreen != savedHideFriendsOnLockScreen
}

sealed interface WidgetManagerUiEvent {
    data class ShowMessage(val message: String) : WidgetManagerUiEvent
}

@HiltViewModel
class WidgetManagerViewModel @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
    private val widgetPlaybackCache: WidgetPlaybackCache,
    private val widgetSyncManager: WidgetSyncManager,
    private val settingsRepository: SettingsRepository,
    private val appLocaleManager: AppLocaleManager
) : ViewModel() {

    private val initialConfig = widgetPlaybackCache.readCustomization()
    private val initialPlaybackState = widgetPlaybackCache.read()

    private val _uiState = MutableStateFlow(
        WidgetManagerUiState(
            savedConfig = initialConfig,
            draftConfig = initialConfig,
            savedHideFriendsOnLockScreen = initialPlaybackState.hideFriendsOnLockScreen,
            draftHideFriendsOnLockScreen = initialPlaybackState.hideFriendsOnLockScreen,
            liveWidgetState = initialPlaybackState,
            placedCounts = readPlacedCounts()
        )
    )
    val uiState: StateFlow<WidgetManagerUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<WidgetManagerUiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<WidgetManagerUiEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            val hideFriends = runCatching {
                settingsRepository.hideFriendsWidgetOnLockScreen.first()
            }.getOrDefault(initialPlaybackState.hideFriendsOnLockScreen)
            _uiState.update { current ->
                current.copy(
                    savedHideFriendsOnLockScreen = hideFriends,
                    draftHideFriendsOnLockScreen = if (current.hasUnsavedChanges) {
                        current.draftHideFriendsOnLockScreen
                    } else {
                        hideFriends
                    }
                )
            }
        }

        viewModelScope.launch {
            WidgetPlaybackCache.observe(appContext).collect { liveState ->
                _uiState.update { it.copy(liveWidgetState = liveState) }
            }
        }

        viewModelScope.launch {
            WidgetPlaybackCache.observePinnedTick().collect {
                refreshPlacedCounts()
            }
        }
    }

    fun refreshPlacedCounts() {
        _uiState.update { it.copy(placedCounts = readPlacedCounts()) }
    }

    fun selectWidget(type: GrandSoniqWidgetType) {
        _uiState.update { it.copy(selectedWidget = type) }
    }

    fun toggleWidgetEnabled(type: GrandSoniqWidgetType, enabled: Boolean) {
        _uiState.update { state ->
            val updatedSet = if (enabled) {
                state.draftConfig.enabledWidgets + type
            } else {
                state.draftConfig.enabledWidgets - type
            }
            state.copy(draftConfig = state.draftConfig.copy(enabledWidgets = updatedSet))
        }
    }

    fun selectWidgetStyle(type: GrandSoniqWidgetType, style: WidgetLayoutStyle) {
        if (style !in type.supportedStyles) return
        _uiState.update { state ->
            val nextStyles = state.draftConfig.layoutStyles.toMutableMap().apply {
                if (style == WidgetLayoutStyle.AUTO) remove(type) else put(type, style)
            }
            state.copy(draftConfig = state.draftConfig.copy(layoutStyles = nextStyles))
        }
    }

    fun selectThemeMode(mode: WidgetThemeMode) {
        _uiState.update { state ->
            state.copy(draftConfig = state.draftConfig.copy(themeMode = mode))
        }
    }

    fun selectAccentColor(accent: WidgetAccentColor) {
        _uiState.update { state ->
            state.copy(draftConfig = state.draftConfig.copy(accentColor = accent))
        }
    }

    fun selectCornerStyle(corner: WidgetCornerStyle) {
        _uiState.update { state ->
            state.copy(draftConfig = state.draftConfig.copy(cornerStyle = corner))
        }
    }

    fun selectBlurMode(blurMode: WidgetBlurMode) {
        _uiState.update { state ->
            state.copy(draftConfig = state.draftConfig.copy(blurMode = blurMode))
        }
    }

    fun setSurfaceAlphaPercent(percent: Int) {
        val clamped = percent.coerceIn(
            WidgetCustomizationConfig.MIN_ALPHA_PERCENT,
            WidgetCustomizationConfig.MAX_ALPHA_PERCENT
        )
        _uiState.update { state ->
            state.copy(draftConfig = state.draftConfig.copy(surfaceAlphaPercent = clamped))
        }
    }

    fun updateContentOption(transform: (WidgetCustomizationConfig) -> WidgetCustomizationConfig) {
        _uiState.update { state ->
            state.copy(draftConfig = transform(state.draftConfig))
        }
    }

    fun setHideFriendsOnLockScreen(enabled: Boolean) {
        _uiState.update { it.copy(draftHideFriendsOnLockScreen = enabled) }
    }

    fun prepareForPin() {
        val state = _uiState.value
        widgetSyncManager.saveCustomizationAndRefresh(
            config = state.draftConfig,
            hideFriendsOnLockScreen = state.draftHideFriendsOnLockScreen
        )
        _uiState.update {
            it.copy(
                savedConfig = state.draftConfig,
                savedHideFriendsOnLockScreen = state.draftHideFriendsOnLockScreen
            )
        }
    }

    fun saveAndSync() {
        val state = _uiState.value
        widgetSyncManager.saveCustomizationAndRefresh(
            config = state.draftConfig,
            hideFriendsOnLockScreen = state.draftHideFriendsOnLockScreen
        )
        _uiState.update {
            it.copy(
                savedConfig = state.draftConfig,
                savedHideFriendsOnLockScreen = state.draftHideFriendsOnLockScreen,
                placedCounts = readPlacedCounts()
            )
        }
        _events.tryEmit(
            WidgetManagerUiEvent.ShowMessage(
                appLocaleManager.getString(R.string.widget_manager_saved_notice)
            )
        )
    }

    fun resetDefaults() {
        val defaults = WidgetCustomizationConfig()
        widgetSyncManager.saveCustomizationAndRefresh(
            config = defaults,
            hideFriendsOnLockScreen = true
        )
        _uiState.update {
            it.copy(
                savedConfig = defaults,
                draftConfig = defaults,
                savedHideFriendsOnLockScreen = true,
                draftHideFriendsOnLockScreen = true,
                placedCounts = readPlacedCounts()
            )
        }
        _events.tryEmit(
            WidgetManagerUiEvent.ShowMessage(
                appLocaleManager.getString(R.string.widget_manager_reset_notice)
            )
        )
    }

    private fun readPlacedCounts(): Map<GrandSoniqWidgetType, Int> =
        GrandSoniqWidgetType.entries.associateWith { type -> appContext.activeWidgetCount(type) }
}
