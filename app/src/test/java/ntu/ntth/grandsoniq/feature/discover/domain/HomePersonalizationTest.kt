package ntu.ntth.grandsoniq.feature.discover.domain

import ntu.ntth.grandsoniq.core.model.ModerationStatus
import ntu.ntth.grandsoniq.core.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomePersonalizationTest {

    @Test
    fun `prioritizes unheard songs in frequently played genres over overplayed tracks`() {
        val recentPlayedRock = song(
            id = "rock-overplayed",
            genre = "Rock",
            genreID = "rock",
            artistIds = listOf("artist-rock-1"),
            playCount = 5000
        )
        val freshRock = song(
            id = "rock-fresh",
            genre = "Rock",
            genreID = "rock",
            artistIds = listOf("artist-rock-2"),
            playCount = 1200
        )
        val unrelatedEdm = song(
            id = "edm-1",
            genre = "EDM",
            genreID = "edm",
            artistIds = listOf("artist-edm"),
            playCount = 4000
        )

        val signals = HomePersonalizationSignals(
            recentSongIds = listOf("rock-overplayed"),
            recentPlayCounts = mapOf("rock-overplayed" to 6),
            signalReferenceSongs = listOf(recentPlayedRock)
        )

        val picked = HomePersonalization.selectPersonalizedSongs(
            songs = listOf(recentPlayedRock, unrelatedEdm, freshRock),
            signals = signals,
            limit = 3
        )

        assertEquals("rock-fresh", picked.first().id)
        assertTrue(picked.indexOfFirst { it.id == "rock-fresh" } < picked.indexOfFirst { it.id == "edm-1" })
    }

    @Test
    fun `filters out unapproved pending and rejected songs`() {
        val approved = song(
            id = "approved-pop",
            genre = "V-Pop",
            genreID = "vpop",
            artistIds = listOf("artist-1"),
            moderationStatus = ModerationStatus.APPROVED
        )
        val pending = song(
            id = "pending-pop",
            genre = "V-Pop",
            genreID = "vpop",
            artistIds = listOf("artist-1"),
            moderationStatus = ModerationStatus.PENDING
        )
        val rejected = song(
            id = "rejected-pop",
            genre = "V-Pop",
            genreID = "vpop",
            artistIds = listOf("artist-1"),
            moderationStatus = ModerationStatus.REJECTED
        )

        val signals = HomePersonalizationSignals(preferredArtistIds = setOf("artist-1"))

        val picked = HomePersonalization.selectPersonalizedSongs(
            songs = listOf(pending, rejected, approved),
            signals = signals,
            limit = 5
        )

        assertEquals(listOf("approved-pop"), picked.map { it.id })
    }

    @Test
    fun `diversifies recommendations across multiple liked genres`() {
        val popSongs = (1..5).map { idx ->
            song(
                id = "pop-$idx",
                genre = "Pop",
                genreID = "pop",
                artistIds = listOf("pop-artist-$idx"),
                playCount = 2000L - idx * 50
            )
        }
        val indieSongs = (1..3).map { idx ->
            song(
                id = "indie-$idx",
                genre = "Indie",
                genreID = "indie",
                artistIds = listOf("indie-artist-$idx"),
                playCount = 1800L - idx * 50
            )
        }
        val rnbSongs = (1..3).map { idx ->
            song(
                id = "rnb-$idx",
                genre = "R&B",
                genreID = "rnb",
                artistIds = listOf("rnb-artist-$idx"),
                playCount = 1700L - idx * 50
            )
        }

        val signals = HomePersonalizationSignals(
            weeklyGenrePlayCounts = mapOf(
                "Pop" to 12,
                "Indie" to 10,
                "R&B" to 9
            )
        )

        val picked = HomePersonalization.selectPersonalizedSongs(
            songs = popSongs + indieSongs + rnbSongs,
            signals = signals,
            limit = 6
        )

        val distinctGenres = picked.map { it.genreID }.distinct()
        assertEquals(6, picked.size)
        assertTrue("Expected at least 3 genres, got $distinctGenres", distinctGenres.size >= 3)
        assertTrue(picked.count { it.genreID == "pop" } <= 3)
    }

    @Test
    fun `handles cold start with popular diversified tracks and onboarding artist seeds`() {
        val coldCatalog = listOf(
            song(id = "p1", genre = "Pop", genreID = "pop", artistIds = listOf("a1"), playCount = 9000),
            song(id = "p2", genre = "Pop", genreID = "pop", artistIds = listOf("a2"), playCount = 8500),
            song(id = "p3", genre = "Pop", genreID = "pop", artistIds = listOf("a3"), playCount = 8000),
            song(id = "r1", genre = "Rock", genreID = "rock", artistIds = listOf("a4"), playCount = 7500),
            song(id = "l1", genre = "Lofi", genreID = "lofi", artistIds = listOf("a5"), playCount = 7000)
        )

        val coldPicked = HomePersonalization.selectPersonalizedSongs(
            songs = coldCatalog,
            signals = HomePersonalizationSignals(),
            limit = 4
        )
        assertEquals(4, coldPicked.size)
        assertTrue(coldPicked.map { it.genreID }.distinct().size >= 2)

        val onboardPicked = HomePersonalization.selectPersonalizedSongs(
            songs = coldCatalog,
            signals = HomePersonalizationSignals(preferredArtistIds = setOf("a5")),
            limit = 4
        )
        assertEquals("l1", onboardPicked.first().id)
    }

    @Test
    fun `dampens songs shown in previous recommendation batch`() {
        val s1 = song(id = "s1", genre = "Pop", genreID = "pop", artistIds = listOf("a1"), playCount = 3000)
        val s2 = song(id = "s2", genre = "Pop", genreID = "pop", artistIds = listOf("a2"), playCount = 2900)
        val signals = HomePersonalizationSignals(weeklyGenrePlayCounts = mapOf("Pop" to 8))

        val firstBatch = HomePersonalization.selectPersonalizedSongs(listOf(s1, s2), signals, limit = 2)
        val secondBatch = HomePersonalization.selectPersonalizedSongs(
            listOf(s1, s2),
            signals.copy(recentlyRecommendedIds = setOf(firstBatch.first().id)),
            limit = 2
        )

        assertNotEquals(firstBatch.first().id, secondBatch.first().id)
    }

    @Test
    fun `extractDiscoveryHints picks genres from signal reference songs absent from home batch`() {
        val refSong = song(
            id = "history-only-jazz",
            genre = "Jazz",
            genreID = "jazz",
            artistIds = listOf("artist-jazz")
        )
        val homeSong = song(
            id = "home-pop",
            genre = "Pop",
            genreID = "pop",
            artistIds = listOf("artist-pop")
        )
        val signals = HomePersonalizationSignals(
            recentSongIds = listOf("history-only-jazz"),
            recentPlayCounts = mapOf("history-only-jazz" to 5),
            signalReferenceSongs = listOf(refSong)
        )

        val hints = HomePersonalization.extractDiscoveryHints(listOf(homeSong), signals)

        assertTrue(hints.topGenreIds.contains("jazz"))
        assertTrue(hints.topArtistIds.contains("artist-jazz"))
        assertFalse(hints.topGenreIds.isEmpty())
    }

    private fun song(
        id: String,
        genre: String,
        genreID: String,
        artistIds: List<String>,
        playCount: Long = 100L,
        moderationStatus: ModerationStatus = ModerationStatus.APPROVED,
        createdAt: Long = 1_700_000_000_000L
    ): Song = Song(
        id = id,
        title = "Title $id",
        artistId = artistIds.firstOrNull().orEmpty(),
        artistIds = artistIds,
        artistName = artistIds.joinToString(", "),
        genre = genre,
        genreID = genreID,
        playCount = playCount,
        moderationStatus = moderationStatus,
        createdAt = createdAt
    )
}
