package ntu.ntth.grandsoniq.feature.settings.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.DeviceSession
import ntu.ntth.grandsoniq.feature.auth.data.AuthRepository
import ntu.ntth.grandsoniq.feature.settings.data.DeviceSessionRepository
import javax.inject.Inject

data class DeviceSessionsUiState(
    val isSignedIn: Boolean = false,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val devices: List<DeviceSession> = emptyList(),
    val revokingDeviceIds: Set<String> = emptySet(),
    val isRevokingAll: Boolean = false,
    val pendingRevokeDevice: DeviceSession? = null,
    val showRevokeAllConfirm: Boolean = false,
    val errorMessage: String? = null
) {
    val currentDevice: DeviceSession?
        get() = devices.firstOrNull { it.isCurrentDevice }

    val otherDevices: List<DeviceSession>
        get() = devices.filterNot { it.isCurrentDevice }
}

sealed interface DeviceSessionsUiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : DeviceSessionsUiEvent
}

@HiltViewModel
class DeviceSessionsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val deviceSessionRepository: DeviceSessionRepository,
    private val appLocaleManager: AppLocaleManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(DeviceSessionsUiState())
    val uiState: StateFlow<DeviceSessionsUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<DeviceSessionsUiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<DeviceSessionsUiEvent> = _events.asSharedFlow()

    private var activeUid: String? = null
    private var devicesJob: Job? = null

    init {
        viewModelScope.launch {
            authRepository.observeCurrentUser()
                .distinctUntilChangedBy { it?.uid.orEmpty() }
                .collect { user ->
                    val uid = user?.uid?.takeIf { it.isNotBlank() }
                    if (uid == null) {
                        activeUid = null
                        devicesJob?.cancel()
                        _uiState.update {
                            DeviceSessionsUiState(
                                isSignedIn = false,
                                isLoading = false,
                                devices = emptyList()
                            )
                        }
                    } else {
                        activeUid = uid
                        _uiState.update { it.copy(isSignedIn = true, isLoading = true, errorMessage = null) }
                        startObservingDevices(uid)
                    }
                }
        }
    }

    private fun startObservingDevices(uid: String) {
        devicesJob?.cancel()
        devicesJob = viewModelScope.launch {
            deviceSessionRepository.registerOrTouchCurrentDevice(uid)
            deviceSessionRepository.observeActiveDevices(uid)
                .catch { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = err.localizedMessage
                                ?: appLocaleManager.getString(R.string.devices_load_failed)
                        )
                    }
                }
                .collect { list ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            devices = list,
                            errorMessage = null
                        )
                    }
                }
        }
    }

    fun refresh() {
        val uid = activeUid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            deviceSessionRepository.registerOrTouchCurrentDevice(uid, force = false)
            startObservingDevices(uid)
        }
    }

    fun requestRevokeDevice(device: DeviceSession) {
        if (device.isCurrentDevice) return
        _uiState.update { it.copy(pendingRevokeDevice = device) }
    }

    fun dismissRevokeDevice() {
        _uiState.update { it.copy(pendingRevokeDevice = null) }
    }

    fun confirmRevokeDevice() {
        val uid = activeUid ?: return
        val target = _uiState.value.pendingRevokeDevice ?: return
        _uiState.update {
            it.copy(
                pendingRevokeDevice = null,
                revokingDeviceIds = it.revokingDeviceIds + target.deviceId
            )
        }
        viewModelScope.launch {
            deviceSessionRepository.revokeDeviceSession(uid, target.deviceId)
                .onSuccess {
                    val label = target.deviceName.ifBlank { target.platform }
                    _events.tryEmit(
                        DeviceSessionsUiEvent.ShowMessage(
                            appLocaleManager.getString(R.string.devices_revoked_single_success, label)
                        )
                    )
                }
                .onFailure { err ->
                    _events.tryEmit(
                        DeviceSessionsUiEvent.ShowMessage(
                            err.localizedMessage
                                ?: appLocaleManager.getString(R.string.devices_revoke_failed),
                            isError = true
                        )
                    )
                }
            _uiState.update { it.copy(revokingDeviceIds = it.revokingDeviceIds - target.deviceId) }
        }
    }

    fun requestRevokeAllOther() {
        if (_uiState.value.otherDevices.isEmpty()) return
        _uiState.update { it.copy(showRevokeAllConfirm = true) }
    }

    fun dismissRevokeAllOther() {
        _uiState.update { it.copy(showRevokeAllConfirm = false) }
    }

    fun confirmRevokeAllOther() {
        val uid = activeUid ?: return
        _uiState.update { it.copy(showRevokeAllConfirm = false, isRevokingAll = true) }
        viewModelScope.launch {
            deviceSessionRepository.revokeAllOtherSessions(uid)
                .onSuccess { count ->
                    _events.tryEmit(
                        DeviceSessionsUiEvent.ShowMessage(
                            if (count > 0) {
                                appLocaleManager.getString(R.string.devices_revoked_all_success, count)
                            } else {
                                appLocaleManager.getString(R.string.devices_no_other_devices)
                            }
                        )
                    )
                }
                .onFailure { err ->
                    _events.tryEmit(
                        DeviceSessionsUiEvent.ShowMessage(
                            err.localizedMessage
                                ?: appLocaleManager.getString(R.string.devices_revoke_failed),
                            isError = true
                        )
                    )
                }
            _uiState.update { it.copy(isRevokingAll = false) }
        }
    }
}
