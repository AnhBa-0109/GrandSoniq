package ntu.ntth.grandsoniq.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import ntu.ntth.grandsoniq.core.auth.OfflinePlaybackResult

class SongPlaybackAvailabilityTest {
    @Test
    fun `online songs are available whether downloaded or not`() {
        assertEquals(
            SongPlaybackAvailability.AVAILABLE,
            resolveSongPlaybackAvailability(true, false, OfflinePlaybackResult.PremiumExpired)
        )
        assertEquals(
            SongPlaybackAvailability.AVAILABLE,
            resolveSongPlaybackAvailability(true, true, OfflinePlaybackResult.PremiumExpired)
        )
    }

    @Test
    fun `offline non downloaded song needs network`() {
        assertEquals(
            SongPlaybackAvailability.NEEDS_NETWORK,
            resolveSongPlaybackAvailability(false, false, OfflinePlaybackResult.Allowed)
        )
    }

    @Test
    fun `offline downloaded song requires allowed premium cache`() {
        assertEquals(
            SongPlaybackAvailability.AVAILABLE,
            resolveSongPlaybackAvailability(false, true, OfflinePlaybackResult.Allowed)
        )
        assertEquals(
            SongPlaybackAvailability.PERMISSION_LOCKED,
            resolveSongPlaybackAvailability(false, true, OfflinePlaybackResult.PremiumExpired)
        )
        assertEquals(
            SongPlaybackAvailability.PERMISSION_LOCKED,
            resolveSongPlaybackAvailability(false, true, null)
        )
    }
}
