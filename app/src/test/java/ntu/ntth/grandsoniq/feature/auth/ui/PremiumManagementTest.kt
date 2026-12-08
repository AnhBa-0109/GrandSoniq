package ntu.ntth.grandsoniq.feature.auth.ui

import ntu.ntth.grandsoniq.core.auth.ListeningTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PremiumManagementTest {
    @Test
    fun reportsExpiryAndRemainingDaysFromEffectiveTier() {
        val now = 1_000_000L
        val oneDay = 24 * 60 * 60 * 1000L

        assertEquals(PremiumTermStatus(true, 4), premiumTermStatus(ListeningTier.PREMIUM, now + 4 * oneDay, now))
        assertEquals(PremiumTermStatus(true, 0), premiumTermStatus(ListeningTier.PREMIUM, now + oneDay - 1, now))
        assertEquals(PremiumTermStatus(false, null), premiumTermStatus(ListeningTier.FREE, now - 1, now))
        assertEquals(PremiumTermStatus(true, null), premiumTermStatus(ListeningTier.PREMIUM, null, now))
        assertFalse(premiumTermStatus(ListeningTier.GUEST, now + oneDay, now).isActive)
    }

    @Test
    fun renewalAddsThirtyDaysAfterCurrentExpiryOrTodayWhenExpired() {
        val now = 1_000_000L
        val thirtyDays = 30L * 24 * 60 * 60 * 1000
        assertEquals(now + 40L * 24 * 60 * 60 * 1000, renewedPremiumUntil(now + 10L * 24 * 60 * 60 * 1000, now))
        assertEquals(now + thirtyDays, renewedPremiumUntil(now - 1, now))
        assertTrue(PREMIUM_DURATION_DAYS == 30)
    }
}
