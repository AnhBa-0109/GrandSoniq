package ntu.ntth.grandsoniq.core.auth

import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessControlTest {

    private val nowMs = 1_800_000_000_000L
    private val customConfig = TierQuotaConfig(
        guestPreviewSeconds = 30,
        freeDailySkipLimit = 6,
        freeDailyAiPlaylistLimit = 2,
        premiumDailyAiPlaylistLimit = 20
    )

    @Test
    fun `guest can browse catalog and preview 30s only without library, download, or social`() {
        assertEquals(ListeningTier.GUEST, PermissionChecker.resolveEffectiveTier(null, nowMs))
        assertEquals(30_000L, PermissionChecker.resolvePreviewLimitMs(null, customConfig, nowMs))
        assertTrue(PermissionChecker.check(null, AppPermission.BROWSE_CATALOG, config = customConfig, nowMs = nowMs).isAllowed)
        assertTrue(PermissionChecker.check(null, AppPermission.STREAM_PREVIEW_30S, config = customConfig, nowMs = nowMs).isAllowed)

        val fullTrack = PermissionChecker.check(null, AppPermission.STREAM_FULL_TRACK, config = customConfig, nowMs = nowMs)
        assertTrue(fullTrack is PermissionCheckResult.Denied)
        assertEquals(PermissionDenialReason.PREVIEW_LIMIT_REACHED, (fullTrack as PermissionCheckResult.Denied).reason)

        listOf(
            AppPermission.DOWNLOAD_OFFLINE,
            AppPermission.MANAGE_PERSONAL_LIBRARY,
            AppPermission.SOCIAL_INTERACT,
            AppPermission.USE_BLEND,
            AppPermission.JOIN_LIVE_JAM,
            AppPermission.CREATE_LIVE_JAM,
            AppPermission.GENERATE_AI_PLAYLIST
        ).forEach { deniedPerm ->
            val res = PermissionChecker.check(null, deniedPerm, config = customConfig, nowMs = nowMs)
            assertTrue("$deniedPerm should be denied for guest", res is PermissionCheckResult.Denied)
            assertEquals(PermissionDenialReason.UNAUTHENTICATED_GUEST, (res as PermissionCheckResult.Denied).reason)
        }
    }

    @Test
    fun `free account allows standard quality, playlist, blend, join live jam, music dna, sync, but blocks high quality and create live jam`() {
        val freeUser = User(uid = "u_free", listeningTier = "free")

        assertNull(PermissionChecker.resolvePreviewLimitMs(freeUser, customConfig, nowMs))
        assertTrue(PermissionChecker.checkAudioQuality(freeUser, AudioQuality.NORMAL, customConfig, nowMs).isAllowed)
        assertFalse(PermissionChecker.checkAudioQuality(freeUser, AudioQuality.HIGH, customConfig, nowMs).isAllowed)
        assertFalse(PermissionChecker.checkAudioQuality(freeUser, AudioQuality.LOSSLESS, customConfig, nowMs).isAllowed)

        assertTrue(PermissionChecker.check(freeUser, AppPermission.MANAGE_PERSONAL_LIBRARY, config = customConfig, nowMs = nowMs).isAllowed)
        assertTrue(PermissionChecker.check(freeUser, AppPermission.IMPORT_PLAYLIST, config = customConfig, nowMs = nowMs).isAllowed)
        assertTrue(PermissionChecker.check(freeUser, AppPermission.SOCIAL_INTERACT, config = customConfig, nowMs = nowMs).isAllowed)
        assertTrue(PermissionChecker.check(freeUser, AppPermission.USE_BLEND, config = customConfig, nowMs = nowMs).isAllowed)
        assertTrue(PermissionChecker.check(freeUser, AppPermission.JOIN_LIVE_JAM, config = customConfig, nowMs = nowMs).isAllowed)
        assertTrue(PermissionChecker.check(freeUser, AppPermission.USE_MUSIC_DNA, config = customConfig, nowMs = nowMs).isAllowed)
        assertTrue(PermissionChecker.check(freeUser, AppPermission.MULTI_DEVICE_SYNC, config = customConfig, nowMs = nowMs).isAllowed)

        assertFalse(PermissionChecker.check(freeUser, AppPermission.CREATE_LIVE_JAM, config = customConfig, nowMs = nowMs).isAllowed)
        assertFalse(PermissionChecker.check(freeUser, AppPermission.DOWNLOAD_OFFLINE, config = customConfig, nowMs = nowMs).isAllowed)
    }

    @Test
    fun `free account respects daily skip limit and daily AI playlist limit from remote config`() {
        val freeUser = User(uid = "u_free_quota", listeningTier = "free")
        val today = DailyQuotaUsage.currentUtcDateKey(nowMs)

        val underLimitUsage = DailyQuotaUsage(dateKey = today, skipsUsed = 5, aiPlaylistsUsed = 1)
        assertTrue(PermissionChecker.check(freeUser, AppPermission.SKIP_SONG, config = customConfig, usage = underLimitUsage, nowMs = nowMs).isAllowed)
        assertTrue(PermissionChecker.check(freeUser, AppPermission.GENERATE_AI_PLAYLIST, config = customConfig, usage = underLimitUsage, nowMs = nowMs).isAllowed)

        val exhaustedUsage = DailyQuotaUsage(dateKey = today, skipsUsed = 6, aiPlaylistsUsed = 2)
        val skipDenied = PermissionChecker.check(freeUser, AppPermission.SKIP_SONG, config = customConfig, usage = exhaustedUsage, nowMs = nowMs)
        assertTrue(skipDenied is PermissionCheckResult.Denied)
        assertEquals(PermissionDenialReason.DAILY_QUOTA_EXCEEDED, (skipDenied as PermissionCheckResult.Denied).reason)

        val aiDenied = PermissionChecker.check(freeUser, AppPermission.GENERATE_AI_PLAYLIST, config = customConfig, usage = exhaustedUsage, nowMs = nowMs)
        assertTrue(aiDenied is PermissionCheckResult.Denied)
        assertEquals(PermissionDenialReason.DAILY_QUOTA_EXCEEDED, (aiDenied as PermissionCheckResult.Denied).reason)

        // Qua ngày mới (dateKey cũ != today) tự reset bộ đếm về 0
        val staleYesterdayUsage = DailyQuotaUsage(dateKey = "2020-01-01", skipsUsed = 99, aiPlaylistsUsed = 99)
        assertTrue(PermissionChecker.check(freeUser, AppPermission.SKIP_SONG, config = customConfig, usage = staleYesterdayUsage, nowMs = nowMs).isAllowed)
        assertTrue(PermissionChecker.check(freeUser, AppPermission.GENERATE_AI_PLAYLIST, config = customConfig, usage = staleYesterdayUsage, nowMs = nowMs).isAllowed)
    }

    @Test
    fun `active premium unlocks unlimited skips, high and lossless quality, offline download, create live jam, and higher AI quota`() {
        val artistPremium = User(
            uid = "u_artist_prem",
            listeningTier = "premium",
            isPremium = true,
            premiumUntil = nowMs + 86_400_000L,
            adminRoles = listOf(AdminRole.ARTIST),
            managedArtistIds = listOf("art_001")
        )
        val today = DailyQuotaUsage.currentUtcDateKey(nowMs)
        val heavyUsage = DailyQuotaUsage(dateKey = today, skipsUsed = 500, aiPlaylistsUsed = 5)

        assertEquals(ListeningTier.PREMIUM, PermissionChecker.resolveEffectiveTier(artistPremium, nowMs))
        assertTrue(PermissionChecker.checkAudioQuality(artistPremium, AudioQuality.HIGH, customConfig, nowMs).isAllowed)
        assertTrue(PermissionChecker.checkAudioQuality(artistPremium, AudioQuality.LOSSLESS, customConfig, nowMs).isAllowed)
        assertTrue(PermissionChecker.check(artistPremium, AppPermission.SKIP_SONG, config = customConfig, usage = heavyUsage, nowMs = nowMs).isAllowed)
        assertTrue(PermissionChecker.check(artistPremium, AppPermission.DOWNLOAD_OFFLINE, config = customConfig, usage = heavyUsage, nowMs = nowMs).isAllowed)
        assertTrue(PermissionChecker.check(artistPremium, AppPermission.CREATE_LIVE_JAM, config = customConfig, usage = heavyUsage, nowMs = nowMs).isAllowed)
        assertTrue(PermissionChecker.check(artistPremium, AppPermission.GENERATE_AI_PLAYLIST, config = customConfig, usage = heavyUsage, nowMs = nowMs).isAllowed)

        assertTrue(
            PermissionChecker.check(
                user = artistPremium,
                permission = AppPermission.MANAGE_OWN_ARTIST_CATALOG,
                targetArtistId = "art_001",
                config = customConfig,
                nowMs = nowMs
            ).isAllowed
        )
        assertFalse(PermissionChecker.check(artistPremium, AppPermission.MANAGE_USERS_AND_ROLES, config = customConfig, nowMs = nowMs).isAllowed)
    }

    @Test
    fun `expired premium automatically downgrades listening permissions and quotas to free while keeping admin role separated`() {
        val expiredEditor = User(
            uid = "u_expired_editor",
            listeningTier = "premium",
            isPremium = true,
            premiumUntil = nowMs - 1_000L,
            adminRoles = listOf(AdminRole.EDITOR)
        )
        val today = DailyQuotaUsage.currentUtcDateKey(nowMs)
        val freeExhaustedUsage = DailyQuotaUsage(dateKey = today, skipsUsed = 6, aiPlaylistsUsed = 2)

        assertTrue(PermissionChecker.isPremiumExpired(expiredEditor, nowMs))
        assertEquals(ListeningTier.FREE, PermissionChecker.resolveEffectiveTier(expiredEditor, nowMs))

        assertFalse(PermissionChecker.checkAudioQuality(expiredEditor, AudioQuality.HIGH, customConfig, nowMs).isAllowed)
        assertFalse(PermissionChecker.checkAudioQuality(expiredEditor, AudioQuality.LOSSLESS, customConfig, nowMs).isAllowed)
        assertFalse(PermissionChecker.check(expiredEditor, AppPermission.CREATE_LIVE_JAM, config = customConfig, nowMs = nowMs).isAllowed)

        val download = PermissionChecker.check(expiredEditor, AppPermission.DOWNLOAD_OFFLINE, config = customConfig, nowMs = nowMs)
        assertTrue(download is PermissionCheckResult.Denied)
        assertEquals(PermissionDenialReason.PREMIUM_EXPIRED, (download as PermissionCheckResult.Denied).reason)

        val skipAfterDowngrade = PermissionChecker.check(
            expiredEditor, AppPermission.SKIP_SONG, config = customConfig, usage = freeExhaustedUsage, nowMs = nowMs
        )
        assertTrue(skipAfterDowngrade is PermissionCheckResult.Denied)
        assertEquals(PermissionDenialReason.DAILY_QUOTA_EXCEEDED, (skipAfterDowngrade as PermissionCheckResult.Denied).reason)

        val premiumSongPlay = PermissionChecker.checkCanPlaySong(
            expiredEditor,
            Song(id = "s_vip", title = "VIP", isPremium = true),
            customConfig,
            nowMs
        )
        assertTrue(premiumSongPlay is PermissionCheckResult.Denied)
        assertEquals(PermissionDenialReason.PREMIUM_EXPIRED, (premiumSongPlay as PermissionCheckResult.Denied).reason)

        // Vai trò Editor vẫn hoạt động tách biệt
        assertTrue(PermissionChecker.check(expiredEditor, AppPermission.EDIT_PLATFORM_CATALOG, config = customConfig, nowMs = nowMs).isAllowed)
    }

    @Test
    fun `locked account is denied for all permissions`() {
        val lockedAdmin = User(
            uid = "u_locked",
            listeningTier = "premium",
            isPremium = true,
            adminRoles = listOf(AdminRole.ADMIN, AdminRole.EDITOR),
            accountStatus = "locked",
            lockReason = "Bất thường"
        )

        AppPermission.entries.forEach { permission ->
            val result = PermissionChecker.check(lockedAdmin, permission, config = customConfig, nowMs = nowMs)
            assertTrue("Expected $permission to be denied for locked account", result is PermissionCheckResult.Denied)
            assertEquals(PermissionDenialReason.ACCOUNT_LOCKED, (result as PermissionCheckResult.Denied).reason)
        }
    }

    @Test
    fun `least privilege enforces artist ownership and blocks editor from admin escalation`() {
        val artistOnly = User(
            uid = "u_art_only",
            listeningTier = "free",
            adminRoles = listOf(AdminRole.ARTIST),
            managedArtistIds = listOf("art_mine")
        )
        assertTrue(PermissionChecker.check(artistOnly, AppPermission.EDIT_OWN_ARTIST_PROFILE, "art_mine", customConfig, nowMs = nowMs).isAllowed)
        assertTrue(PermissionChecker.check(artistOnly, AppPermission.VIEW_OWN_ARTIST_ANALYTICS, "art_mine", customConfig, nowMs = nowMs).isAllowed)
        assertFalse(PermissionChecker.check(artistOnly, AppPermission.EDIT_OWN_ARTIST_PROFILE, "art_other", customConfig, nowMs = nowMs).isAllowed)
        assertFalse(PermissionChecker.check(artistOnly, AppPermission.REVIEW_SUBMISSIONS, config = customConfig, nowMs = nowMs).isAllowed)
        assertFalse(PermissionChecker.check(artistOnly, AppPermission.MANAGE_HOME_BANNERS, config = customConfig, nowMs = nowMs).isAllowed)

        val artistNoManagedIds = User(uid = "u_art_empty", listeningTier = "free", adminRoles = listOf(AdminRole.ARTIST))
        assertFalse(PermissionChecker.check(artistNoManagedIds, AppPermission.EDIT_OWN_ARTIST_PROFILE, "art_any", customConfig, nowMs = nowMs).isAllowed)

        val editorOnly = User(uid = "u_ed_only", listeningTier = "free", adminRoles = listOf(AdminRole.EDITOR))
        assertTrue(PermissionChecker.check(editorOnly, AppPermission.EDIT_ANY_ARTIST_PROFILE, "art_any", customConfig, nowMs = nowMs).isAllowed)
        assertTrue(PermissionChecker.check(editorOnly, AppPermission.REVIEW_SUBMISSIONS, config = customConfig, nowMs = nowMs).isAllowed)
        assertTrue(PermissionChecker.check(editorOnly, AppPermission.MANAGE_EDITORIAL_PLAYLISTS, config = customConfig, nowMs = nowMs).isAllowed)
        assertTrue(PermissionChecker.check(editorOnly, AppPermission.MANAGE_HOME_BANNERS, config = customConfig, nowMs = nowMs).isAllowed)
        assertTrue(PermissionChecker.check(editorOnly, AppPermission.REMOVE_VIOLATING_CONTENT, config = customConfig, nowMs = nowMs).isAllowed)
        assertTrue(PermissionChecker.check(editorOnly, AppPermission.HANDLE_USER_REPORTS, config = customConfig, nowMs = nowMs).isAllowed)

        // Editor KHÔNG được thực hiện quyền Admin
        listOf(
            AppPermission.LOCK_UNLOCK_ACCOUNTS,
            AppPermission.ASSIGN_REVOKE_ROLES,
            AppPermission.CONFIGURE_TIER_QUOTAS,
            AppPermission.VIEW_AUDIT_LOGS,
            AppPermission.MANAGE_USERS_AND_ROLES
        ).forEach { adminPerm ->
            val denied = PermissionChecker.check(editorOnly, adminPerm, config = customConfig, nowMs = nowMs)
            assertTrue("Editor must be denied for $adminPerm", denied is PermissionCheckResult.Denied)
            assertEquals(PermissionDenialReason.INSUFFICIENT_ROLE, (denied as PermissionCheckResult.Denied).reason)
        }

        val admin = User(uid = "u_admin", listeningTier = "premium", adminRoles = listOf(AdminRole.ADMIN))
        AppPermission.entries.forEach { perm ->
            assertTrue("Admin should be allowed for $perm", PermissionChecker.check(admin, perm, "art_any", customConfig, nowMs = nowMs).isAllowed)
        }
    }
}
