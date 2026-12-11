package ntu.ntth.grandsoniq.feature.auth.viewmodel

import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.feature.auth.ui.requiresEmailCode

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
    data class OfflineLimited(val uid: String) : AccountAccess
    data class NeedsNetworkForSetup(val uid: String) : AccountAccess
    data class SignedIn(
        val uid: String,
        val email: String,
        val displayName: String,
        val step: AccountStep,
        val hasEmailStep: Boolean
    ) : AccountAccess
}

internal enum class CachedAccountDecision { IGNORE, NEEDS_NETWORK, ENTER_APP }

internal fun cachedAccountDecision(
    exists: Boolean,
    provider: String,
    emailVerified: Boolean?,
    profileDetailsCompleted: Boolean?,
    profileSetupCompleted: Boolean?,
    hasPendingWrites: Boolean = false
): CachedAccountDecision = when {
    !exists -> CachedAccountDecision.IGNORE
    hasPendingWrites -> CachedAccountDecision.NEEDS_NETWORK
    requiresEmailCode(provider) && emailVerified != true -> CachedAccountDecision.NEEDS_NETWORK
    profileDetailsCompleted != true || profileSetupCompleted != true -> CachedAccountDecision.NEEDS_NETWORK
    else -> CachedAccountDecision.ENTER_APP
}

internal fun isAuthoritativeMissingProfile(isFromCache: Boolean, exists: Boolean): Boolean =
    !isFromCache && !exists

internal fun isNetworkProfileReadCode(code: String?): Boolean = when (code) {
    "UNAVAILABLE", "DEADLINE_EXCEEDED", "NETWORK" -> true
    else -> false
}

internal fun shouldRetryAccountAfterNetworkRestore(wasOnline: Boolean, isOnline: Boolean): Boolean =
    !wasOnline && isOnline

internal const val ONLINE_ACCOUNT_WAIT_MILLIS = 10_000L
internal const val OFFLINE_ACCOUNT_WAIT_MILLIS = 3_500L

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
