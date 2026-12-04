package ntu.ntth.grandsoniq.feature.privacy.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.feature.auth.data.AuthRepository
import ntu.ntth.grandsoniq.feature.privacy.data.PersonalDataRepository
import javax.inject.Inject

@HiltViewModel
class PersonalDataViewModel @Inject constructor(
    private val personalDataRepository: PersonalDataRepository,
    private val authRepository: AuthRepository,
    private val accessControlManager: AccessControlManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(PersonalDataUiState())
    val uiState: StateFlow<PersonalDataUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                authRepository.observeCurrentUser(),
                accessControlManager.accessSummary
            ) { user, summary ->
                val identity = personalDataRepository.currentIdentityStatus()
                val signedIn = user != null && identity.uid.isNotBlank()
                Triple(user, summary, identity to signedIn)
            }.collect { (user, summary, pair) ->
                val (identity, signedIn) = pair
                _uiState.update { state ->
                    // Giữ lại kết quả xóa tài khoản nếu người dùng vừa hoàn tất xóa và auth đã đăng xuất
                    state.copy(
                        isSignedIn = signedIn,
                        ownerUid = identity.uid.ifBlank { user?.uid.orEmpty() },
                        ownerName = user?.displayName.orEmpty(),
                        ownerEmail = identity.email.ifBlank { user?.email.orEmpty() },
                        listeningTier = summary.effectiveTier,
                        requiresPasswordReauth = identity.requiresPasswordReauth,
                        identityProviderDescription = identity.providerDescription
                    )
                }
            }
        }
    }

    fun requestPersonalDataExport() {
        val current = _uiState.value
        if (!current.isSignedIn) {
            _uiState.update {
                it.copy(feedbackMessage = "Chỉ chủ tài khoản đã đăng nhập mới có quyền xuất dữ liệu cá nhân.")
            }
            return
        }
        if (current.isExporting) return

        _uiState.update { it.copy(isExporting = true, feedbackMessage = null) }
        viewModelScope.launch {
            personalDataRepository.exportMyPersonalData()
                .onSuccess { result ->
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            exportResult = result,
                            feedbackMessage = "Đã tạo tệp xuất dữ liệu (${result.fileName})"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            feedbackMessage = err.localizedMessage ?: "Không thể xuất dữ liệu cá nhân"
                        )
                    }
                }
        }
    }

    fun openDeleteIdentityDialog() {
        if (!_uiState.value.isSignedIn) {
            _uiState.update {
                it.copy(feedbackMessage = "Chỉ chủ tài khoản đã đăng nhập mới có quyền xóa tài khoản.")
            }
            return
        }
        val identity = personalDataRepository.currentIdentityStatus()
        _uiState.update {
            it.copy(
                requiresPasswordReauth = identity.requiresPasswordReauth,
                identityProviderDescription = identity.providerDescription,
                showDeleteIdentityDialog = true
            )
        }
    }

    fun dismissDeleteIdentityDialog() {
        if (_uiState.value.isDeletingAccount) return
        _uiState.update { it.copy(showDeleteIdentityDialog = false) }
    }

    fun confirmIdentityAndDeleteAccount(password: String, confirmationPhrase: String) {
        val current = _uiState.value
        if (!current.isSignedIn) {
            _uiState.update {
                it.copy(
                    showDeleteIdentityDialog = false,
                    feedbackMessage = "Chỉ chủ tài khoản mới có quyền xóa tài khoản."
                )
            }
            return
        }
        if (current.isDeletingAccount) return

        _uiState.update { it.copy(isDeletingAccount = true, feedbackMessage = null) }
        viewModelScope.launch {
            personalDataRepository.verifyIdentityAndDeleteAccount(
                password = password,
                confirmationPhrase = confirmationPhrase
            ).onSuccess { result ->
                _uiState.update {
                    it.copy(
                        isDeletingAccount = false,
                        showDeleteIdentityDialog = false,
                        deletionResult = result,
                        feedbackMessage = result.message
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isDeletingAccount = false,
                        feedbackMessage = err.localizedMessage ?: "Xác thực hoặc xóa tài khoản thất bại"
                    )
                }
            }
        }
    }

    fun dismissDeletionResult() {
        _uiState.update { it.copy(deletionResult = null) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}
