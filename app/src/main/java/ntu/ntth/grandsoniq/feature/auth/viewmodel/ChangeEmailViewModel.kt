package ntu.ntth.grandsoniq.feature.auth.viewmodel

import android.os.SystemClock
import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.feature.auth.data.EmailVerificationApi
import ntu.ntth.grandsoniq.feature.auth.data.EmailVerificationFailure
import ntu.ntth.grandsoniq.feature.auth.ui.ChangeEmailStep
import ntu.ntth.grandsoniq.feature.auth.ui.ChangeEmailUiState

@HiltViewModel
internal class ChangeEmailViewModel @Inject constructor(
    private val auth: FirebaseAuth,
    private val emailApi: EmailVerificationApi,
    private val locale: AppLocaleManager
) : ViewModel() {
    private val userId = auth.currentUser?.uid
    private val _uiState = MutableStateFlow(
        ChangeEmailUiState(
            oldEmail = auth.currentUser?.email.orEmpty(),
            requiresCurrentPassword = auth.currentUser?.providerData?.any {
                it.providerId == EmailAuthProvider.PROVIDER_ID
            } == true
        )
    )
    val uiState = _uiState.asStateFlow()

    private var challengeId: String? = null
    private var cooldownJob: Job? = null

    fun onProfileEmailChanged(email: String) {
        if (email.isBlank()) return
        _uiState.update { state ->
            if (state.step == ChangeEmailStep.INPUT_EMAIL && !state.isSubmitting) {
                state.copy(oldEmail = email)
            } else {
                state
            }
        }
    }

    fun onNewEmailChange(email: String) {
        updateInput(ChangeEmailStep.INPUT_EMAIL) { it.copy(newEmail = email) }
    }

    fun onCurrentPasswordChange(password: String) {
        updateInput(ChangeEmailStep.INPUT_EMAIL) { it.copy(currentPassword = password) }
    }

    fun onOtpCodeChange(code: String) {
        updateInput(ChangeEmailStep.VERIFY_OTP) { it.copy(otpCode = code.filter { digit -> digit in '0'..'9' }.take(6)) }
    }

    fun backToEmail() {
        if (_uiState.value.isSubmitting || _uiState.value.step != ChangeEmailStep.VERIFY_OTP) return
        challengeId = null
        cooldownJob?.cancel()
        _uiState.update {
            it.copy(
                step = ChangeEmailStep.INPUT_EMAIL,
                currentPassword = "",
                otpCode = "",
                resendCooldownSeconds = 0,
                errorMessage = null
            )
        }
    }

    fun sendCode() {
        val state = _uiState.value
        if (state.isSubmitting || state.step != ChangeEmailStep.INPUT_EMAIL) return
        val email = state.newEmail.trim()
        val error = when {
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> R.string.auth_invalid_email
            email.equals(state.oldEmail, ignoreCase = true) -> R.string.change_email_err_unchanged
            state.requiresCurrentPassword && state.currentPassword.isBlank() -> R.string.privacy_err_enter_password
            else -> null
        }
        if (error != null) {
            _uiState.update { it.copy(errorMessage = locale.getString(error)) }
            return
        }

        request { user ->
            if (state.requiresCurrentPassword) {
                val oldEmail = state.oldEmail.takeIf { it.isNotBlank() }
                    ?: throw EmailVerificationFailure("UNAUTHENTICATED")
                try {
                    user.reauthenticate(EmailAuthProvider.getCredential(oldEmail, state.currentPassword)).await()
                } catch (_: FirebaseAuthInvalidCredentialsException) {
                    throw EmailVerificationFailure("WRONG_CURRENT_PASSWORD")
                }
            }
            sendChallenge(user.uid, email)
        }
    }

    fun resendCode() {
        val state = _uiState.value
        if (state.step != ChangeEmailStep.VERIFY_OTP || state.resendCooldownSeconds > 0) return
        request { sendChallenge(it.uid, state.newEmail) }
    }

    fun confirmCode() {
        val state = _uiState.value
        val id = challengeId ?: return
        if (state.step != ChangeEmailStep.VERIFY_OTP) return
        if (state.otpCode.length != 6) {
            _uiState.update { it.copy(errorMessage = locale.getString(R.string.onboarding_err_code_format)) }
            return
        }
        request { user ->
            emailApi.confirmChangeEmail(user.uid, id, state.newEmail, state.otpCode)
            requireSession()
            challengeId = null
            cooldownJob?.cancel()
            // Reloading Auth here can invalidate the session before the user can dismiss the receipt.
            // Personal info already observes the updated email in Firestore.
            _uiState.update { it.copy(step = ChangeEmailStep.SUCCESS, otpCode = "", resendCooldownSeconds = 0) }
        }
    }

    private suspend fun sendChallenge(uid: String, email: String) {
        val challenge = emailApi.sendChangeEmailCode(uid, email)
        requireSession()
        challengeId = challenge.id
        _uiState.update {
            it.copy(step = ChangeEmailStep.VERIFY_OTP, newEmail = email, currentPassword = "", otpCode = "")
        }
        startCooldown(challenge.resendAfterSeconds)
    }

    private fun updateInput(step: ChangeEmailStep, update: (ChangeEmailUiState) -> ChangeEmailUiState) {
        _uiState.update { state ->
            if (state.isSubmitting || state.step != step) state else update(state).copy(errorMessage = null)
        }
    }

    private fun requireSession(): FirebaseUser =
        auth.currentUser?.takeIf { it.uid == userId } ?: throw EmailVerificationFailure("UNAUTHENTICATED")

    private fun request(action: suspend (FirebaseUser) -> Unit) {
        if (_uiState.value.isSubmitting) return
        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                action(requireSession())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (error is EmailVerificationFailure && error.code == "RATE_LIMITED" &&
                    _uiState.value.step == ChangeEmailStep.VERIFY_OTP
                ) {
                    error.retryAfterSeconds?.let(::startCooldown)
                }
                val message = when (error) {
                    is EmailVerificationFailure -> locale.getString(error.messageResource())
                    is FirebaseNetworkException, is IOException -> locale.getString(R.string.auth_err_network)
                    is FirebaseAuthInvalidUserException -> locale.getString(R.string.onboarding_err_unauthenticated)
                    else -> locale.getString(R.string.onboarding_err_server)
                }
                _uiState.update { it.copy(errorMessage = message) }
            } finally {
                _uiState.update { it.copy(isSubmitting = false) }
            }
        }
    }

    private fun startCooldown(seconds: Int) {
        cooldownJob?.cancel()
        _uiState.update { it.copy(resendCooldownSeconds = seconds) }
        val deadline = SystemClock.elapsedRealtime() + seconds * 1_000L
        cooldownJob = viewModelScope.launch {
            while (_uiState.value.resendCooldownSeconds > 0) {
                delay(1_000)
                val remaining = ((deadline - SystemClock.elapsedRealtime() + 999) / 1_000).coerceAtLeast(0)
                _uiState.update { it.copy(resendCooldownSeconds = remaining.toInt()) }
            }
        }
    }

    private fun EmailVerificationFailure.messageResource(): Int = when (code) {
        "INVALID_EMAIL" -> R.string.auth_invalid_email
        "EMAIL_UNCHANGED" -> R.string.change_email_err_unchanged
        "EMAIL_IN_USE" -> R.string.change_email_err_in_use
        "RECENT_LOGIN_REQUIRED" -> if (_uiState.value.requiresCurrentPassword) {
            R.string.change_email_err_reenter_password
        } else {
            R.string.change_email_err_recent_login
        }
        "WRONG_CURRENT_PASSWORD" -> R.string.privacy_err_wrong_password
        "INVALID_FORMAT" -> R.string.onboarding_err_code_format
        "INVALID_CODE" -> R.string.onboarding_err_code_invalid
        "CODE_NOT_FOUND", "CODE_EXPIRED" -> R.string.onboarding_err_code_expired
        "TOO_MANY_ATTEMPTS" -> R.string.onboarding_err_too_many_attempts
        "RATE_LIMITED" -> R.string.onboarding_err_rate_limited
        "UNAUTHENTICATED" -> R.string.onboarding_err_unauthenticated
        "EMAIL_SEND_FAILED" -> R.string.onboarding_err_email_send_failed
        else -> R.string.onboarding_err_server
    }
}
