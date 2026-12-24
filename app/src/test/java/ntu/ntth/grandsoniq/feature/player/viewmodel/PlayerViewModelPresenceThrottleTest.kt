package ntu.ntth.grandsoniq.feature.player.viewmodel

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import ntu.ntth.grandsoniq.core.audio.AudioOutputDeviceInfo
import ntu.ntth.grandsoniq.core.audio.AudioOutputManager
import ntu.ntth.grandsoniq.core.audio.CrossfadeController
import ntu.ntth.grandsoniq.core.audio.EqualizerController
import ntu.ntth.grandsoniq.core.audio.ReplayGainController
import ntu.ntth.grandsoniq.core.audio.SleepTimerManager
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.auth.OfflinePlaybackAccess
import ntu.ntth.grandsoniq.core.auth.OfflinePlaybackResult
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.network.NetworkMonitor
import ntu.ntth.grandsoniq.core.network.NetworkStatus
import ntu.ntth.grandsoniq.feature.auth.data.BillingRepository
import ntu.ntth.grandsoniq.feature.library.data.OfflineMusicRepository
import ntu.ntth.grandsoniq.feature.media.data.LyricsRepository
import ntu.ntth.grandsoniq.feature.offline.data.OfflineRepository
import ntu.ntth.grandsoniq.feature.player.data.PlayerRepository
import ntu.ntth.grandsoniq.feature.player.service.AudioEngineHost
import ntu.ntth.grandsoniq.feature.player.service.PlaybackController
import ntu.ntth.grandsoniq.feature.player.service.PlaybackUiSnapshot
import ntu.ntth.grandsoniq.feature.settings.data.SettingsRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerViewModelPresenceThrottleTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `350ms progress ticks on the same track write listening presence only once`() = runTest(testDispatcher) {
        val env = createEnvironment()
        try {
            // Cold start idle state must not emit an empty presence write.
            advanceTimeBy(1_000L)
            runCurrent()
            verify(env.playerRepository, never()).syncListeningPresence(
                isPrivateListening = false,
                songId = null,
                songTitle = null,
                artistName = null
            )

            val track = Song(
                id = "song_1",
                title = "Lạc Trôi",
                artistName = "Sơn Tùng M-TP",
                duration = 240_000L
            )

            // Simulate 20 progress ticks (~350ms apart, staying < 30s milestone) on the same playing track.
            for (tick in 0 until 20) {
                val posMs = tick * 350L
                env.snapshotFlow.value = PlaybackUiSnapshot(
                    currentSong = track,
                    queue = listOf(track),
                    currentIndex = 0,
                    isPlaying = true,
                    currentPositionMs = posMs,
                    durationMs = track.duration,
                    progress = posMs.toFloat() / track.duration
                )
                advanceTimeBy(350L)
                runCurrent()
            }

            // Wait past the 400ms debounce after ticks settle.
            advanceTimeBy(500L)
            runCurrent()

            verify(env.playerRepository, times(1)).syncListeningPresence(
                isPrivateListening = false,
                songId = "song_1",
                songTitle = "Lạc Trôi",
                artistName = "Sơn Tùng M-TP"
            )
            // PlaybackService alone counts elapsed listening time, even without this screen.
            verify(env.playerRepository, never()).incrementPlayCount("song_1")
            verify(env.playerRepository, times(1)).recordRecentSong("song_1")
        } finally {
            env.helperScope.cancel()
        }
    }

    @Test
    fun `pausing after playback clears presence once and song switch syncs new song`() = runTest(testDispatcher) {
        val env = createEnvironment()
        try {
            val track1 = Song(id = "s_1", title = "Bài 1", artistName = "Ca sĩ 1", duration = 200_000L)
            val track2 = Song(id = "s_2", title = "Bài 2", artistName = "Ca sĩ 2", duration = 200_000L)

            env.snapshotFlow.value = PlaybackUiSnapshot(
                currentSong = track1,
                queue = listOf(track1, track2),
                currentIndex = 0,
                isPlaying = true,
                currentPositionMs = 500L,
                durationMs = track1.duration
            )
            advanceTimeBy(500L)
            runCurrent()

            // Pause playback -> clears presence once.
            env.snapshotFlow.value = env.snapshotFlow.value.copy(isPlaying = false, currentPositionMs = 1_000L)
            advanceTimeBy(500L)
            runCurrent()

            // Switch to track 2 and resume playback.
            env.snapshotFlow.value = PlaybackUiSnapshot(
                currentSong = track2,
                queue = listOf(track1, track2),
                currentIndex = 1,
                isPlaying = true,
                currentPositionMs = 0L,
                durationMs = track2.duration
            )
            advanceTimeBy(500L)
            runCurrent()

            verify(env.playerRepository, times(1)).syncListeningPresence(false, "s_1", "Bài 1", "Ca sĩ 1")
            verify(env.playerRepository, times(1)).syncListeningPresence(false, null, null, null)
            verify(env.playerRepository, times(1)).syncListeningPresence(false, "s_2", "Bài 2", "Ca sĩ 2")
        } finally {
            env.helperScope.cancel()
        }
    }

    @Test
    fun `now playing updates even when publisher listener never sends its first snapshot`() = runTest(testDispatcher) {
        val publishers = MutableSharedFlow<Set<String>>()
        val env = createEnvironment(publishers)
        try {
            val state = env.viewModel.uiState
            backgroundScope.launch { state.collect {} }
            runCurrent()
            for (id in listOf("first", "second")) {
                val song = Song(id = id, title = id)
                env.snapshotFlow.value = PlaybackUiSnapshot(
                    currentSong = song, queue = listOf(song), currentIndex = 0, isPlaying = true
                )
                runCurrent()
                assertEquals(id, state.value.currentSong?.id)
                assertTrue(state.value.isPlaying)
                assertTrue(state.value.followingPublisherIds.isEmpty())
            }
            publishers.emit(setOf("publisher"))
            runCurrent()
            assertEquals(setOf("publisher"), state.value.followingPublisherIds)
            assertEquals("second", state.value.currentSong?.id)
            env.snapshotFlow.value = PlaybackUiSnapshot()
            runCurrent()
            assertEquals(null, state.value.currentSong)
        } finally {
            env.helperScope.cancel()
        }
    }

    private data class TestEnv(
        val viewModel: PlayerViewModel,
        val playerRepository: PlayerRepository,
        val snapshotFlow: MutableStateFlow<PlaybackUiSnapshot>,
        val helperScope: CoroutineScope
    )

    private fun createEnvironment(publishers: MutableSharedFlow<Set<String>> = MutableSharedFlow()): TestEnv {
        val snapshotFlow = MutableStateFlow(PlaybackUiSnapshot())
        val privateFlow = MutableStateFlow(false)
        val userFlow = MutableStateFlow<User?>(User(uid = "u_1", displayName = "Giang"))
        val helperScope = CoroutineScope(SupervisorJob() + testDispatcher)

        val playbackController = mock(PlaybackController::class.java)
        val playerRepository = mock(PlayerRepository::class.java)
        val offlineRepository = mock(OfflineRepository::class.java)
        val offlineMusicRepository = mock(OfflineMusicRepository::class.java)
        val billingRepository = mock(BillingRepository::class.java)
        val settingsRepository = mock(SettingsRepository::class.java)
        val networkMonitor = mock(NetworkMonitor::class.java)
        val accessControlManager = mock(AccessControlManager::class.java)
        val audioOutputManager = mock(AudioOutputManager::class.java)
        val appLocaleManager = mock(AppLocaleManager::class.java)

        `when`(playbackController.snapshot).thenReturn(snapshotFlow)
        `when`(playerRepository.observeFavoriteSongIds()).thenReturn(flowOf(emptySet()))
        `when`(playerRepository.observeFollowingArtistIds()).thenReturn(flowOf(emptySet()))
        `when`(playerRepository.observeFollowingPublisherIds()).thenReturn(publishers)
        `when`(offlineRepository.observeDownloadedSongIds()).thenReturn(flowOf(emptySet()))
        `when`(offlineRepository.downloadingSongIds).thenReturn(MutableStateFlow(emptySet()))
        `when`(offlineMusicRepository.downloadedSongIds).thenReturn(MutableStateFlow(emptySet()))
        `when`(billingRepository.offlinePlaybackAccess).thenReturn(
            MutableStateFlow(OfflinePlaybackAccess(OfflinePlaybackResult.Allowed, isOnline = true, serverVerified = true))
        )
        `when`(settingsRepository.privateListeningEnabled).thenReturn(privateFlow)
        `when`(networkMonitor.status).thenReturn(MutableStateFlow(NetworkStatus(isOnline = true, isWifi = true)))
        `when`(accessControlManager.currentUser).thenReturn(userFlow)
        `when`(audioOutputManager.currentDevice).thenReturn(MutableStateFlow(AudioOutputDeviceInfo()))
        `when`(appLocaleManager.getString(anyInt())).thenReturn("Nghệ sĩ")

        val viewModel = PlayerViewModel(
            playbackController = playbackController,
            playerRepository = playerRepository,
            lyricsRepository = LyricsRepository(),
            sleepTimerManager = SleepTimerManager(helperScope),
            offlineRepository = offlineRepository,
            offlineMusicRepository = offlineMusicRepository,
            billingRepository = billingRepository,
            settingsRepository = settingsRepository,
            networkMonitor = networkMonitor,
            accessControlManager = accessControlManager,
            audioEngineHost = AudioEngineHost(
                equalizerController = EqualizerController(),
                replayGainController = ReplayGainController(),
                crossfadeController = CrossfadeController()
            ),
            audioOutputManager = audioOutputManager,
            appLocaleManager = appLocaleManager
        )
        return TestEnv(viewModel, playerRepository, snapshotFlow, helperScope)
    }
}
