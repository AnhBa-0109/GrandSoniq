package ntu.ntth.grandsoniq.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CollaborativePlaylistPermissionTest {

    private fun sampleCollaborativePlaylist(isPublic: Boolean = false) = Playlist(
        id = "pl_1",
        name = "Chill Cùng Nhóm",
        ownerId = "owner_uid",
        ownerName = "Minh Anh",
        songIds = listOf("s1", "s2", "s3"),
        isPublic = isPublic,
        isCollaborative = true,
        collaboratorIds = listOf("editor_uid", "viewer_uid"),
        memberRoles = mapOf(
            "editor_uid" to "editor",
            "viewer_uid" to "viewer"
        ),
        version = 3L
    )

    @Test
    fun `owner has full permissions on public collaborative playlist and cannot share private playlist`() {
        val privatePl = sampleCollaborativePlaylist(isPublic = false)

        assertEquals(PlaylistRole.OWNER, PlaylistPermissionChecker.resolveRole(privatePl, "owner_uid"))
        PlaylistAction.entries
            .filter { it != PlaylistAction.SHARE_PLAYLIST }
            .forEach { action ->
                assertTrue(PlaylistPermissionChecker.canPerform(privatePl, "owner_uid", action))
            }
        assertFalse(PlaylistPermissionChecker.canPerform(privatePl, "owner_uid", PlaylistAction.SHARE_PLAYLIST))
        assertFalse(PlaylistPermissionChecker.canSharePlaylist(privatePl))

        val publicPl = sampleCollaborativePlaylist(isPublic = true)
        PlaylistAction.entries.forEach { action ->
            assertTrue(PlaylistPermissionChecker.canPerform(publicPl, "owner_uid", action))
        }
        assertTrue(PlaylistPermissionChecker.canSharePlaylist(publicPl))
        assertTrue(
            PlaylistPermissionChecker.canChangeMemberRole(
                privatePl,
                actorUid = "owner_uid",
                targetUid = "viewer_uid",
                newRole = PlaylistRole.EDITOR
            )
        )
        assertTrue(
            PlaylistPermissionChecker.canRemoveMember(
                privatePl,
                actorUid = "owner_uid",
                targetUid = "editor_uid"
            )
        )
    }

    @Test
    fun `editor can view and edit songs only, cannot delete or manage members`() {
        val pl = sampleCollaborativePlaylist()

        assertEquals(PlaylistRole.EDITOR, PlaylistPermissionChecker.resolveRole(pl, "editor_uid"))
        assertTrue(PlaylistPermissionChecker.canPerform(pl, "editor_uid", PlaylistAction.VIEW_AND_LISTEN))
        assertTrue(PlaylistPermissionChecker.canPerform(pl, "editor_uid", PlaylistAction.EDIT_SONGS))

        assertFalse(PlaylistPermissionChecker.canPerform(pl, "editor_uid", PlaylistAction.EDIT_METADATA))
        assertFalse(PlaylistPermissionChecker.canPerform(pl, "editor_uid", PlaylistAction.MANAGE_MEMBERS))
        assertFalse(PlaylistPermissionChecker.canPerform(pl, "editor_uid", PlaylistAction.DELETE_PLAYLIST))
    }

    @Test
    fun `viewer can listen even when private, cannot edit songs or manage members`() {
        val pl = sampleCollaborativePlaylist(isPublic = false)

        assertEquals(PlaylistRole.VIEWER, PlaylistPermissionChecker.resolveRole(pl, "viewer_uid"))
        assertTrue(PlaylistPermissionChecker.canPerform(pl, "viewer_uid", PlaylistAction.VIEW_AND_LISTEN))

        assertFalse(PlaylistPermissionChecker.canPerform(pl, "viewer_uid", PlaylistAction.EDIT_SONGS))
        assertFalse(PlaylistPermissionChecker.canPerform(pl, "viewer_uid", PlaylistAction.EDIT_METADATA))
        assertFalse(PlaylistPermissionChecker.canPerform(pl, "viewer_uid", PlaylistAction.MANAGE_MEMBERS))
        assertFalse(PlaylistPermissionChecker.canPerform(pl, "viewer_uid", PlaylistAction.DELETE_PLAYLIST))

        assertThrows(SecurityException::class.java) {
            PlaylistPermissionChecker.requireCanPerform(pl, "viewer_uid", PlaylistAction.EDIT_SONGS)
        }
    }

    @Test
    fun `members cannot self-upgrade role or assign owner role`() {
        val pl = sampleCollaborativePlaylist()

        // Viewer không thể tự nâng lên Editor hay Owner
        assertFalse(
            PlaylistPermissionChecker.canChangeMemberRole(
                pl,
                actorUid = "viewer_uid",
                targetUid = "viewer_uid",
                newRole = PlaylistRole.EDITOR
            )
        )
        assertFalse(
            PlaylistPermissionChecker.canChangeMemberRole(
                pl,
                actorUid = "editor_uid",
                targetUid = "editor_uid",
                newRole = PlaylistRole.OWNER
            )
        )
        // Kể cả Owner cũng không thể gán vai trò OWNER cho người khác qua memberRoles
        assertFalse(
            PlaylistPermissionChecker.canChangeMemberRole(
                pl,
                actorUid = "owner_uid",
                targetUid = "editor_uid",
                newRole = PlaylistRole.OWNER
            )
        )
        // Kẻ tấn công tự ghi "owner" vào memberRoles cũng bị từ chối quyền OWNER
        val spoofed = pl.copy(memberRoles = pl.memberRoles + ("attacker_uid" to "owner"))
        assertEquals(PlaylistRole.NONE, PlaylistPermissionChecker.resolveRole(spoofed, "attacker_uid"))
        assertFalse(PlaylistPermissionChecker.canPerform(spoofed, "attacker_uid", PlaylistAction.DELETE_PLAYLIST))
    }

    @Test
    fun `legacy collaborator without memberRoles defaults to editor while outsider respects public flag`() {
        val legacyPrivate = Playlist(
            id = "pl_legacy",
            ownerId = "owner_1",
            isPublic = false,
            isCollaborative = true,
            collaboratorIds = listOf("legacy_collab")
        )
        assertEquals(PlaylistRole.EDITOR, PlaylistPermissionChecker.resolveRole(legacyPrivate, "legacy_collab"))
        assertTrue(PlaylistPermissionChecker.canPerform(legacyPrivate, "legacy_collab", PlaylistAction.EDIT_SONGS))
        assertFalse(PlaylistPermissionChecker.canPerform(legacyPrivate, "stranger", PlaylistAction.VIEW_AND_LISTEN))

        val publicPl = legacyPrivate.copy(isPublic = true)
        assertTrue(PlaylistPermissionChecker.canPerform(publicPl, "stranger", PlaylistAction.VIEW_AND_LISTEN))
        assertFalse(PlaylistPermissionChecker.canPerform(publicPl, "stranger", PlaylistAction.EDIT_SONGS))
    }

    @Test
    fun `share permission follows public flag and personal playlists stay off home`() {
        val publicPersonal = Playlist(
            id = "pl_user_pub",
            name = "Nhạc Chill Của Tôi",
            ownerId = "u1",
            category = "user",
            isPublic = true
        )
        val privatePersonal = publicPersonal.copy(id = "pl_user_priv", isPublic = false)
        val blankCategoryPersonal = publicPersonal.copy(id = "pl_blank_cat", category = "")
        val curatedHome = Playlist(
            id = "pl_editorial",
            name = "Top Hits 2010",
            ownerName = "GrandSoniq",
            category = "mood",
            isPublic = true
        )

        assertTrue(publicPersonal.isPersonalUserPlaylist)
        assertFalse(publicPersonal.isCuratedForHome)
        assertTrue(PlaylistPermissionChecker.canSharePlaylist(publicPersonal))
        assertTrue(PlaylistPermissionChecker.canPerform(publicPersonal, "other_user", PlaylistAction.SHARE_PLAYLIST))

        assertTrue(privatePersonal.isPersonalUserPlaylist)
        assertFalse(privatePersonal.isCuratedForHome)
        assertFalse(PlaylistPermissionChecker.canSharePlaylist(privatePersonal))
        assertFalse(PlaylistPermissionChecker.canPerform(privatePersonal, "u1", PlaylistAction.SHARE_PLAYLIST))
        assertThrows(SecurityException::class.java) {
            PlaylistPermissionChecker.requireCanPerform(privatePersonal, "u1", PlaylistAction.SHARE_PLAYLIST)
        }

        assertTrue(blankCategoryPersonal.isPersonalUserPlaylist)
        assertFalse(blankCategoryPersonal.isCuratedForHome)

        assertFalse(curatedHome.isPersonalUserPlaylist)
        assertTrue(curatedHome.isCuratedForHome)
    }
}
