package ntu.ntth.grandsoniq.feature.auth.viewmodel

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import ntu.ntth.grandsoniq.feature.auth.ui.accountStep
import ntu.ntth.grandsoniq.feature.auth.ui.onboardingProvider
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
}
