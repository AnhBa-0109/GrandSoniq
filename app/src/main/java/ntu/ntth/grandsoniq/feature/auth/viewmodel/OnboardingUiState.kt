package ntu.ntth.grandsoniq.feature.auth.viewmodel

import ntu.ntth.grandsoniq.core.model.Artist

internal enum class AccountStep {
    EmailCode,
    PersonalDetails,
    FavoriteArtists,
    Home
}

internal fun accountStep(
    emailVerified: Boolean?,
    profileDetailsCompleted: Boolean?,
    profileSetupCompleted: Boolean?
): AccountStep = when {
    emailVerified != true -> AccountStep.EmailCode
    profileSetupCompleted == true -> AccountStep.Home
    profileDetailsCompleted == true -> AccountStep.FavoriteArtists
    else -> AccountStep.PersonalDetails
}

internal sealed interface AccountAccess {
    data object Checking : AccountAccess
    data object SignedOut : AccountAccess
    data object Unavailable : AccountAccess
    data class SignedIn(
        val uid: String,
        val email: String,
        val displayName: String,
        val step: AccountStep
    ) : AccountAccess
}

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
