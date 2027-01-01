package ntu.ntth.grandsoniq.feature.discover.domain

import ntu.ntth.grandsoniq.core.model.Album
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.ModerationStatus
import ntu.ntth.grandsoniq.core.model.Playlist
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

    @Test
    fun `penalizes early skipped tracks and boosts matching daypart mood`() {
        val skipped = song(
            id = "skipped-chill",
            genre = "Indie",
            genreID = "indie",
            artistIds = listOf("a1"),
            mood = "chill"
        )
        val eveningFit = song(
            id = "evening-fit",
            genre = "Indie",
            genreID = "indie",
            artistIds = listOf("a2"),
            mood = "ballad",
            bpm = 75
        )
        val dayMismatch = song(
            id = "day-mismatch",
            genre = "Indie",
            genreID = "indie",
            artistIds = listOf("a3"),
            mood = "workout",
            bpm = 140
        )
        val signals = HomePersonalizationSignals(
            weeklyGenrePlayCounts = mapOf("Indie" to 10),
            skippedSongIds = setOf("skipped-chill"),
            daypartSlot = DaypartSlot.EVENING
        )

        val picked = HomePersonalization.selectPersonalizedSongs(
            songs = listOf(skipped, dayMismatch, eveningFit),
            signals = signals,
            limit = 3
        )

        assertEquals("evening-fit", picked.first().id)
        assertEquals("skipped-chill", picked.last().id)
    }

    @Test
    fun `selectPersonalizedPlaylists excludes empty playlists and normalizes by tracklist length`() {
        val songA = song(id = "s_a", genre = "V-Pop", genreID = "vpop", artistIds = listOf("art_1"))
        val songB = song(id = "s_b", genre = "V-Pop", genreID = "vpop", artistIds = listOf("art_1"))
        val songC = song(id = "s_c", genre = "V-Pop", genreID = "vpop", artistIds = listOf("art_2"))
        val unrelated = (1..20).map { idx ->
            song(id = "u_$idx", genre = "Classical", genreID = "classic", artistIds = listOf("other_$idx"))
        }

        val emptyCurated = Playlist(
            id = "pl_empty",
            name = "Empty",
            category = "editorial",
            isPublic = true,
            songIds = emptyList()
        )
        val longWeak = Playlist(
            id = "pl_long_weak",
            name = "Long Weak",
            category = "editorial",
            isPublic = true,
            songIds = listOf("s_a") + unrelated.map { it.id }
        )
        val tightStrong = Playlist(
            id = "pl_tight_strong",
            name = "Tight Strong",
            category = "editorial",
            isPublic = true,
            songIds = listOf("s_a", "s_b", "s_c")
        )
        val signals = HomePersonalizationSignals(
            preferredArtistIds = setOf("art_1", "art_2"),
            favoriteSongIds = setOf("s_a", "s_b")
        )

        val picked = HomePersonalization.selectPersonalizedPlaylists(
            playlists = listOf(emptyCurated, longWeak, tightStrong),
            songs = listOf(songA, songB, songC) + unrelated,
            artists = listOf(Artist(id = "art_1", name = "Ca sĩ 1")),
            signals = signals,
            limit = 5
        )

        assertEquals(listOf("pl_tight_strong", "pl_long_weak"), picked.map { it.playlist.id })
    }

    @Test
    fun `selectPersonalizedArtistsWithReasons blends followed artists with similar exploration picks`() {
        val artists = (1..6).map { idx ->
            Artist(
                id = "followed_$idx",
                name = "Followed $idx",
                avatarUrl = "https://img/$idx.jpg",
                isVerified = true,
                followerCount = 100L
            )
        } + listOf(
            Artist(
                id = "similar_unfollowed",
                name = "Similar Star",
                avatarUrl = "https://img/sim.jpg",
                isVerified = true,
                followerCount = 5000L
            ),
            Artist(
                id = "top_played_unfollowed",
                name = "Heavy Loop",
                avatarUrl = "https://img/top.jpg",
                isVerified = true,
                followerCount = 3000L
            )
        )
        val songs = (1..6).map { idx ->
            song(id = "sf_$idx", genre = "Indie", genreID = "indie", artistIds = listOf("followed_$idx"))
        } + listOf(
            song(
                id = "ssim",
                genre = "Indie",
                genreID = "indie",
                artistIds = listOf("followed_1", "similar_unfollowed")
            ),
            song(
                id = "stop",
                genre = "Indie",
                genreID = "indie",
                artistIds = listOf("top_played_unfollowed")
            )
        )
        val signals = HomePersonalizationSignals(
            preferredArtistIds = (1..6).map { "followed_$it" }.toSet(),
            weeklyArtistPlayCounts = mapOf("top_played_unfollowed" to 8),
            weeklyGenrePlayCounts = mapOf("Indie" to 12)
        )

        val picked = HomePersonalization.selectPersonalizedArtistsWithReasons(
            artists = artists,
            songs = songs,
            signals = signals,
            limit = 6
        )

        val ids = picked.map { it.artist.id }
        assertEquals(6, ids.size)
        assertTrue("Expected unfollowed high-affinity/similar artists in mix: $ids", ids.any { !it.startsWith("followed_") })
        assertEquals(
            ArtistMatchReason.TOP_PLAYED,
            picked.first { it.artist.id == "top_played_unfollowed" }.reason
        )
    }

    @Test
    fun `selectPersonalizedAlbums excludes empty albums and favors recent popular hits in cold start`() {
        val now = 1_800_000_000_000L
        val oldBigSong = song(id = "old_1", genre = "Pop", genreID = "pop", artistIds = listOf("a_old"), playCount = 50L)
        val freshHitSong = song(id = "new_1", genre = "Pop", genreID = "pop", artistIds = listOf("a_new"), playCount = 50_000L)

        val emptyAlbum = Album(
            id = "alb_empty",
            title = "Empty Album",
            artistId = "a_new",
            songIds = emptyList(),
            releaseDate = now - 1_000L
        )
        val oldLargeAlbum = Album(
            id = "alb_old_large",
            title = "Old Archive",
            artistId = "a_old",
            coverUrl = "https://img/old.jpg",
            songIds = List(15) { "old_$it" },
            releaseDate = now - (500L * 86_400_000L)
        )
        val freshHotEp = Album(
            id = "alb_fresh_hot",
            title = "Fresh EP",
            artistId = "a_new",
            coverUrl = "https://img/new.jpg",
            songIds = listOf("new_1", "new_2", "new_3"),
            releaseDate = now - (5L * 86_400_000L)
        )

        val picked = HomePersonalization.selectPersonalizedAlbums(
            albums = listOf(emptyAlbum, oldLargeAlbum, freshHotEp),
            songs = listOf(oldBigSong, freshHitSong),
            signals = HomePersonalizationSignals(),
            limit = 5,
            nowMs = now
        )

        assertEquals(listOf("alb_fresh_hot", "alb_old_large"), picked.map { it.id })
    }

    private fun song(
        id: String,
        genre: String,
        genreID: String,
        artistIds: List<String>,
        playCount: Long = 100L,
        mood: String = "",
        bpm: Int? = null,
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
        mood = mood,
        bpm = bpm,
        playCount = playCount,
        moderationStatus = moderationStatus,
        createdAt = createdAt
    )
}
