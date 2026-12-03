package ntu.ntth.grandsoniq.feature.auth.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Test

class AccountStepTest {

    @Test
    fun legacyAccountWithoutFlagsStartsAtEmailVerification() {
        assertEquals(AccountStep.EmailCode, accountStep(null, null, null))
    }

    @Test
    fun homeRequiresBothVerificationAndCompletedProfile() {
        val flags = listOf(null, false, true)
        for (verified in flags) {
            for (setup in flags) {
                for (details in flags) {
                    val step = accountStep(verified, details, setup)
                    assertEquals(verified == true && setup == true, step == AccountStep.Home)
                    if (verified != true) assertEquals(AccountStep.EmailCode, step)
                }
            }
        }
    }

    @Test
    fun verifiedAccountResumesTheFirstUnfinishedSetupStep() {
        assertEquals(AccountStep.PersonalDetails, accountStep(true, null, false))
        assertEquals(AccountStep.FavoriteArtists, accountStep(true, true, false))
        assertEquals(AccountStep.Home, accountStep(true, null, true))
    }
}
