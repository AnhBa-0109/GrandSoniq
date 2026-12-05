package ntu.ntth.grandsoniq.feature.auth.viewmodel

import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import ntu.ntth.grandsoniq.core.model.Artist

internal enum class AccountStep {
    EmailCode,
    PersonalDetails,
    FavoriteArtists,
    Home
}

internal sealed interface AccountAccess {
    data object Checking : AccountAccess
    data object SignedOut : AccountAccess
    data object Unavailable : AccountAccess
    data class SignedIn(
        val uid: String,
        val email: String,
        val displayName: String,
        val step: AccountStep,
        val hasEmailStep: Boolean
    ) : AccountAccess
}

internal suspend fun StateFlow<AccountAccess>.awaitLeavingStep(
    uid: String,
    step: AccountStep,
    timeoutMillis: Long
): Boolean = withTimeoutOrNull(timeoutMillis) {
    first { access -> access !is AccountAccess.SignedIn || access.uid != uid || access.step != step }
} != null

internal data class OnboardingUiState(
    val request: OnboardingRequest? = null,
    val error: String? = null,
    val notice: String? = null,
    val resendSeconds: Int = 0,
    val artists: List<Artist> = emptyList(),
    val loadingArtists: Boolean = false,
    val artistLoadFailed: Boolean = false
)

internal enum class OnboardingRequest { Sending, Verifying, Saving }
