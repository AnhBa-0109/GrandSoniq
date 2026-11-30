package ntu.ntth.grandsoniq.feature.auth.viewmodel

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface AuthUiEvent {
    data class ShowMessage(val message: String) : AuthUiEvent
    data class AuthSuccess(val displayName: String, val email: String) : AuthUiEvent
}

@HiltViewModel
class AuthViewModel @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AuthUiEvent>()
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
        _uiState.update { it.copy(showForgotPasswordDialog = false) }
        emitMessage("Đã gửi liên kết đặt lại mật khẩu tới $email (Demo)")
    }

    fun submitLogin() {
        val state = _uiState.value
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
        val inferredName = email.substringBefore("@").ifBlank { "Bạn" }
        viewModelScope.launch {
            _events.emit(AuthUiEvent.ShowMessage("Đăng nhập thành công với $email (Demo)"))
            _events.emit(AuthUiEvent.AuthSuccess(displayName = inferredName, email = email))
        }
    }

    fun submitRegister() {
        val state = _uiState.value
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
            _events.emit(AuthUiEvent.ShowMessage("Tạo tài khoản thành công cho $name (Demo)"))
            _events.emit(AuthUiEvent.AuthSuccess(displayName = name, email = email))
        }
    }

    fun continueWithSocial(provider: String) {
        val actionLabel = if (_uiState.value.mode == AuthMode.LOGIN) "đăng nhập" else "đăng kí"
        emitMessage("Đang $actionLabel với $provider (Demo)")
    }

    private fun emitMessage(message: String) {
        viewModelScope.launch {
            _events.emit(AuthUiEvent.ShowMessage(message))
        }
    }

    private fun isValidEmail(email: String): Boolean =
        email.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(email).matches()
}
