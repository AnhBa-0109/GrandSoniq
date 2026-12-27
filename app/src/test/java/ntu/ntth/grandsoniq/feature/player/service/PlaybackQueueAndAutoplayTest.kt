package ntu.ntth.grandsoniq.feature.player.service

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.audio.SleepTimerManager
import ntu.ntth.grandsoniq.core.auth.PermissionCheckResult
import ntu.ntth.grandsoniq.core.auth.PermissionDenialReason
import ntu.ntth.grandsoniq.core.model.AudioUrls
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.feature.player.data.PlayerRepositoryImpl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackQueueAndAutoplayTest {

    private class RecordingBridge : MediaPlaybackBridge {
        var bridgeListener: MediaPlaybackBridge.Listener? = null
        var loadedSong: Song? = null
        var loadedUrl: String = ""
        var preparedNextSong: Song? = null
        var preparedNextUrl: String? = null
        var clearPreparedNextCount: Int = 0
        var stopCount: Int = 0
        var loadCount: Int = 0
        var demoAdLoadCount: Int = 0

        override fun setListener(listener: MediaPlaybackBridge.Listener?) {
            this.bridgeListener = listener
        }

        override fun loadAndPlay(song: Song, audioUrl: String, startPositionMs: Long, playWhenReady: Boolean) {
            loadCount += 1
            loadedSong = song
            loadedUrl = audioUrl
            bridgeListener?.onPlaybackStateChanged(
                isPlaying = playWhenReady,
                isBuffering = false,
                currentPositionMs = startPositionMs,
                durationMs = song.duration
            )
        }

        override fun loadAndPlayDemoAd(): Boolean {
            demoAdLoadCount++
            return true
        }

        override fun prepareNext(song: Song, audioUrl: String) {
            preparedNextSong = song
            preparedNextUrl = audioUrl
        }

        override fun clearPreparedNext() {
            preparedNextSong = null
            preparedNextUrl = null
            clearPreparedNextCount += 1
        }

        override fun play() {
            bridgeListener?.onPlaybackStateChanged(true, false, 0L, 180_000L)
        }

        override fun pause() {
            bridgeListener?.onPlaybackStateChanged(false, false, 0L, 180_000L)
        }

        override fun seekTo(positionMs: Long) {}

        override fun stop() {
            stopCount += 1
        }
    }

    private fun sampleSong(
        id: String,
        title: String = "Song $id",
        genre: String = "V-Pop",
        artistId: String = "art_1",
        mood: String = "Chill",
        playCount: Long = 100L
    ): Song = Song(
        id = id,
        title = title,
        artistId = artistId,
        artistName = "Artist $artistId",
        genre = genre,
        mood = mood,
        playCount = playCount,
        duration = 200_000L,
        audioUrl = "https://cdn/$id.mp3",
        audioUrls = AudioUrls(
            normal = "https://cdn/${id}_128.mp3",
            high = "https://cdn/${id}_320.mp3",
            lossless = "https://cdn/${id}_flac.flac"
        )
    )

    @Test
    fun `moveQueueItem reorders tracks and shifts currentIndex accurately`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val bridge = RecordingBridge()
        val ctrl = PlaybackController(bridge, SleepTimerManager(scope), scope)

        val s1 = sampleSong("s1")
        val s2 = sampleSong("s2")
        val s3 = sampleSong("s3")
        ctrl.playSong(s2, queue = listOf(s1, s2, s3), sourceTitle = "Queue")
        assertEquals(1, ctrl.snapshot.value.currentIndex)

        // Move currently playing track (1) -> index 0
        ctrl.moveQueueItem(fromIndex = 1, toIndex = 0)
        assertEquals(listOf("s2", "s1", "s3"), ctrl.snapshot.value.queue.map { it.id })
        assertEquals(0, ctrl.snapshot.value.currentIndex)

        // Move item after current (2 -> 1), current stays at 0
        ctrl.moveQueueItem(fromIndex = 2, toIndex = 1)
        assertEquals(listOf("s2", "s3", "s1"), ctrl.snapshot.value.queue.map { it.id })
        assertEquals(0, ctrl.snapshot.value.currentIndex)

        // Invalid move does nothing
        ctrl.moveQueueItem(fromIndex = -1, toIndex = 5)
        assertEquals(listOf("s2", "s3", "s1"), ctrl.snapshot.value.queue.map { it.id })
        scope.cancel()
    }

    @Test
    fun `onTrackEnded triggers autoplayResolver when enabled and filters blocked or duplicate tracks`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val bridge = RecordingBridge()
        val ctrl = PlaybackController(bridge, SleepTimerManager(scope), scope)

        val s1 = sampleSong("s1")
        val blocked = sampleSong("s_blocked")
        val similar = sampleSong("s_sim")
        ctrl.songPermissionGate = { candidate ->
            if (candidate.id == "s_blocked") {
                PermissionCheckResult.Denied(
                    PermissionDenialReason.PREMIUM_REQUIRED,
                    "VIP only"
                )
            } else {
                PermissionCheckResult.Allowed
            }
        }
        ctrl.autoplayResolver = { _, excludeIds ->
            // Returns already-queued s1, denied s_blocked, and valid s_sim
            listOf(s1, blocked, similar).filter { it.id !in excludeIds || it.id == "s1" }
        }

        ctrl.playSong(s1, queue = listOf(s1))
        ctrl.setAutoplayEnabled(true)
        bridge.bridgeListener?.onTrackEnded()
        delay(50)

        assertEquals(listOf("s1", "s_sim"), ctrl.snapshot.value.queue.map { it.id })
        assertEquals("s_sim", ctrl.snapshot.value.currentSong?.id)
        assertTrue(ctrl.snapshot.value.isPlaying)

        // When autoplay is disabled, track ending at queue end stops instead
        ctrl.setAutoplayEnabled(false)
        bridge.bridgeListener?.onTrackEnded()
        assertFalse(ctrl.snapshot.value.isPlaying)
        scope.cancel()
    }

    @Test
    fun `early next shares the pending suggestion request and advances only once`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val ctrl = PlaybackController(RecordingBridge(), SleepTimerManager(scope), scope)
            val result = kotlinx.coroutines.CompletableDeferred<List<Song>>()
            var requests = 0
            var skips = 0
            ctrl.autoplayResolver = { _, _ ->
                requests++
                result.await()
            }
            ctrl.skipPermissionGate = {
                skips++
                PermissionCheckResult.Allowed
            }
            val first = sampleSong("first")
            ctrl.playSong(first)
            ctrl.skipNext()
            ctrl.skipNext()
            assertEquals("first", ctrl.snapshot.value.currentSong?.id)
            result.complete(listOf(first, sampleSong("b"), sampleSong("c")))
            assertEquals(1, requests)
            assertEquals(1, skips)
            assertEquals("b", ctrl.snapshot.value.currentSong?.id)
            assertEquals(setOf("b", "c"), ctrl.snapshot.value.autoplaySongIds)
            ctrl.setAutoplayEnabled(false)
            assertEquals(listOf("first", "b"), ctrl.snapshot.value.queue.map { it.id })
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `dataSaver caps active streaming URL to NORMAL without overwriting preferred quality`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val bridge = RecordingBridge()
        val ctrl = PlaybackController(bridge, SleepTimerManager(scope), scope)

        val song = sampleSong("hq")
        ctrl.restorePlaybackPreferences(
            repeatModeKey = "all",
            isShuffle = true,
            autoplayEnabled = true,
            audioQuality = AudioQuality.LOSSLESS,
            dataSaverEnabled = false
        )
        ctrl.playSong(song)
        assertEquals("https://cdn/hq_flac.flac", bridge.loadedUrl)
        assertEquals(RepeatMode.ALL, ctrl.snapshot.value.repeatMode)
        assertTrue(ctrl.snapshot.value.isShuffle)

        ctrl.setDataSaverEnabled(true)
        assertEquals(AudioQuality.LOSSLESS, ctrl.snapshot.value.audioQuality)
        assertEquals(AudioQuality.NORMAL, ctrl.snapshot.value.effectiveStreamQuality)
        assertEquals("https://cdn/hq_128.mp3", bridge.loadedUrl)

        ctrl.setDataSaverEnabled(false)
        assertEquals("https://cdn/hq_flac.flac", bridge.loadedUrl)
        scope.cancel()
    }

    @Test
    fun `gapless preloads next item only in linear queue and handles auto transition`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val bridge = RecordingBridge()
        val ctrl = PlaybackController(bridge, SleepTimerManager(scope), scope)

        val s1 = sampleSong("s1")
        val s2 = sampleSong("s2")
        ctrl.playSong(s1, queue = listOf(s1, s2))
        delay(30)
        assertEquals("s2", bridge.preparedNextSong?.id)

        // Auto transition advances currentSong cleanly without reload flicker
        bridge.bridgeListener?.onAutoTransitionToPreparedNext("s2", 0L, 200_000L)
        assertEquals("s2", ctrl.snapshot.value.currentSong?.id)
        assertEquals(1, ctrl.snapshot.value.currentIndex)

        // Last track in OFF repeat has nothing to preload
        delay(30)
        assertNull(bridge.preparedNextSong)
        assertTrue(bridge.clearPreparedNextCount > 0)
        scope.cancel()
    }

    @Test
    fun `first natural completion starts an ad that continues after leaving now playing`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val bridge = RecordingBridge()
            val ctrl = PlaybackController(bridge, SleepTimerManager(scope), scope)
            ctrl.freeAdAccountIdProvider = { "free-user" }
            ctrl.setNowPlayingVisible(true)
            val queue = (1..2).map { sampleSong("s$it") }
            ctrl.playSong(queue.first(), queue)

            assertNull(bridge.preparedNextSong)

            ctrl.onTrackEnded()
            assertEquals(1, bridge.demoAdLoadCount)
            assertEquals("s1", ctrl.snapshot.value.currentSong?.id)
            assertTrue(ctrl.snapshot.value.isDemoAdPlaying)
            val songPosition = ctrl.snapshot.value.currentPositionMs
            val songDuration = ctrl.snapshot.value.durationMs
            ctrl.onPlaybackStateChanged(true, false, 1_000L, 8_000L)
            ctrl.onPositionTick(2_500L, 8_000L)
            assertEquals(2_500L, ctrl.snapshot.value.demoAdPositionMs)
            assertEquals(8_000L, ctrl.snapshot.value.demoAdDurationMs)
            assertEquals(songPosition, ctrl.snapshot.value.currentPositionMs)
            assertEquals(songDuration, ctrl.snapshot.value.durationMs)

            ctrl.setNowPlayingVisible(false)
            assertTrue(ctrl.snapshot.value.isDemoAdPlaying)
            ctrl.onTrackEnded()
            assertFalse(ctrl.snapshot.value.isDemoAdPlaying)
            assertEquals("s2", bridge.loadedSong?.id)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `switching from premium to free intercepts an already prepared automatic transition`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val bridge = RecordingBridge()
            var freeAccount: String? = null
            val ctrl = PlaybackController(bridge, SleepTimerManager(scope), scope)
            ctrl.freeAdAccountIdProvider = { freeAccount }
            ctrl.setNowPlayingVisible(true)
            val queue = (1..2).map { sampleSong("s$it") }
            ctrl.playSong(queue.first(), queue)
            assertEquals("s2", bridge.preparedNextSong?.id)

            freeAccount = "free-user"
            ctrl.onAutoTransitionToPreparedNext("s2", 0L, 180_000L)
            assertEquals(1, bridge.demoAdLoadCount)
            assertTrue(ctrl.snapshot.value.isDemoAdPlaying)
            assertEquals("s1", ctrl.snapshot.value.currentSong?.id)

            ctrl.onTrackEnded()
            assertFalse(ctrl.snapshot.value.isDemoAdPlaying)
            assertEquals("s2", bridge.loadedSong?.id)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `manual skip and background completion do not start ads and an ad error advances the queue`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val bridge = RecordingBridge()
            val ctrl = PlaybackController(bridge, SleepTimerManager(scope), scope)
            ctrl.freeAdAccountIdProvider = { "free-user" }
            ctrl.setNowPlayingVisible(true)
            val queue = (1..4).map { sampleSong("s$it") }
            ctrl.playSong(queue.first(), queue)

            ctrl.skipNext()
            assertEquals(0, bridge.demoAdLoadCount)
            assertEquals("s2", bridge.loadedSong?.id)
            ctrl.setNowPlayingVisible(false)
            ctrl.onTrackEnded()
            assertEquals(0, bridge.demoAdLoadCount)
            assertEquals("s3", bridge.loadedSong?.id)

            ctrl.setNowPlayingVisible(true)
            ctrl.onTrackEnded()
            assertTrue(ctrl.snapshot.value.isDemoAdPlaying)
            ctrl.onPlaybackError("Video unavailable")
            assertFalse(ctrl.snapshot.value.isDemoAdPlaying)
            assertNull(ctrl.snapshot.value.errorMessage)
            assertEquals("s4", bridge.loadedSong?.id)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `premium or unsigned users and offline streaming do not start ads`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val bridge = RecordingBridge()
            var online = true
            val ctrl = PlaybackController(
                bridge, SleepTimerManager(scope), scope, isNetworkOnline = { online }
            )
            ctrl.setNowPlayingVisible(true)
            val queue = (1..2).map { sampleSong("s$it") }
            ctrl.playSong(queue.first(), queue)
            ctrl.onTrackEnded()
            assertEquals(0, bridge.demoAdLoadCount)
            assertEquals("s2", bridge.loadedSong?.id)

            ctrl.freeAdAccountIdProvider = { "free-user" }
            ctrl.playSong(queue.first(), queue)
            online = false
            ctrl.onTrackEnded()
            assertEquals(0, bridge.demoAdLoadCount)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `scoreSimilarSongs prioritizes same genre artist and mood`() {
        val seed = sampleSong("seed", genre = "Ballad", artistId = "art_main", mood = "Sad")
        val exactMatch = sampleSong("match_all", genre = "Ballad", artistId = "art_main", mood = "Sad", playCount = 10L)
        val genreOnly = sampleSong("genre_only", genre = "Ballad", artistId = "other", mood = "Happy", playCount = 500L)
        val unrelated = sampleSong("unrelated", genre = "EDM", artistId = "other2", mood = "Hype", playCount = 9_999L)

        val ranked = PlayerRepositoryImpl.scoreSimilarSongs(
            seedSong = seed,
            pool = listOf(unrelated, seed, genreOnly, exactMatch),
            excludeIds = emptySet(),
            limit = 5
        )
        assertEquals(listOf("match_all", "genre_only", "unrelated"), ranked.map { it.id })
    }

    @Test
    fun `per-song quality downgrades on two-tier track and restores LOSSLESS on next FLAC track`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val bridge = RecordingBridge()
        val ctrl = PlaybackController(bridge, SleepTimerManager(scope), scope)

        val twoTierSong = Song(
            id = "s2q",
            title = "Two Quality",
            duration = 180_000L,
            audioUrl = "https://cdn/s2q_320.mp3",
            audioUrls = AudioUrls(
                normal = "https://cdn/s2q_128.mp3",
                high = "https://cdn/s2q_320.mp3",
                lossless = ""
            )
        )
        val threeTierSong = sampleSong("s3q")

        ctrl.restorePlaybackPreferences(
            repeatModeKey = "off",
            isShuffle = false,
            autoplayEnabled = true,
            audioQuality = AudioQuality.LOSSLESS,
            dataSaverEnabled = false
        )
        ctrl.playSong(twoTierSong, queue = listOf(twoTierSong, threeTierSong))

        assertEquals(AudioQuality.LOSSLESS, ctrl.snapshot.value.audioQuality)
        assertEquals(AudioQuality.HIGH, ctrl.snapshot.value.actualCurrentQuality)
        assertEquals("https://cdn/s2q_320.mp3", bridge.loadedUrl)

        val loadCountBeforeSwitch = bridge.loadCount
        ctrl.setAudioQuality(AudioQuality.HIGH)
        assertEquals(loadCountBeforeSwitch, bridge.loadCount)
        assertEquals(AudioQuality.HIGH, ctrl.snapshot.value.actualCurrentQuality)

        ctrl.setAudioQuality(AudioQuality.LOSSLESS)
        assertEquals(loadCountBeforeSwitch, bridge.loadCount)
        assertEquals(AudioQuality.LOSSLESS, ctrl.snapshot.value.audioQuality)

        ctrl.skipNext()
        assertEquals("s3q", ctrl.snapshot.value.currentSong?.id)
        assertEquals(AudioQuality.LOSSLESS, ctrl.snapshot.value.actualCurrentQuality)
        assertEquals("https://cdn/s3q_flac.flac", bridge.loadedUrl)
        scope.cancel()
    }
}
