package ntu.ntth.grandsoniq.feature.governance.data

import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.SongArtistCredit
import ntu.ntth.grandsoniq.core.model.SongArtistRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistChartEntriesTest {

    @Test
    fun `computeArtistChartEntries filters artist songs and calculates rank deltas`() {
        val topSongs = listOf(
            Song(id = "s1", title = "Hit A", artistId = "artist_1", playCount = 5000),
            Song(id = "s_other", title = "Other Hit", artistId = "artist_2", playCount = 4000),
            Song(
                id = "s2",
                title = "Collab B",
                artistId = "artist_2",
                artistIds = listOf("artist_2", "artist_1"),
                playCount = 3000
            ),
            Song(
                id = "s3",
                title = "Credit C",
                artistId = "artist_3",
                artistCredits = listOf(
                    SongArtistCredit(artistId = "artist_3", role = SongArtistRole.MAIN, position = 1),
                    SongArtistCredit(artistId = "artist_1", role = SongArtistRole.PRODUCER, position = 2)
                ),
                playCount = 2000
            ),
            Song(id = "s4", title = "New Entry D", artistId = "artist_1", playCount = 1000)
        )
        val previousRanks = mapOf(
            "s1" to 4, // moved UP from #4 -> #1 (+3)
            "s2" to 3, // unchanged at #3 (0)
            "s3" to 2  // moved DOWN from #2 -> #4 (-2)
        )

        val entries = computeArtistChartEntries(
            topSongs = topSongs,
            artistIds = setOf("artist_1"),
            previousRanks = previousRanks
        )

        assertEquals(4, entries.size)

        assertEquals("s1", entries[0].song.id)
        assertEquals(1, entries[0].rank)
        assertEquals(4, entries[0].previousRank)
        assertEquals(3, entries[0].rankDelta)

        assertEquals("s2", entries[1].song.id)
        assertEquals(3, entries[1].rank)
        assertEquals(3, entries[1].previousRank)
        assertEquals(0, entries[1].rankDelta)

        assertEquals("s3", entries[2].song.id)
        assertEquals(4, entries[2].rank)
        assertEquals(2, entries[2].previousRank)
        assertEquals(-2, entries[2].rankDelta)

        assertEquals("s4", entries[3].song.id)
        assertEquals(5, entries[3].rank)
        assertNull(entries[3].previousRank)
        assertEquals(0, entries[3].rankDelta)
    }

    @Test
    fun `computeArtistChartEntries returns empty when artistIds or topSongs empty`() {
        val sampleSongs = listOf(Song(id = "s1", title = "A", artistId = "artist_1"))
        assertTrue(computeArtistChartEntries(emptyList(), setOf("artist_1"), emptyMap()).isEmpty())
        assertTrue(computeArtistChartEntries(sampleSongs, emptySet(), emptyMap()).isEmpty())
        assertTrue(computeArtistChartEntries(sampleSongs, setOf("  "), emptyMap()).isEmpty())
    }

    @Test
    fun `computeArtistChartEntries ignores non positive previous rank`() {
        val topSongs = listOf(Song(id = "s1", title = "A", artistId = "artist_1"))
        val entries = computeArtistChartEntries(
            topSongs = topSongs,
            artistIds = setOf("artist_1"),
            previousRanks = mapOf("s1" to 0)
        )
        assertEquals(1, entries.size)
        assertNull(entries[0].previousRank)
        assertEquals(0, entries[0].rankDelta)
    }
}
