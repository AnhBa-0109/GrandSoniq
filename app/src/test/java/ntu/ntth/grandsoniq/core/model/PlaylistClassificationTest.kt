package ntu.ntth.grandsoniq.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistClassificationTest {

    @Test
    fun `separates personal user playlists from AI and curated system playlists`() {
        val personal = Playlist(
            id = "pl_user_1",
            name = "Nhạc riêng",
            ownerId = "u1",
            category = "user",
            isPublic = true
        )
        val aiPublic = Playlist(
            id = "pl_ai_1",
            name = "Mix Chill AI",
            ownerId = "system",
            category = "ai",
            isPublic = true
        )
        val curatedPublic = Playlist(
            id = "pl_curated_1",
            name = "Top Hits",
            ownerId = "admin_1",
            category = "curated",
            isPublic = true
        )

        assertTrue(personal.isPersonalUserPlaylist)
        assertFalse(personal.isAiGeneratedPlaylist)
        assertFalse(personal.isSystemOrAiPlaylist)
        assertFalse(personal.isCuratedForHome)

        assertFalse(aiPublic.isPersonalUserPlaylist)
        assertTrue(aiPublic.isAiGeneratedPlaylist)
        assertTrue(aiPublic.isSystemOrAiPlaylist)
        assertTrue(aiPublic.isCuratedForHome)

        assertFalse(curatedPublic.isPersonalUserPlaylist)
        assertFalse(curatedPublic.isAiGeneratedPlaylist)
        assertTrue(curatedPublic.isSystemOrAiPlaylist)
        assertTrue(curatedPublic.isCuratedForHome)
    }
}
