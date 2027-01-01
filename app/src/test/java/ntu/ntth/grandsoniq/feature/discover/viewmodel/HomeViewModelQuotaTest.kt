package ntu.ntth.grandsoniq.feature.discover.viewmodel

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import ntu.ntth.grandsoniq.core.common.PlaylistSyncCoordinator
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.model.UserSettings
import ntu.ntth.grandsoniq.core.network.NetworkMonitor
import ntu.ntth.grandsoniq.core.network.NetworkStatus
import ntu.ntth.grandsoniq.feature.auth.data.AuthRepository
import ntu.ntth.grandsoniq.feature.discover.data.DiscoverRepository
import ntu.ntth.grandsoniq.feature.discover.data.DnaRankedArtist
import ntu.ntth.grandsoniq.feature.discover.data.HomeCatalogSnapshot
import ntu.ntth.grandsoniq.feature.discover.data.MusicDnaRepository
import ntu.ntth.grandsoniq.feature.discover.data.UserPersonalizationSnapshot
import ntu.ntth.grandsoniq.feature.discover.data.WeeklyMusicDna
import ntu.ntth.grandsoniq.feature.offline.data.OfflineRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.Mockito.mock
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelQuotaTest {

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
    fun `toPersonalizationKey ignores profile presence and cosmetic user changes`() {
        val base = User(
            uid = "u_1",
            displayName = "Giang",
            avatarUrl = "https://img/a.png",
            isPremium = false,
            favoriteSongIds = listOf("s_1"),
            favoriteArtistIds = listOf("art_1"),
            followingArtistIds = listOf("art_2"),
            recentSongIds = listOf("s_2"),
            savedAlbumIds = listOf("alb_1"),
            settings = UserSettings(dataSaver = false)
        )
        val presenceOrUiUpdated = base.copy(
            displayName = "Giang Updated",
            avatarUrl = "https://img/b.png",
            isPremium = true,
            settings = UserSettings(dataSaver = true, audioQuality = "lossless")
        )

        assertNotEquals(base, presenceOrUiUpdated)
        assertEquals(base.toPersonalizationKey(), presenceOrUiUpdated.toPersonalizationKey())

        val favoriteChanged = base.copy(favoriteSongIds = listOf("s_1", "s_3"))
        assertNotEquals(base.toPersonalizationKey(), favoriteChanged.toPersonalizationKey())
    }

    @Test
    fun `HomeViewModel does not re-query personalization signals when non-signal User fields change`() = runTest(testDispatcher) {
        val repository = mock(DiscoverRepository::class.java)
        val networkMonitor = mock(NetworkMonitor::class.java)
        val offlineRepository = mock(OfflineRepository::class.java)
        val authRepository = mock(AuthRepository::class.java)
        val musicDnaRepository = mock(MusicDnaRepository::class.java)
        val appLocaleManager = mock(AppLocaleManager::class.java)

        val initialUser = User(
            uid = "u_1",
            displayName = "Giang",
            favoriteSongIds = listOf("s_1"),
            settings = UserSettings(dataSaver = false)
        )
        val userFlow = MutableStateFlow<User?>(initialUser)

        `when`(repository.loadCachedHome()).thenReturn(null)
        `when`(repository.loadUserPersonalizationSignals("u_1")).thenReturn(UserPersonalizationSnapshot())
        `when`(networkMonitor.currentStatus()).thenReturn(NetworkStatus(isOnline = false, isWifi = false))
        `when`(networkMonitor.status).thenReturn(MutableStateFlow(NetworkStatus(isOnline = false, isWifi = false)))
        `when`(offlineRepository.observeDownloadedSongIds()).thenReturn(flowOf(emptySet()))
        `when`(authRepository.observeCurrentUser()).thenReturn(userFlow)
        `when`(musicDnaRepository.observeWeeklyMusicDna(anyLong())).thenReturn(flowOf(WeeklyMusicDna()))
        `when`(appLocaleManager.getString(anyInt())).thenReturn("Offline")

        HomeViewModel(
            repository = repository,
            networkMonitor = networkMonitor,
            offlineRepository = offlineRepository,
            authRepository = authRepository,
            musicDnaRepository = musicDnaRepository,
            playlistSyncCoordinator = PlaylistSyncCoordinator(),
            appLocaleManager = appLocaleManager
        )
        advanceUntilIdle()

        // Emit repeated User updates that only change settings / displayName / tier.
        userFlow.value = initialUser.copy(settings = UserSettings(dataSaver = true))
        advanceUntilIdle()
        userFlow.value = initialUser.copy(displayName = "Other Name", isPremium = true)
        advanceUntilIdle()

        verify(repository, times(1)).loadUserPersonalizationSignals("u_1")

        // Emitting a genuine taste change (new favoriteSongIds) triggers one fresh signal reload.
        userFlow.value = initialUser.copy(favoriteSongIds = listOf("s_1", "s_2"))
        advanceUntilIdle()

        verify(repository, times(2)).loadUserPersonalizationSignals("u_1")
    }

    @Test
    fun `recommendations keep their order until the refresh interval expires`() = runTest(testDispatcher) {
        val repository = mock(DiscoverRepository::class.java)
        val networkMonitor = mock(NetworkMonitor::class.java)
        val offlineRepository = mock(OfflineRepository::class.java)
        val authRepository = mock(AuthRepository::class.java)
        val musicDnaRepository = mock(MusicDnaRepository::class.java)
        val user = User(uid = "u_1")
        val users = MutableStateFlow<User?>(user)
        val offline = NetworkStatus(isOnline = false, isWifi = false)
        val first = Song(id = "first", playCount = 30L)
        val second = Song(id = "second")

        `when`(repository.loadCachedHome()).thenReturn(HomeCatalogSnapshot(songs = listOf(first, second)))
        `when`(repository.loadUserPersonalizationSignals(user.uid)).thenReturn(UserPersonalizationSnapshot())
        `when`(networkMonitor.currentStatus()).thenReturn(offline)
        `when`(networkMonitor.status).thenReturn(MutableStateFlow(offline))
        `when`(offlineRepository.observeDownloadedSongIds()).thenReturn(flowOf(emptySet()))
        `when`(authRepository.observeCurrentUser()).thenReturn(users)
        `when`(musicDnaRepository.observeWeeklyMusicDna(anyLong())).thenReturn(flowOf(WeeklyMusicDna()))

        val vm = HomeViewModel(
            repository, networkMonitor, offlineRepository, authRepository,
            musicDnaRepository, PlaylistSyncCoordinator(), mock(AppLocaleManager::class.java)
        )
        try {
            runCurrent()
            assertEquals(listOf(first.id, second.id), vm.state.recommendedSongs.map { it.id })

            users.value = user.copy(recentSongIds = listOf(first.id))
            vm.reload()
            advanceTimeBy(HOME_RECOMMENDATION_REFRESH_INTERVAL_MS - 1)
            assertEquals(listOf(first.id), vm.state.personalizationSignals.recentSongIds)
            assertEquals(listOf(first.id, second.id), vm.state.recommendedSongs.map { it.id })

            advanceTimeBy(1)
            runCurrent()
            assertEquals(listOf(second.id, first.id), vm.state.recommendedSongs.map { it.id })
            verify(repository, times(2)).loadUserPersonalizationSignals(user.uid)
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun `HomeViewModel does not re-query personalization signals when WeeklyMusicDna ticks repeatedly`() = runTest(testDispatcher) {
        val repository = mock(DiscoverRepository::class.java)
        val networkMonitor = mock(NetworkMonitor::class.java)
        val offlineRepository = mock(OfflineRepository::class.java)
        val authRepository = mock(AuthRepository::class.java)
        val musicDnaRepository = mock(MusicDnaRepository::class.java)
        val appLocaleManager = mock(AppLocaleManager::class.java)

        val userFlow = MutableStateFlow<User?>(User(uid = "u_1", displayName = "Giang"))
        val dnaFlow = MutableStateFlow(WeeklyMusicDna(totalListenedMs = 0L, totalPlays = 1))

        `when`(repository.loadCachedHome()).thenReturn(null)
        `when`(repository.loadUserPersonalizationSignals("u_1")).thenReturn(UserPersonalizationSnapshot())
        `when`(networkMonitor.currentStatus()).thenReturn(NetworkStatus(isOnline = false, isWifi = false))
        `when`(networkMonitor.status).thenReturn(MutableStateFlow(NetworkStatus(isOnline = false, isWifi = false)))
        `when`(offlineRepository.observeDownloadedSongIds()).thenReturn(flowOf(emptySet()))
        `when`(authRepository.observeCurrentUser()).thenReturn(userFlow)
        `when`(musicDnaRepository.observeWeeklyMusicDna(anyLong())).thenReturn(dnaFlow)
        `when`(appLocaleManager.getString(anyInt())).thenReturn("Offline")

        val vm = HomeViewModel(
            repository = repository,
            networkMonitor = networkMonitor,
            offlineRepository = offlineRepository,
            authRepository = authRepository,
            musicDnaRepository = musicDnaRepository,
            playlistSyncCoordinator = PlaylistSyncCoordinator(),
            appLocaleManager = appLocaleManager
        )
        advanceUntilIdle()

        // Mô phỏng 20 tick DNA liên tiếp (chỉ thay đổi thời lượng nghe).
        repeat(20) { idx ->
            dnaFlow.value = WeeklyMusicDna(
                totalListenedMs = (idx + 1) * 3_000L,
                totalPlays = 1,
                topArtists = listOf(
                    DnaRankedArtist(
                        artistId = "art_1",
                        artistName = "Artist 1",
                        avatarUrl = "",
                        playCount = 1,
                        listenedMs = (idx + 1) * 3_000L
                    )
                )
            )
            advanceUntilIdle()
        }

        verify(repository, times(1)).loadUserPersonalizationSignals("u_1")
        assertEquals(60_000L, vm.state.musicDnaSummary?.totalListenedMs)
    }

    @Test
    fun `manual recommendation refresh and sync events update state without re-querying Firestore`() = runTest(testDispatcher) {
        val repository = mock(DiscoverRepository::class.java)
        val networkMonitor = mock(NetworkMonitor::class.java)
        val offlineRepository = mock(OfflineRepository::class.java)
        val authRepository = mock(AuthRepository::class.java)
        val musicDnaRepository = mock(MusicDnaRepository::class.java)
        val syncCoordinator = PlaylistSyncCoordinator()
        val offline = NetworkStatus(isOnline = false, isWifi = false)
        val songs = listOf(
            Song(id = "s_1", genre = "Pop", genreID = "pop", playCount = 50L),
            Song(id = "s_2", genre = "Pop", genreID = "pop", playCount = 40L)
        )

        `when`(repository.loadCachedHome()).thenReturn(HomeCatalogSnapshot(songs = songs))
        `when`(repository.loadUserPersonalizationSignals("u_1")).thenReturn(UserPersonalizationSnapshot())
        `when`(networkMonitor.currentStatus()).thenReturn(offline)
        `when`(networkMonitor.status).thenReturn(MutableStateFlow(offline))
        `when`(offlineRepository.observeDownloadedSongIds()).thenReturn(flowOf(emptySet()))
        `when`(authRepository.observeCurrentUser()).thenReturn(MutableStateFlow(User(uid = "u_1")))
        `when`(musicDnaRepository.observeWeeklyMusicDna(anyLong())).thenReturn(flowOf(WeeklyMusicDna()))

        val vm = HomeViewModel(
            repository = repository,
            networkMonitor = networkMonitor,
            offlineRepository = offlineRepository,
            authRepository = authRepository,
            musicDnaRepository = musicDnaRepository,
            playlistSyncCoordinator = syncCoordinator,
            appLocaleManager = mock(AppLocaleManager::class.java)
        )
        try {
            runCurrent()
            assertEquals(listOf("s_1", "s_2"), vm.state.recommendedSongs.map { it.id })

            syncCoordinator.notifyArtistFollowChanged("art_99", true)
            syncCoordinator.notifySongSkippedEarly("s_1")
            runCurrent()

            assertTrue("art_99" in vm.state.personalizationSignals.preferredArtistIds)
            assertTrue("s_1" in vm.state.personalizationSignals.skippedSongIds)

            vm.refreshRecommendationsManually()
            runCurrent()
            assertEquals(listOf("s_2", "s_1"), vm.state.recommendedSongs.map { it.id })
            verify(repository, times(1)).loadUserPersonalizationSignals("u_1")
        } finally {
            vm.viewModelScope.cancel()
        }
    }
}
