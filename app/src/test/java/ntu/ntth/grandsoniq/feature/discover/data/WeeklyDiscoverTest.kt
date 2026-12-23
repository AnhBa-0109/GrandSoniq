package ntu.ntth.grandsoniq.feature.discover.data

import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.audio.availableAudioQualities
import ntu.ntth.grandsoniq.core.database.mapper.CatalogCacheCodec
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.WeeklyRank
import ntu.ntth.grandsoniq.feature.player.service.ListeningSession
import org.junit.Assert.*
import org.junit.Test

class WeeklyDiscoverTest {
    @Test fun chartCacheExpiresOneMinuteAfterEveryHour() {
        val noon = java.time.Instant.parse("2026-12-22T05:00:00Z").toEpochMilli()
        val midnight = noon + 12 * 3600000L
        for (boundary in listOf(noon, noon + 3600000L, midnight)) {
            assertEquals(60000L, untilNextChart(boundary))
            assertTrue(isChartFresh(boundary - 3540000L, boundary + 59999))
            assertFalse(isChartFresh(boundary - 1, boundary + 60000))
            assertEquals(3600000L, untilNextChart(boundary + 60000))
        }
        assertFalse(isChartFresh(null, noon))
        assertFalse(isChartFresh(noon + 1, noon))
    }


    @Test fun genreSongsKeepOnlyPlayableMatchesWithoutRanks() {
        val pop = Song(id = "a", genreID = "Pop", audioUrl = "a.mp3", weeklyRank = WeeklyRank(3, 1, "yesterday"))
        val other = pop.copy(id = "b", genreID = "rock")
        val pool = listOf(pop, other, pop, pop.copy(id = "c", audioUrl = ""))
        assertEquals(listOf(pop.copy(weeklyRank = null)), genreSongs(pool, "pop"))
        assertTrue(genreSongs(pool, "rap").isEmpty())
    }

    @Test fun genreSongsUseReleaseDateThenUploadDateEvenForOldAlphabeticalCache() {
        val song = Song(genreID = "pop", audioUrl = "track.mp3")
        val songs = listOf(
            song.copy(id = "old", title = "A", releaseAt = 10, createdAt = 99),
            song.copy(id = "unknown", title = "B"),
            song.copy(id = "upload", title = "C", createdAt = 40),
            song.copy(id = "future", title = "D", releaseAt = 101, createdAt = 90),
            song.copy(id = "early", title = "E", releaseAt = 100, createdAt = 20),
            song.copy(id = "latest", title = "Z", releaseAt = 100, createdAt = 30)
        )
        val cached = CatalogCacheCodec.decodeSongs(CatalogCacheCodec.encodeSongs(songs))
        val expected = listOf("latest", "early", "upload", "old", "unknown")
        assertEquals(expected, genreSongs(songs, "pop", now = 100).map { it.id })
        assertEquals(expected, genreSongs(cached, "pop", now = 100).map { it.id })
    }

    @Test fun countOnlyPlayingTimeOncePerSession() {
        val session = ListeningSession()
        fun event(ms: Long, play: Boolean, end: Boolean = false) =
            session.update(ms, "song", play, 90000, end)
        assertNull(event(0, true))
        assertNull(event(29000, false))
        assertNull(event(90000, true))
        assertEquals(1000L, session.remainingMs())
        assertEquals("song", event(91000, true))
        assertNull(event(94000, true, true))
        assertEquals("song", event(124000, true))
    }

    @Test fun skippedSongsDoNotCountAndShortTracksRequireCompletion() {
        val session = ListeningSession()
        assertNull(session.update(0, "a", true, 180000, false))
        assertNull(session.update(2000, "b", true, 10000, false))
        assertNull(session.update(11500, "a", true, 10000, false))
        assertEquals("a", session.update(21500, "b", true, 10000, true))
    }

    @Test fun showTenMostRecentlyPostedSongsEvenFromTheSameAlbum() {
        val now = 1800000000000L
        val posts = (1..14).map { Song(id = "s$it", createdAt = now - it,
            albumId = "same", artistId = "same", releaseAt = if (it == 1) now - 90L * 86400000 else 0L) }
        val extra = listOf(posts.first(), Song(id = "scheduled", createdAt = now, releaseAt = now + 1),
            Song(id = "future", createdAt = now + 1), Song(id = "unknown"))
        assertEquals(posts.take(10), selectReleases(posts.reversed() + extra, now))
        assertEquals(posts.take(2), selectReleases(posts.take(2), now))
    }

    @Test fun chartMetadataAndLosslessSurviveRoomPayload() {
        val song = Song(id = "one", title = "Song", audioUrl = "track.flac", releaseAt = 1700000000000L,
            weeklyRank = WeeklyRank(4, 7, "2026-12-22"), artistNames = listOf("An", "Bình"))
        val cached = CatalogCacheCodec.decodeSongs(CatalogCacheCodec.encodeSongs(listOf(song))).single()
        assertEquals(song.weeklyRank, cached.weeklyRank)
        assertEquals(song.releaseAt, cached.releaseAt)
        assertEquals(song.artistNames, cached.resolvedArtistNames())
        assertTrue(AudioQuality.LOSSLESS in cached.availableAudioQualities())
        assertFalse(AudioQuality.LOSSLESS in song.copy(audioUrl = "track.mp3").availableAudioQualities())
    }
}
