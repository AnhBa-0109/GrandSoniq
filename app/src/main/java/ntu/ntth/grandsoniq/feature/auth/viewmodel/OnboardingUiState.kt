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

internal val PROVISIONED_SKIP_ROLES: Set<String> = setOf("artist", "admin", "publisher", "editor")

internal fun hasProvisionedRoleData(data: Map<String, Any?>?): Boolean {
    if (data.isNullOrEmpty()) return false
    val listRoles = listOf("adminRoles", "admin_roles", "roles").any { key ->
        (data[key] as? Iterable<*>)?.any { item ->
            (item as? String)?.trim()?.lowercase() in PROVISIONED_SKIP_ROLES
        } == true
    }
    if (listRoles) return true

    val singleRole = listOf("adminRole", "admin_role", "role", "role_code", "roleCode").any { key ->
        (data[key] as? String)?.trim()?.lowercase() in PROVISIONED_SKIP_ROLES
    }
    if (singleRole) return true

    val hasLinkedEntityIds = listOf(
        "managedArtistIds",
        "managed_artist_ids",
        "representedPublisherIds",
        "represented_publisher_ids"
    ).any { key ->
        (data[key] as? Iterable<*>)?.any { item ->
            (item as? String)?.isNotBlank() == true
        } == true
    }
    if (hasLinkedEntityIds) return true

    val hasDirectEntityId = listOf("artist_id", "artistId", "publisher_id", "publisherId").any { key ->
        (data[key] as? String)?.isNotBlank() == true
    }
    if (hasDirectEntityId) return true

    return listOf("isArtist", "is_artist", "isAdmin", "is_admin", "isPublisher", "is_publisher").any { key ->
        data[key] == true
    }
}

internal fun hasProvisionedUserRoleDoc(docId: String, data: Map<String, Any?>?): Boolean {
    val rawRole = ((data?.get("role_code") as? String)
        ?: (data?.get("roleCode") as? String)
        ?: (data?.get("role") as? String)
        ?: docId.substringAfter("__", ""))
        .trim()
        .lowercase()
    return rawRole in PROVISIONED_SKIP_ROLES
}

internal enum class CachedAccountDecision { IGNORE, NEEDS_NETWORK, ENTER_APP }

internal fun cachedAccountDecision(
    exists: Boolean,
    provider: String,
    emailVerified: Boolean?,
    profileDetailsCompleted: Boolean?,
    profileSetupCompleted: Boolean?,
    hasPendingWrites: Boolean = false,
    skipVerification: Boolean = false
): CachedAccountDecision = when {
    skipVerification -> CachedAccountDecision.ENTER_APP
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
