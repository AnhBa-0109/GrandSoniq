package ntu.ntth.grandsoniq.feature.auth.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BillingServerVerifyThrottleTest {

    @Test
    fun `shouldSkipServerVerify enforces cooldown only for matching user after prior server check`() {
        val baseTime = 1_700_000_000_000L
        val cooldown = BillingRepository.SERVER_VERIFY_MIN_INTERVAL_MILLIS

        // Never verified before -> must check server.
        assertFalse(
            BillingRepository.shouldSkipServerVerify(
                cachedUid = "u_1",
                uid = "u_1",
                lastVerifiedAtMs = 0L,
                nowMs = baseTime
            )
        )

        // Within 10-minute cooldown -> skip server round-trip.
        assertTrue(
            BillingRepository.shouldSkipServerVerify(
                cachedUid = "u_1",
                uid = "u_1",
                lastVerifiedAtMs = baseTime,
                nowMs = baseTime + cooldown - 1_000L
            )
        )

        // At/past 10-minute cooldown -> refresh from server.
        assertFalse(
            BillingRepository.shouldSkipServerVerify(
                cachedUid = "u_1",
                uid = "u_1",
                lastVerifiedAtMs = baseTime,
                nowMs = baseTime + cooldown
            )
        )

        // Account switched -> never reuse previous account verification window.
        assertFalse(
            BillingRepository.shouldSkipServerVerify(
                cachedUid = "u_1",
                uid = "u_2",
                lastVerifiedAtMs = baseTime,
                nowMs = baseTime + 1_000L
            )
        )
    }
}
