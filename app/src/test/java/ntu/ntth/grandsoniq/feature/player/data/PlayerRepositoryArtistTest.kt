package ntu.ntth.grandsoniq.feature.player.data

import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerRepositoryArtistTest {

    @Test
    fun `mergeResolvedArtists preserves multi-artist order and uses cached Firestore profiles`() {
        val song = Song(
            id = "song_1",
            title = "Collab Track",
            artistIds = listOf("art_1", "art_2"),
            artistNames = listOf("Sơn Tùng M-TP", "HIEUTHUHAI")
        )
        val cached = mapOf(
            "art_1" to Artist(
                id = "art_1",
                name = "Sơn Tùng M-TP Official",
                avatarUrl = "https://cdn.example.com/art1.jpg",
                followerCount = 500_000L,
                isVerified = true
            ),
            "art_2" to Artist(
                id = "art_2",
                name = "",
                avatarUrl = "",
                followerCount = 120_000L,
                isVerified = false
            )
        )

        val merged = PlayerRepositoryImpl.mergeResolvedArtists(song, cached)

        assertEquals(2, merged.size)
        assertEquals("art_1", merged[0].id)
        assertEquals("Sơn Tùng M-TP Official", merged[0].name)
        assertEquals("https://cdn.example.com/art1.jpg", merged[0].avatarUrl)
        assertTrue(merged[0].isVerified)

        // Blank Firestore name falls back to song.artistNames entry; blank avatar stays empty safely.
        assertEquals("art_2", merged[1].id)
        assertEquals("HIEUTHUHAI", merged[1].name)
        assertEquals("", merged[1].avatarUrl)
        assertEquals(120_000L, merged[1].followerCount)
    }

    @Test
    fun `mergeResolvedArtists handles missing artist docs and legacy name-only songs`() {
        val missingDocSong = Song(
            id = "song_2",
            artistId = "missing_art",
            artistName = "Bùi Công Nam"
        )
        val missingMerged = PlayerRepositoryImpl.mergeResolvedArtists(missingDocSong, emptyMap())
        assertEquals(1, missingMerged.size)
        assertEquals("missing_art", missingMerged[0].id)
        assertEquals("Bùi Công Nam", missingMerged[0].name)
        assertEquals("", missingMerged[0].avatarUrl)

        val nameOnlySong = Song(
            id = "song_3",
            artistName = "JustaTee, Phương Ly"
        )
        val nameOnlyMerged = PlayerRepositoryImpl.mergeResolvedArtists(nameOnlySong, emptyMap())
        assertEquals(2, nameOnlyMerged.size)
        assertEquals("", nameOnlyMerged[0].id)
        assertEquals("JustaTee", nameOnlyMerged[0].name)
        assertEquals("", nameOnlyMerged[1].id)
        assertEquals("Phương Ly", nameOnlyMerged[1].name)
    }
}
