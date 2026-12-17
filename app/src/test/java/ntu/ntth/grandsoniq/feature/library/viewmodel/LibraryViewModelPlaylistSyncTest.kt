package ntu.ntth.grandsoniq.feature.library.viewmodel

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import ntu.ntth.grandsoniq.core.common.PlaylistSyncCoordinator
import ntu.ntth.grandsoniq.core.database.UserPreferences
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.network.NetworkMonitor
import ntu.ntth.grandsoniq.core.network.NetworkStatus
import ntu.ntth.grandsoniq.feature.auth.data.AuthRepository
import ntu.ntth.grandsoniq.feature.library.data.LibraryOverviewData
import ntu.ntth.grandsoniq.feature.library.data.LibraryRepository
import ntu.ntth.grandsoniq.feature.library.data.LocalMusicScanner
import ntu.ntth.grandsoniq.feature.offline.data.OfflineRepository
import ntu.ntth.grandsoniq.feature.player.data.PlayerRepository
import ntu.ntth.grandsoniq.feature.player.service.PlaybackController
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelPlaylistSyncTest {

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
    fun `upserted AI playlist immediately appears at top of existing LibraryViewModel without waiting for reload`() = runTest(testDispatcher) {
        val uid = "user_1"
        val user = User(uid = uid, displayName = "Giang")
        val existingPlaylist = Playlist(
            id = "pl_old",
            name = "Playlist cũ",
            ownerId = uid,
            createdAt = 1_000L
        )
        val initialOverview = emptyOverview(user, listOf(existingPlaylist))
        val repository = mock(LibraryRepository::class.java)
        `when`(repository.currentUid()).thenReturn(uid)
        `when`(repository.loadLibraryOverview(false)).thenReturn(initialOverview)

        val coordinator = PlaylistSyncCoordinator()
        val viewModel = createViewModel(uid, user, repository, coordinator)
        advanceUntilIdle()

        assertEquals(listOf("pl_old"), viewModel.uiState.value.playlists.map { it.id })

        val aiPlaylist = Playlist(
            id = "pl_ai_new",
            name = "Nhạc chia tay buồn",
            ownerId = uid,
            songIds = listOf("s1", "s2"),
            createdAt = 2_000L
        )
        coordinator.notifyPlaylistUpserted(aiPlaylist)
        advanceUntilIdle()

        assertEquals(listOf("pl_ai_new", "pl_old"), viewModel.uiState.value.playlists.map { it.id })
        verify(repository, times(1)).loadLibraryOverview(false)
    }

    @Test
    fun `libraryRefreshEvents and stale syncOnResume trigger forceRefresh`() = runTest(testDispatcher) {
        val uid = "user_1"
        val user = User(uid = uid, displayName = "Giang")
        val initialOverview = emptyOverview(user, emptyList())
        val updatedPlaylist = Playlist(id = "pl_saved", name = "Đã lưu", ownerId = uid, createdAt = 3_000L)
        val refreshedOverview = emptyOverview(user, listOf(updatedPlaylist))

        val repository = mock(LibraryRepository::class.java)
        `when`(repository.currentUid()).thenReturn(uid)
        `when`(repository.loadLibraryOverview(false)).thenReturn(initialOverview)
        `when`(repository.loadLibraryOverview(true)).thenReturn(refreshedOverview)

        val coordinator = PlaylistSyncCoordinator()
        val viewModel = createViewModel(uid, user, repository, coordinator)
        advanceUntilIdle()

        assertEquals(emptyList<String>(), viewModel.uiState.value.playlists.map { it.id })

        coordinator.notifyLibraryRefreshNeeded()
        advanceUntilIdle()

        assertEquals(listOf("pl_saved"), viewModel.uiState.value.playlists.map { it.id })
        verify(repository, times(1)).loadLibraryOverview(true)

        // Subsequent upserted playlist syncs in memory immediately without redundant Firestore reloads.
        val newerPlaylist = Playlist(id = "pl_latest", name = "Mới hơn", ownerId = uid, createdAt = 4_000L)
        coordinator.notifyPlaylistUpserted(newerPlaylist)
        advanceUntilIdle()
        viewModel.syncOnResume()
        advanceUntilIdle()

        assertEquals(listOf("pl_latest", "pl_saved"), viewModel.uiState.value.playlists.map { it.id })
        verify(repository, times(1)).loadLibraryOverview(true)
    }

    private fun emptyOverview(user: User, playlists: List<Playlist>) = LibraryOverviewData(
        user = user,
        playlists = playlists,
        favoriteSongs = emptyList(),
        recentSongs = emptyList(),
        savedAlbums = emptyList(),
        followingArtists = emptyList(),
        savedPlaylistIds = emptySet()
    )

    private fun createViewModel(
        uid: String,
        user: User,
        repository: LibraryRepository,
        coordinator: PlaylistSyncCoordinator
    ): LibraryViewModel {
        val playerRepository = mock(PlayerRepository::class.java)
        `when`(playerRepository.observeFavoriteSongIds()).thenReturn(flowOf(emptySet()))

        val authRepository = mock(AuthRepository::class.java)
        `when`(authRepository.currentUserUid).thenReturn(uid)
        `when`(authRepository.observeCurrentUser()).thenReturn(flowOf(user))

        val localMusicScanner = mock(LocalMusicScanner::class.java)
        `when`(localMusicScanner.hasPermission()).thenReturn(false)

        val userPreferences = mock(UserPreferences::class.java)
        `when`(userPreferences.localMusicPermissionDenied).thenReturn(flowOf(false))
        `when`(userPreferences.localMusicPromptAsked).thenReturn(flowOf(false))

        val playbackController = mock(PlaybackController::class.java)

        val offlineRepository = mock(OfflineRepository::class.java)
        `when`(offlineRepository.observeDownloadedSongs()).thenReturn(flowOf(emptyList()))
        `when`(offlineRepository.downloadingSongIds).thenReturn(MutableStateFlow(emptySet()))
        `when`(offlineRepository.observeTotalSizeBytes()).thenReturn(flowOf(0L))

        val networkMonitor = mock(NetworkMonitor::class.java)
        val online = NetworkStatus(isOnline = true)
        `when`(networkMonitor.currentStatus()).thenReturn(online)
        `when`(networkMonitor.status).thenReturn(MutableStateFlow(online))

        val localeManager = mock(AppLocaleManager::class.java)

        return LibraryViewModel(
            repository = repository,
            playerRepository = playerRepository,
            authRepository = authRepository,
            localMusicScanner = localMusicScanner,
            userPreferences = userPreferences,
            playbackController = playbackController,
            offlineRepository = offlineRepository,
            networkMonitor = networkMonitor,
            playlistSyncCoordinator = coordinator,
            appLocaleManager = localeManager
        )
    }
}
