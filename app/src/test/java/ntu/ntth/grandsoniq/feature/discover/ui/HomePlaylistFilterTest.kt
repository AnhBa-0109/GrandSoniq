package ntu.ntth.grandsoniq.feature.discover.ui

import ntu.ntth.grandsoniq.core.model.Playlist
import org.junit.Assert.assertEquals
import org.junit.Test

class HomePlaylistFilterTest {

    @Test
    fun `selectFeaturedPlaylists excludes user personal and private playlists`() {
        val personalPublic = Playlist(
            id = "pl_user_pub",
            name = "Playlist cá nhân công khai",
            ownerId = "u_1",
            category = "user",
            isPublic = true,
            songIds = listOf("s1", "s2", "s3")
        )
        val personalPrivate = Playlist(
            id = "pl_user_priv",
            name = "Playlist cá nhân riêng tư",
            ownerId = "u_1",
            category = "user",
            isPublic = false,
            songIds = listOf("s1")
        )
        val curatedPrivate = Playlist(
            id = "pl_editorial_priv",
            name = "Editorial nháp",
            ownerName = "GrandSoniq",
            category = "mood",
            isPublic = false,
            songIds = listOf("s1")
        )
        val curatedPublic = Playlist(
            id = "pl_editorial_pub",
            name = "Nhạc Việt 2010",
            ownerName = "GrandSoniq",
            category = "mood",
            isPublic = true,
            songIds = listOf("s1", "s2")
        )
        val curatedEmpty = Playlist(
            id = "pl_editorial_empty",
            name = "Editorial Rỗng",
            ownerName = "GrandSoniq",
            category = "editorial",
            isPublic = true,
            songIds = emptyList()
        )

        val result = selectFeaturedPlaylists(
            listOf(personalPublic, personalPrivate, curatedPrivate, curatedPublic, curatedEmpty)
        )

        assertEquals(listOf("pl_editorial_pub"), result.map { it.id })
    }
}
