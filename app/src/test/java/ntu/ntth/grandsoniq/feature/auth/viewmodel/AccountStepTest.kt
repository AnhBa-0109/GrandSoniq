package ntu.ntth.grandsoniq.feature.auth.viewmodel

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import ntu.ntth.grandsoniq.feature.auth.ui.accountStep
import ntu.ntth.grandsoniq.feature.auth.ui.onboardingProvider
import ntu.ntth.grandsoniq.feature.auth.viewmodel.CachedAccountDecision
import ntu.ntth.grandsoniq.feature.auth.viewmodel.cachedAccountDecision
import ntu.ntth.grandsoniq.feature.auth.viewmodel.isAuthoritativeMissingProfile
import ntu.ntth.grandsoniq.feature.auth.viewmodel.isNetworkProfileReadCode
import ntu.ntth.grandsoniq.feature.auth.viewmodel.OFFLINE_ACCOUNT_WAIT_MILLIS
import ntu.ntth.grandsoniq.feature.auth.viewmodel.ONLINE_ACCOUNT_WAIT_MILLIS
import ntu.ntth.grandsoniq.feature.auth.viewmodel.shouldRetryAccountAfterNetworkRestore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class AccountStepTest {

    @Test
    fun waitsForProfileSnapshotBeforeCompleting() = runBlocking {
        val details = AccountAccess.SignedIn("uid", "", "Test", AccountStep.PersonalDetails, false)
        val access = MutableStateFlow<AccountAccess>(details)
        val waiting = async(start = CoroutineStart.UNDISPATCHED) {
            access.awaitLeavingStep("uid", AccountStep.PersonalDetails, 3_000L)
        }

        assertFalse(waiting.isCompleted)
        access.value = details.copy(step = AccountStep.FavoriteArtists)
        assertTrue(waiting.await())
    }

    @Test
    fun reportsNoProgressWhenSnapshotDoesNotAdvance() = runBlocking {
        val details = AccountAccess.SignedIn("uid", "", "Test", AccountStep.PersonalDetails, false)
        val access = MutableStateFlow<AccountAccess>(details)
        assertFalse(access.awaitLeavingStep("uid", AccountStep.PersonalDetails, 1L))
    }

    @Test
    fun newPasswordAccountStartsAtEmailVerification() {
        assertEquals("password", onboardingProvider(setOf("firebase", "password")))
        assertEquals(AccountStep.EmailCode, accountStep("password", null, null, null))
    }

    @Test
    fun unverifiedPasswordAccountCannotSkipEmailVerification() {
        for (verified in listOf(null, false)) {
            assertEquals(AccountStep.EmailCode, accountStep("password", verified, true, true))
        }
    }

    @Test
    fun verifiedPasswordAccountResumesTheNextSavedStep() {
        assertEquals(AccountStep.PersonalDetails, accountStep("password", true, null, false))
        assertEquals(AccountStep.FavoriteArtists, accountStep("password", true, true, false))
        assertEquals(AccountStep.Home, accountStep("password", true, true, true))
    }

    @Test
    fun newGoogleAndFacebookAccountsStartAtPersonalDetails() {
        for (provider in listOf("google.com", "facebook.com")) {
            assertEquals(provider, onboardingProvider(setOf("firebase", provider)))
            assertEquals(AccountStep.PersonalDetails, accountStep(provider, null, null, null))
        }
    }

    @Test
    fun completedGoogleAndFacebookAccountsOpenHomeWithoutEmailVerification() {
        for (provider in listOf("google.com", "facebook.com")) {
            for (verified in listOf(null, false, true)) {
                assertEquals(AccountStep.Home, accountStep(provider, verified, null, true))
            }
        }
    }

    @Test
    fun socialAccountsResumeArtistSelectionFromStoredProgress() {
        for (provider in listOf("google.com", "facebook.com")) {
            assertEquals(AccountStep.FavoriteArtists, accountStep(provider, null, true, false))
        }
    }

    @Test
    fun linkedAccountUsesTheActiveProvider() {
        val providers = setOf("facebook.com", "google.com", "password")
        for (provider in providers) {
            assertEquals(provider, onboardingProvider(providers, provider))
        }
        assertEquals(AccountStep.EmailCode, accountStep(requireNotNull(onboardingProvider(providers, "password")), null, null, null))
        assertEquals(AccountStep.PersonalDetails, accountStep(requireNotNull(onboardingProvider(providers, "google.com")), null, null, null))
        assertNull(onboardingProvider(providers))
        assertNull(onboardingProvider(setOf("firebase")))
        assertNull(onboardingProvider(providers, "unknown"))
    }

    @Test
    fun offlineCompletedCachedProfileCanOpenTheApp() {
        assertEquals(
            CachedAccountDecision.ENTER_APP,
            cachedAccountDecision(true, "password", true, true, true)
        )
    }

    @Test
    fun offlineCachedPasswordProfileWithoutEmailVerificationNeedsNetwork() {
        assertEquals(
            CachedAccountDecision.NEEDS_NETWORK,
            cachedAccountDecision(true, "password", false, true, true)
        )
    }

    @Test
    fun offlineCachedProfileWithoutCompletedSetupNeedsNetwork() {
        assertEquals(
            CachedAccountDecision.NEEDS_NETWORK,
            cachedAccountDecision(true, "google.com", null, true, false)
        )
    }

    @Test
    fun offlineCachedProfileWithUncommittedWritesNeedsNetwork() {
        assertEquals(
            CachedAccountDecision.NEEDS_NETWORK,
            cachedAccountDecision(true, "google.com", null, true, true, hasPendingWrites = true)
        )
    }

    @Test
    fun nonexistentCacheSnapshotIsIgnoredAndCannotStartNewProfileFlow() {
        assertEquals(
            CachedAccountDecision.IGNORE,
            cachedAccountDecision(false, "google.com", null, null, null)
        )
        assertFalse(isAuthoritativeMissingProfile(isFromCache = true, exists = false))
        assertTrue(isAuthoritativeMissingProfile(isFromCache = false, exists = false))
    }

    @Test
    fun onlineWaitsTenSecondsAndOfflineWaitsThreeAndHalfSeconds() {
        assertEquals(10_000L, ONLINE_ACCOUNT_WAIT_MILLIS)
        assertEquals(3_500L, OFFLINE_ACCOUNT_WAIT_MILLIS)
    }

    @Test
    fun permissionDeniedDoesNotUseOfflineFallbackButUnavailableDoes() {
        assertTrue(isNetworkProfileReadCode("UNAVAILABLE"))
        assertFalse(isNetworkProfileReadCode("PERMISSION_DENIED"))
        assertFalse(isNetworkProfileReadCode("NOT_FOUND"))
        assertFalse(isNetworkProfileReadCode("ABORTED"))
    }

    @Test
    fun networkRestorationTriggersAccountRefresh() {
        val online = MutableStateFlow(false)
        var previousOnline = online.value
        online.value = true
        assertTrue(shouldRetryAccountAfterNetworkRestore(previousOnline, online.value))
        previousOnline = online.value
        assertFalse(shouldRetryAccountAfterNetworkRestore(previousOnline, online.value))
    }
}
