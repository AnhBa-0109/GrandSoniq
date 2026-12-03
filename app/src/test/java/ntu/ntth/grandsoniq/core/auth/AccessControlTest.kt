package ntu.ntth.grandsoniq.core.auth

import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessControlTest {

    private val nowMs = 1_800_000_000_000L

    @Test
    fun `guest account can play standard songs only and cannot download or manage library`() {
        assertEquals(ListeningTier.GUEST, PermissionChecker.resolveEffectiveTier(null, nowMs))
        assertTrue(PermissionChecker.check(null, AppPermission.STREAM_STANDARD, nowMs = nowMs).isAllowed)

        val download = PermissionChecker.check(null, AppPermission.DOWNLOAD_OFFLINE, nowMs = nowMs)
        assertTrue(download is PermissionCheckResult.Denied)
        assertEquals(PermissionDenialReason.UNAUTHENTICATED_GUEST, (download as PermissionCheckResult.Denied).reason)

        val playlist = PermissionChecker.check(null, AppPermission.MANAGE_PERSONAL_LIBRARY, nowMs = nowMs)
        assertTrue(playlist is PermissionCheckResult.Denied)
        assertEquals(PermissionDenialReason.UNAUTHENTICATED_GUEST, (playlist as PermissionCheckResult.Denied).reason)
    }

    @Test
    fun `free account can manage library but cannot access premium features`() {
        val freeUser = User(uid = "u_free", listeningTier = "free")

        assertTrue(PermissionChecker.check(freeUser, AppPermission.MANAGE_PERSONAL_LIBRARY, nowMs = nowMs).isAllowed)
        assertFalse(PermissionChecker.check(freeUser, AppPermission.PLAY_PREMIUM_SONGS, nowMs = nowMs).isAllowed)
        assertFalse(PermissionChecker.check(freeUser, AppPermission.STREAM_LOSSLESS, nowMs = nowMs).isAllowed)
        assertFalse(PermissionChecker.check(freeUser, AppPermission.DOWNLOAD_OFFLINE, nowMs = nowMs).isAllowed)
        assertFalse(PermissionChecker.check(freeUser, AppPermission.EDIT_PLATFORM_CATALOG, nowMs = nowMs).isAllowed)
    }

    @Test
    fun `active premium with artist role combines listening and artist permissions while denying admin`() {
        val artistPremium = User(
            uid = "u_artist_prem",
            listeningTier = "premium",
            isPremium = true,
            premiumUntil = nowMs + 86_400_000L,
            adminRoles = listOf("artist"),
            managedArtistIds = listOf("art_001")
        )

        assertEquals(ListeningTier.PREMIUM, PermissionChecker.resolveEffectiveTier(artistPremium, nowMs))
        assertTrue(PermissionChecker.check(artistPremium, AppPermission.DOWNLOAD_OFFLINE, nowMs = nowMs).isAllowed)
        assertTrue(PermissionChecker.check(artistPremium, AppPermission.STREAM_LOSSLESS, nowMs = nowMs).isAllowed)
        assertTrue(
            PermissionChecker.check(
                user = artistPremium,
                permission = AppPermission.MANAGE_OWN_ARTIST_CATALOG,
                targetArtistId = "art_001",
                nowMs = nowMs
            ).isAllowed
        )

        val otherArtist = PermissionChecker.check(
            user = artistPremium,
            permission = AppPermission.MANAGE_OWN_ARTIST_CATALOG,
            targetArtistId = "art_other",
            nowMs = nowMs
        )
        assertTrue(otherArtist is PermissionCheckResult.Denied)
        assertEquals(PermissionDenialReason.INSUFFICIENT_ROLE, (otherArtist as PermissionCheckResult.Denied).reason)

        assertFalse(PermissionChecker.check(artistPremium, AppPermission.MANAGE_USERS_AND_ROLES, nowMs = nowMs).isAllowed)
    }

    @Test
    fun `editor on free tier retains editor catalog permissions while premium features stay blocked`() {
        val editorFree = User(
            uid = "u_editor_free",
            listeningTier = "free",
            isPremium = false,
            adminRoles = listOf("editor")
        )

        assertTrue(PermissionChecker.check(editorFree, AppPermission.EDIT_PLATFORM_CATALOG, nowMs = nowMs).isAllowed)
        assertTrue(PermissionChecker.check(editorFree, AppPermission.MODERATE_COMMENTS, nowMs = nowMs).isAllowed)

        val lossless = PermissionChecker.check(editorFree, AppPermission.STREAM_LOSSLESS, nowMs = nowMs)
        assertTrue(lossless is PermissionCheckResult.Denied)
        assertEquals(PermissionDenialReason.PREMIUM_REQUIRED, (lossless as PermissionCheckResult.Denied).reason)
    }

    @Test
    fun `expired premium downgrades listening rights to free while keeping admin role separated`() {
        val expiredEditor = User(
            uid = "u_expired_editor",
            listeningTier = "premium",
            isPremium = true,
            premiumUntil = nowMs - 1_000L,
            adminRoles = listOf("editor")
        )

        assertTrue(PermissionChecker.isPremiumExpired(expiredEditor, nowMs))
        assertEquals(ListeningTier.FREE, PermissionChecker.resolveEffectiveTier(expiredEditor, nowMs))

        val download = PermissionChecker.check(expiredEditor, AppPermission.DOWNLOAD_OFFLINE, nowMs = nowMs)
        assertTrue(download is PermissionCheckResult.Denied)
        assertEquals(PermissionDenialReason.PREMIUM_EXPIRED, (download as PermissionCheckResult.Denied).reason)

        val premiumSongPlay = PermissionChecker.checkCanPlaySong(
            expiredEditor,
            Song(id = "s_vip", title = "VIP", isPremium = true),
            nowMs = nowMs
        )
        assertTrue(premiumSongPlay is PermissionCheckResult.Denied)
        assertEquals(PermissionDenialReason.PREMIUM_EXPIRED, (premiumSongPlay as PermissionCheckResult.Denied).reason)

        // Vai trò Editor vẫn hoạt động tách biệt dù gói nghe hết hạn
        assertTrue(PermissionChecker.check(expiredEditor, AppPermission.EDIT_PLATFORM_CATALOG, nowMs = nowMs).isAllowed)
    }

    @Test
    fun `locked account is denied for all listening, personal library, and admin actions`() {
        val lockedAdmin = User(
            uid = "u_locked",
            listeningTier = "premium",
            isPremium = true,
            adminRoles = listOf("admin", "editor"),
            accountStatus = "locked",
            lockReason = "Bất thường"
        )

        AppPermission.entries.forEach { permission ->
            val result = PermissionChecker.check(lockedAdmin, permission, nowMs = nowMs)
            assertTrue("Expected $permission to be denied for locked account", result is PermissionCheckResult.Denied)
            assertEquals(PermissionDenialReason.ACCOUNT_LOCKED, (result as PermissionCheckResult.Denied).reason)
        }
    }
}
