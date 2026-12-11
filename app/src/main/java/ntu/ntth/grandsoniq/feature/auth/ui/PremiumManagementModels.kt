package ntu.ntth.grandsoniq.feature.auth.ui

import ntu.ntth.grandsoniq.core.auth.ListeningTier

internal const val PREMIUM_DURATION_DAYS = 30
private const val MillisPerDay = 24 * 60 * 60 * 1000L

internal data class PremiumTermStatus(val isActive: Boolean, val daysRemaining: Long?)

internal fun premiumTermStatus(
    effectiveTier: ListeningTier,
    premiumUntil: Long?,
    nowMs: Long
): PremiumTermStatus {
    val expiryInFuture = premiumUntil == null || premiumUntil > nowMs
    val isActive = effectiveTier == ListeningTier.PREMIUM && expiryInFuture
    val remainingDays = premiumUntil?.takeIf { isActive && it > nowMs }
        ?.let { (it - nowMs) / MillisPerDay }
    return PremiumTermStatus(isActive, remainingDays)
}

internal fun renewedPremiumUntil(premiumUntil: Long?, nowMs: Long): Long {
    // Keep this duration aligned with PREMIUM_DURATION_DAYS in the Vercel payment backend.
    return maxOf(premiumUntil ?: nowMs, nowMs) + PREMIUM_DURATION_DAYS * MillisPerDay
}
