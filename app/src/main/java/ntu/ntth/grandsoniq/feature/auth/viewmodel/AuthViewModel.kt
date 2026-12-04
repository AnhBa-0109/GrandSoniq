package ntu.ntth.grandsoniq.feature.auth.viewmodel

import android.util.Patterns
import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.auth.AppPermission
import ntu.ntth.grandsoniq.core.auth.DailyQuotaUsage
import ntu.ntth.grandsoniq.core.auth.DemoRoleAccount
import ntu.ntth.grandsoniq.core.auth.PermissionCheckResult
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.auth.TierQuotaConfig
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.feature.auth.data.AuthRepository
import ntu.ntth.grandsoniq.feature.auth.data.EmailNotVerifiedException
import ntu.ntth.grandsoniq.feature.governance.data.AdminGovernanceService
import javax.inject.Inject

sealed interface AuthUiEvent {
    data class ShowMessage(val message: String) : AuthUiEvent
    data class AuthSuccess(val displayName: String, val email: String) : AuthUiEvent
}

/**
 * ViewModel điều phối xác thực Email và Facebook qua Firebase Authentication.
 */
@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val accessControlManager: AccessControlManager,
    val governanceService: AdminGovernanceService
) : ViewModel() {

    val currentUser: StateFlow<User?> = authRepository.observeCurrentUser()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    val tierConfig: StateFlow<TierQuotaConfig> = accessControlManager.tierConfig
    val dailyUsage: StateFlow<DailyQuotaUsage> = accessControlManager.dailyUsage
    val denialEvents: SharedFlow<PermissionCheckResult.Denied> = accessControlManager.denialEvents

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AuthUiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<AuthUiEvent> = _events.asSharedFlow()

    fun switchMode(targetMode: AuthMode) {
        _uiState.update {
            it.copy(
                mode = targetMode,
                errorMessage = null,
                isPasswordVisible = false,
                isConfirmPasswordVisible = false
            )
        }
    }

    fun onDisplayNameChanged(value: String) {
        _uiState.update { it.copy(displayName = value, errorMessage = null) }
    }

    fun onEmailChanged(value: String) {
        _uiState.update { it.copy(email = value, errorMessage = null) }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun onConfirmPasswordChanged(value: String) {
        _uiState.update { it.copy(confirmPassword = value, errorMessage = null) }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun toggleConfirmPasswordVisibility() {
        _uiState.update { it.copy(isConfirmPasswordVisible = !it.isConfirmPasswordVisible) }
    }

    fun openForgotPasswordDialog() {
        _uiState.update {
            it.copy(
                showForgotPasswordDialog = true,
                resetPasswordEmail = it.email,
                errorMessage = null
            )
        }
    }

    fun dismissForgotPasswordDialog() {
        _uiState.update { it.copy(showForgotPasswordDialog = false) }
    }

    fun onResetEmailChanged(value: String) {
        _uiState.update { it.copy(resetPasswordEmail = value) }
    }

    fun submitForgotPassword() {
        val email = _uiState.value.resetPasswordEmail.trim()
        if (!isValidEmail(email)) {
            emitMessage("Vui lòng nhập email hợp lệ để đặt lại mật khẩu")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            authRepository.sendPasswordResetEmail(email)
                .onSuccess {
                    _uiState.update { it.copy(isLoading = false, showForgotPasswordDialog = false) }
                    _events.emit(AuthUiEvent.ShowMessage("Đã gửi email đặt lại mật khẩu tới $email"))
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoading = false) }
                    _events.emit(AuthUiEvent.ShowMessage(err.localizedMessage ?: "Không gửi được email đặt lại mật khẩu"))
                }
        }
    }

    fun submitLogin() {
        val state = _uiState.value
        if (state.isLoading) return
        val email = state.email.trim()
        when {
            !isValidEmail(email) -> {
                _uiState.update { it.copy(errorMessage = "Vui lòng nhập địa chỉ email hợp lệ") }
                return
            }
            state.password.length < 6 -> {
                _uiState.update { it.copy(errorMessage = "Mật khẩu cần tối thiểu 6 ký tự") }
                return
            }
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            authRepository.signInWithEmail(email, state.password)
                .onSuccess { user ->
                    _uiState.update { it.copy(isLoading = false) }
                    when {
                        PermissionChecker.isLocked(user) -> {
                            _events.emit(
                                AuthUiEvent.ShowMessage(
                                    "Tài khoản đang bị khóa (${user.lockReason.ifBlank { "liên hệ Admin" }}). Thao tác sẽ bị chặn."
                                )
                            )
                        }
                        PermissionChecker.isPremiumExpired(user) -> {
                            _events.emit(
                                AuthUiEvent.ShowMessage("Gói Premium đã hết hạn — quyền nghe tạm hạ về Free.")
                            )
                        }
                    }
                    _events.emit(AuthUiEvent.AuthSuccess(user.displayName, user.email))
                }
                .onFailure { err ->
                    if(err is EmailNotVerifiedException){
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                mode = AuthMode.VERIFY_EMAIL,
                                errorMessage = "Tài khoản chưa được xác thực. Vui lòng kiểm tra hộp thư."
                            )
                        }
                    }else{
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = err.localizedMessage ?: "Đăng nhập thất bại"
                            )
                        }
                    }
                }
        }
    }

    fun submitRegister() {
        val state = _uiState.value
        if (state.isLoading) return
        val name = state.displayName.trim()
        val email = state.email.trim()
        when {
            name.isBlank() -> {
                _uiState.update { it.copy(errorMessage = "Vui lòng nhập tên hiển thị") }
                return
            }
            !isValidEmail(email) -> {
                _uiState.update { it.copy(errorMessage = "Vui lòng nhập địa chỉ email hợp lệ") }
                return
            }
            state.password.length < 6 -> {
                _uiState.update { it.copy(errorMessage = "Mật khẩu cần tối thiểu 6 ký tự") }
                return
            }
            state.confirmPassword != state.password -> {
                _uiState.update { it.copy(errorMessage = "Mật khẩu xác nhận không khớp") }
                return
            }
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            authRepository.registerWithEmail(name, email, state.password)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            mode = AuthMode.VERIFY_EMAIL,
                            errorMessage = null
                        )
                    }
                    _events.emit(AuthUiEvent.ShowMessage("Đã gửi liên kết xác thực tới $email"))
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.localizedMessage ?: "Đăng ký thất bại"
                        )
                    }
                }
        }
    }
    suspend fun pollEmailVerification() {
        while (kotlinx.coroutines.currentCoroutineContext().isActive && _uiState.value.mode == AuthMode.VERIFY_EMAIL) {
            val verifiedUser = authRepository.checkEmailVerifiedSilently()
            if (verifiedUser != null) {
                _events.emit(AuthUiEvent.AuthSuccess(verifiedUser.displayName, verifiedUser.email))
                break
            }
            kotlinx.coroutines.delay(3_000L)
        }
    }

    fun checkVerificationOnce() {
        if (_uiState.value.mode != AuthMode.VERIFY_EMAIL) return
        viewModelScope.launch {
            val verifiedUser = authRepository.checkEmailVerifiedSilently()
            if (verifiedUser != null) {
                _events.emit(AuthUiEvent.AuthSuccess(verifiedUser.displayName, verifiedUser.email))
            }
        }
    }

    fun submitResendVerificationEmail() {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            authRepository.resendVerificationEmail()
                .onSuccess {
                    _uiState.update { it.copy(isLoading = false) }
                    _events.emit(AuthUiEvent.ShowMessage("Đã gửi lại email xác thực."))
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = err.localizedMessage ?: "Gửi lại email thất bại")
                    }
                }
        }
    }
    fun cancelVerificationAndBackToRegister() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            authRepository.deleteUnverifiedCurrentUser()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    mode = AuthMode.REGISTER,
                    errorMessage = null
                )
            }
        }
    }

    fun onFacebookLoginStarted() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
    }

    fun onFacebookTokenReceived(accessToken: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            authRepository.signInWithFacebookToken(accessToken)
                .onSuccess { user ->
                    _uiState.update { it.copy(isLoading = false) }
                    _events.emit(AuthUiEvent.AuthSuccess(user.displayName, user.email))
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.localizedMessage ?: "Đăng nhập Facebook thất bại"
                        )
                    }
                }
        }
    }

    fun onFacebookCancelled() {
        _uiState.update { it.copy(isLoading = false) }
        emitMessage("Đã hủy đăng nhập Facebook")
    }

    fun onFacebookError(message: String) {
        _uiState.update { it.copy(isLoading = false, errorMessage = message) }
    }

    fun onGoogleLoginStarted() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
    }

    fun onGoogleTokenReceived(idToken: String) {
        viewModelScope.launch {
            authRepository.signInWithGoogle(idToken)
                .onSuccess { user ->
                    _uiState.update { it.copy(isLoading = false) }
                    _events.emit(AuthUiEvent.AuthSuccess(user.displayName, user.email))
                }
                .onFailure { error ->
                    val message = if (error is FirebaseAuthUserCollisionException) {
                        "Email này đã được đăng ký bằng phương thức khác. Hãy dùng phương thức đăng nhập trước đây."
                    } else {
                        "Không đăng nhập được bằng Google. Hãy thử lại."
                    }
                    onGoogleLoginFinished(message)
                }
        }
    }

    fun onGoogleLoginFinished(message: String? = null) {
        _uiState.update { it.copy(isLoading = false, errorMessage = message) }
    }

    fun signOut() {
        authRepository.signOut()
        emitMessage("Đã đăng xuất tài khoản")
    }

    fun continueAsGuest() {
        authRepository.signOut()
        viewModelScope.launch {
            _events.emit(AuthUiEvent.ShowMessage("Đang dùng chế độ Khách (Guest)"))
            _events.emit(AuthUiEvent.AuthSuccess("Khách (Guest)", ""))
        }
    }

    fun loginWithDemoAccount(preset: DemoRoleAccount) {
        if (preset.isGuestMode) {
            continueAsGuest()
            return
        }
        _uiState.update {
            it.copy(
                mode = AuthMode.LOGIN,
                email = preset.email,
                password = preset.password,
                errorMessage = null
            )
        }
        submitLogin()
    }

    suspend fun attemptSelfPrivilegeEscalationTest(): Result<String> =
        accessControlManager.attemptSelfPrivilegeEscalationTest()

    suspend fun attemptQuotaResetTamperTest(): Result<String> =
        accessControlManager.attemptQuotaResetTamperTest()

    fun tryConsumeSkipTest(): PermissionCheckResult =
        accessControlManager.tryConsumeSkip(emitDenialEvent = false)

    suspend fun tryConsumeAiPlaylistTest(): PermissionCheckResult =
        accessControlManager.tryConsumeAiPlaylist(emitDenialEvent = false)

    fun checkPermissionTest(permission: AppPermission): PermissionCheckResult =
        accessControlManager.check(permission, emitDenialEvent = false)

    private fun emitMessage(message: String) {
        viewModelScope.launch {
            _events.emit(AuthUiEvent.ShowMessage(message))
        }
    }

    private fun isValidEmail(email: String): Boolean =
        email.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(email).matches()
}
