package ntu.ntth.grandsoniq.feature.social.data

import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.PlaylistAccess
import org.junit.Assert.assertEquals
import org.junit.Test

class FriendProfilePlaylistFilterTest {

    private val ownerUid = "user_a"
    private val viewerUid = "user_b"

    private val publicPlaylist = Playlist(
        id = "pl_public",
        name = "Public Hits",
        ownerId = ownerUid,
        songIds = listOf("s_1", "s_2"),
        isPublic = true,
        friendsOnly = false,
        accessVersion = 1L
    )

    private val friendsPlaylist = Playlist(
        id = "pl_friends",
        name = "Friends Chill",
        ownerId = ownerUid,
        songIds = listOf("s_3"),
        isPublic = false,
        friendsOnly = true,
        accessVersion = 1L
    )

    private val limitedListenerPlaylist = Playlist(
        id = "pl_limited_listener",
        name = "Limited Listen Only",
        ownerId = ownerUid,
        songIds = listOf("s_4", "s_5"),
        isPublic = false,
        friendsOnly = false,
        accessVersion = 1L,
        memberRoles = mapOf(viewerUid to "listener")
    )

    private val limitedEditorPlaylist = Playlist(
        id = "pl_limited_editor",
        name = "Limited Co-op",
        ownerId = ownerUid,
        songIds = listOf("s_6"),
        isPublic = false,
        friendsOnly = false,
        accessVersion = 1L,
        memberRoles = mapOf(viewerUid to "editor")
    )

    private val limitedLegacyPlaylist = Playlist(
        id = "pl_limited_legacy",
        name = "Legacy Collab",
        ownerId = ownerUid,
        isPublic = false,
        friendsOnly = false,
        accessVersion = 0L,
        collaboratorIds = listOf(viewerUid)
    )

    private val limitedOtherUserPlaylist = Playlist(
        id = "pl_limited_other",
        name = "Shared With C Only",
        ownerId = ownerUid,
        isPublic = false,
        friendsOnly = false,
        accessVersion = 1L,
        memberRoles = mapOf("user_c" to "listener")
    )

    private val privatePlaylist = Playlist(
        id = "pl_private",
        name = "Private Vault",
        ownerId = ownerUid,
        isPublic = false,
        friendsOnly = false,
        accessVersion = 1L,
        memberRoles = emptyMap()
    )

    private val allPlaylists = listOf(
        publicPlaylist,
        friendsPlaylist,
        limitedListenerPlaylist,
        limitedEditorPlaylist,
        limitedLegacyPlaylist,
        limitedOtherUserPlaylist,
        privatePlaylist
    )

    @Test
    fun mutualFriendSeesPublicFriendsAndGrantedLimitedPlaylists() {
        val visible = filterProfilePlaylistsForViewer(
            playlists = allPlaylists,
            viewerUid = viewerUid,
            isMutualFriend = true
        )

        assertEquals(
            listOf(
                "pl_public",
                "pl_friends",
                "pl_limited_listener",
                "pl_limited_editor",
                "pl_limited_legacy"
            ),
            visible.map { it.id }
        )
    }

    @Test
    fun nonMutualViewerSeesPublicAndExplicitlyGrantedLimitedButNotFriends() {
        val visible = filterProfilePlaylistsForViewer(
            playlists = allPlaylists,
            viewerUid = viewerUid,
            isMutualFriend = false
        )

        assertEquals(
            listOf(
                "pl_public",
                "pl_limited_listener",
                "pl_limited_editor",
                "pl_limited_legacy"
            ),
            visible.map { it.id }
        )
    }

    @Test
    fun blankViewerSeesOnlyPublicPlaylists() {
        val visible = filterProfilePlaylistsForViewer(
            playlists = allPlaylists,
            viewerUid = "",
            isMutualFriend = false
        )

        assertEquals(listOf("pl_public"), visible.map { it.id })
    }

    @Test
    fun toFriendPlaylistPreservesPlaylistAccessAndLabels() {
        val mapped = listOf(publicPlaylist, friendsPlaylist, limitedListenerPlaylist)
            .map { it.toFriendPlaylist() }

        assertEquals(PlaylistAccess.PUBLIC, mapped[0].access)
        assertEquals(PlaylistAccess.PUBLIC.label, mapped[0].access.label)

        assertEquals(PlaylistAccess.FRIENDS, mapped[1].access)
        assertEquals(PlaylistAccess.FRIENDS.label, mapped[1].access.label)

        assertEquals(PlaylistAccess.LIMITED, mapped[2].access)
        assertEquals(PlaylistAccess.LIMITED.label, mapped[2].access.label)
        assertEquals(2, mapped[2].songCount)
    }
}
