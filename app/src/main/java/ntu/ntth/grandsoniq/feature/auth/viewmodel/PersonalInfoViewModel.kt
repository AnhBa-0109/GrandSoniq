package ntu.ntth.grandsoniq.feature.auth.viewmodel

import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.network.AvatarScope
import ntu.ntth.grandsoniq.core.network.CloudinaryImageUploader
import ntu.ntth.grandsoniq.core.network.NetworkMonitor
import ntu.ntth.grandsoniq.feature.auth.data.AuthRepository

data class PersonalInfoUiState(
    val user: User? = null,
    val hasPasswordProvider: Boolean = false,
    val isSaving: Boolean = false,
    val isChangingPassword: Boolean = false,
    val passwordError: String? = null
)

sealed interface PersonalInfoUiEvent {
    data class ShowMessage(val message: String) : PersonalInfoUiEvent
    data object PasswordChanged : PersonalInfoUiEvent
}

@HiltViewModel
class PersonalInfoViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val cloudinaryImageUploader: CloudinaryImageUploader,
    private val networkMonitor: NetworkMonitor,
    private val appLocaleManager: AppLocaleManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        PersonalInfoUiState(hasPasswordProvider = authRepository.hasPasswordProvider())
    )
    val uiState: StateFlow<PersonalInfoUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<PersonalInfoUiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<PersonalInfoUiEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            authRepository.observeCurrentUser().collect { user ->
                _uiState.update {
                    it.copy(
                        user = user,
                        hasPasswordProvider = authRepository.hasPasswordProvider()
                    )
                }
            }
        }
    }

    internal suspend fun loadAvatarCropPreview(photo: Uri): Bitmap? =
        cloudinaryImageUploader.loadCropPreview(photo)

    fun savePersonalInfo(
        displayName: String,
        gender: String,
        birthDateIso: String?,
        photo: Uri?,
        crop: Rect?
    ) {
        val state = _uiState.value
        val user = state.user ?: return
        val cleanName = displayName.trim()
        if (state.isSaving ||
            cleanName.codePointCount(0, cleanName.length) !in 2..100 ||
            authRepository.currentUserUid != user.uid
        ) return

        val changedName = cleanName.takeUnless { it == user.displayName.trim() }
        val changedGender = gender.takeUnless { it == user.gender }
        val changedBirthDate = birthDateIso?.takeIf { it.isNotBlank() }

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                check(networkMonitor.currentStatus().isOnline) {
                    appLocaleManager.getString(R.string.cloudinary_err_offline)
                }
                val avatarUrl = if (photo != null && crop != null) {
                    val upload = cloudinaryImageUploader.uploadAvatar(
                        imageUri = photo,
                        scope = AvatarScope.forUser(user),
                        ownerId = user.uid,
                        crop = crop
                    )
                    if (upload.isFailure) {
                        _events.emit(
                            PersonalInfoUiEvent.ShowMessage(
                                upload.exceptionOrNull()?.localizedMessage
                                    ?: appLocaleManager.getString(R.string.cloudinary_err_generic)
                            )
                        )
                        return@launch
                    }
                    upload.getOrThrow()
                } else null

                authRepository.updatePersonalInfo(
                    uid = user.uid,
                    displayName = changedName,
                    avatarUrl = avatarUrl,
                    gender = changedGender,
                    birthDate = changedBirthDate
                )
                _events.emit(
                    PersonalInfoUiEvent.ShowMessage(
                        appLocaleManager.getString(R.string.profile_updated_msg)
                    )
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                val msgRes = if (networkMonitor.currentStatus().isOnline) {
                    R.string.profile_update_failed_msg
                } else {
                    R.string.cloudinary_err_offline
                }
                _events.emit(PersonalInfoUiEvent.ShowMessage(appLocaleManager.getString(msgRes)))
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    fun clearPasswordError() {
        _uiState.update { it.copy(passwordError = null) }
    }

    fun changePassword(currentPassword: String, newPassword: String, confirmPassword: String) {
        if (_uiState.value.isChangingPassword) return
        val errorMsg = when {
            currentPassword.isBlank() || newPassword.isBlank() ->
                appLocaleManager.getString(R.string.personal_info_password_empty_err)
            newPassword.length < 6 ->
                appLocaleManager.getString(R.string.personal_info_password_length_err)
            newPassword != confirmPassword ->
                appLocaleManager.getString(R.string.personal_info_password_mismatch_err)
            else -> null
        }
        if (errorMsg != null) {
            _uiState.update { it.copy(passwordError = errorMsg) }
            return
        }

        _uiState.update { it.copy(isChangingPassword = true, passwordError = null) }
        viewModelScope.launch {
            val result = authRepository.changePassword(currentPassword, newPassword)
            if (result.isSuccess) {
                _uiState.update { it.copy(isChangingPassword = false) }
                _events.emit(PersonalInfoUiEvent.PasswordChanged)
                _events.emit(
                    PersonalInfoUiEvent.ShowMessage(
                        appLocaleManager.getString(R.string.personal_info_password_updated_msg)
                    )
                )
            } else {
                val message = result.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                    ?: appLocaleManager.getString(R.string.personal_info_password_failed_msg)
                _uiState.update { it.copy(isChangingPassword = false, passwordError = message) }
            }
        }
    }
}
