package ntu.ntth.grandsoniq.core.model

import ntu.ntth.grandsoniq.core.network.mapToPlaylist
import org.junit.Assert.*
import org.junit.Test

class PlaylistAccessTest {
    private val privateList = Playlist(id = "p", ownerId = "a", isPublic = false,
        memberRoles = mapOf("a" to "owner"))

    @Test fun ownerLinkAloneDoesNotMakeAListShared() {
        assertEquals(PlaylistAccess.PRIVATE, privateList.access)
        val limited = privateList.copy(memberRoles = mapOf("b" to "listener"))
        assertEquals(PlaylistAccess.LIMITED, limited.access)
        assertEquals(PlaylistAccess.PUBLIC, limited.copy(isPublic = true).access)
        assertFalse(PlaylistPermissionChecker.canSharePlaylist(limited))
    }

    @Test fun explicitListenerOverridesLegacyEditorFallback() {
        val list = privateList.copy(memberRoles = mapOf("b" to "listener"), collaboratorIds = listOf("b"))
        for (action in PlaylistAction.entries) {
            assertEquals(action == PlaylistAction.VIEW_AND_LISTEN,
                PlaylistPermissionChecker.canPerform(list, "b", action))
        }
        assertFalse(PlaylistPermissionChecker.canPerform(list, "c", PlaylistAction.VIEW_AND_LISTEN))
        assertTrue(PlaylistPermissionChecker.canChangeMemberRole(list, "a", "b", PlaylistRole.LISTENER))
        assertFalse(PlaylistPermissionChecker.canChangeMemberRole(list, "b", "b", PlaylistRole.EDITOR))
    }

    @Test fun revokedLegacyMemberIsNotRestoredByMapper() {
        val fields = mapOf("ownerId" to "a", "isPublic" to false, "members" to mapOf("b" to "editor"),
            "collaboratorIds" to listOf("b"))
        assertEquals(PlaylistAccess.LIMITED, mapToPlaylist("p", fields).access)
        val revoked = mapToPlaylist("p", fields + ("access_version" to 2L))
        assertEquals(PlaylistAccess.PRIVATE, revoked.access)
        assertEquals(PlaylistRole.NONE, PlaylistPermissionChecker.resolveRole(revoked, "b"))
    }

    @Test fun friendsDoNotInheritAnOldRoleOrAPublicLink() {
        val playlist = mapToPlaylist("p", mapOf("owner_id" to "a", "is_public" to false,
            "friends_only" to true, "member_roles" to mapOf("b" to "editor")))
        assertEquals(PlaylistAccess.FRIENDS, playlist.access)
        assertFalse(PlaylistPermissionChecker.canPerform(playlist, "b", PlaylistAction.EDIT_SONGS))
        assertFalse(PlaylistPermissionChecker.canSharePlaylist(playlist))
        assertTrue(PlaylistPermissionChecker.canPerform(playlist, "a", PlaylistAction.EDIT_METADATA))
        assertTrue(runCatching { PlaylistAccessChange(PlaylistAccess.FRIENDS,
            mapOf("b" to PlaylistRole.EDITOR)) }.isFailure)
    }

    @Test fun onlyPublicModeCreatesAPublicPlaylist() {
        PlaylistAccess.entries.forEach { mode ->
            val grants = if (mode == PlaylistAccess.LIMITED) mapOf("b" to PlaylistRole.LISTENER) else emptyMap()
            assertEquals(mode == PlaylistAccess.PUBLIC, PlaylistAccessChange(mode, grants).isPublic)
        }
    }

    @Test fun invalidGrantCombinationsAreRejected() {
        val grants = mapOf("b" to PlaylistRole.LISTENER)
        assertTrue(runCatching { PlaylistAccessChange(PlaylistAccess.PRIVATE, grants) }.isFailure)
        assertTrue(runCatching { PlaylistAccessChange(PlaylistAccess.LIMITED, emptyMap()) }.isFailure)
        assertTrue(runCatching { PlaylistAccessChange(PlaylistAccess.LIMITED,
            mapOf("b" to PlaylistRole.OWNER)) }.isFailure)
    }
}
