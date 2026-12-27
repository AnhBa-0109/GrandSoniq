package ntu.ntth.grandsoniq.feature.library.data

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.network.CloudinaryImageUploader
import ntu.ntth.grandsoniq.core.network.NetworkMonitor
import ntu.ntth.grandsoniq.feature.library.viewmodel.PlaylistDetailViewModel
import ntu.ntth.grandsoniq.feature.offline.data.OfflineRepository
import ntu.ntth.grandsoniq.feature.player.service.PlaybackController
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

@OptIn(ExperimentalCoroutinesApi::class)
class PlaylistDetailRefreshTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun launchLatestRefreshDoesNotCloseFlowWhenPreviousJobIsCancelled() = runTest {
        val secondStarted = CompletableDeferred<Unit>()
        val results = callbackFlow {
            var refreshJob: Job? = null
            refreshJob = launchLatestRefresh(refreshJob) {
                delay(5_000)
                "stale-result"
            }
            // Simulates a second Firestore snapshot listener firing while job #1 is suspended.
            refreshJob = launchLatestRefresh(refreshJob) {
                secondStarted.complete(Unit)
                delay(50)
                "latest-result"
            }
            secondStarted.await()
            awaitClose()
        }.take(1).toList()

        assertEquals(listOf("latest-result"), results)
    }

    @Test
    fun launchLatestRefreshPropagatesRealFailures() = runTest {
        val caught = runCatching {
            callbackFlow<String> {
                launchLatestRefresh(null) {
                    error("Permission denied")
                }
                awaitClose()
            }.first()
        }.exceptionOrNull()

        assertTrue(caught is IllegalStateException)
        assertEquals("Permission denied", caught?.message)
    }

    @Test
    fun playlistDetailViewModelNeverDisplaysCancellationAsUiError() = runTest {
        val repository = mock(LibraryRepository::class.java)
        val expectedDetail = PlaylistDetailData(
            playlist = Playlist(id = "pl_1", name = "Nhạc hay", ownerId = "u_1", isPublic = true),
            ownerAvatarUrl = "",
            songs = listOf(Song(id = "s_1", title = "Bài 1")),
            isSaved = false,
            favoriteSongIds = emptySet(),
            availableSongs = emptyList(),
            members = emptyList()
        )
        `when`(repository.observePlaylistDetail("pl_1")).thenReturn(
            flow {
                delay(5_000)
                emit(expectedDetail)
            },
            flowOf(expectedDetail)
        )

        val viewModel = createViewModel(repository)
        runCurrent()
        viewModel.load("pl_1")
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals("pl_1", viewModel.uiState.value.playlist.id)
        assertEquals(listOf("s_1"), viewModel.uiState.value.songs.map { it.id })
    }

    @Test
    fun playlistDetailViewModelDoesNotSurfaceCancellationExceptionAsErrorMessage() = runTest {
        val repository = mock(LibraryRepository::class.java)
        `when`(repository.observePlaylistDetail("pl_1")).thenReturn(
            flow {
                throw CancellationException("StandaloneCoroutine was cancelled")
            }
        )

        val viewModel = createViewModel(repository)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun downgradeDuringDragDropsPreviewAndClosesEditorAndSharing() = runTest {
        val repository = mock(LibraryRepository::class.java)
        val playlist = Playlist(id = "pl_1", ownerId = "owner", isPublic = true,
            memberRoles = mapOf("u_1" to "editor"))
        val detail = PlaylistDetailData(playlist, "", listOf(Song(id = "a"), Song(id = "b")),
            true, emptySet(), emptyList())
        `when`(repository.observePlaylistDetail("pl_1")).thenReturn(flow {
            emit(detail)
            delay(500)
            emit(detail.copy(playlist = playlist.copy(isPublic = false, memberRoles = mapOf("u_1" to "listener")),
                songs = listOf(Song(id = "b"), Song(id = "c"))))
        })
        val vm = createViewModel(repository)
        runCurrent()
        vm.beginSongReorder()
        vm.moveSongPreview(0, 1)
        vm.setShareSheetVisible(true)
        vm.setAddSongsSheetVisible(true)
        assertTrue(vm.uiState.value.showShareSheet && vm.uiState.value.showAddSongsSheet)
        advanceUntilIdle()
        vm.cancelSongReorder()
        val state = vm.uiState.value
        assertEquals(false, state.canEdit)
        assertEquals(false, state.showAddSongsSheet)
        assertEquals(false, state.showShareSheet)
        assertEquals(listOf("b", "c"), state.songs.map { it.id })
    }

    @Test
    fun permissionDeniedClearsPreviouslyVisiblePlaylist() = runTest {
        val repository = mock(LibraryRepository::class.java)
        val detail = PlaylistDetailData(
            playlist = Playlist(id = "pl_1", ownerId = "u_2", isPublic = false,
                memberRoles = mapOf("u_1" to "listener")),
            ownerAvatarUrl = "", songs = listOf(Song(id = "s1")), isSaved = true,
            favoriteSongIds = emptySet(), availableSongs = emptyList(), members = emptyList()
        )
        `when`(repository.observePlaylistDetail("pl_1")).thenReturn(flow {
            emit(detail)
            delay(500)
            throw SecurityException("PERMISSION_DENIED")
        })
        val vm = createViewModel(repository)
        runCurrent()
        assertEquals("pl_1", vm.uiState.value.playlist.id)
        assertEquals(false, vm.uiState.value.canEdit)
        vm.openAccess()
        assertNull(vm.uiState.value.accessBase)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.songs.isEmpty())
        assertEquals("", vm.uiState.value.playlist.id)
        assertEquals("Load error", vm.uiState.value.errorMessage)
    }

    private fun createViewModel(repository: LibraryRepository): PlaylistDetailViewModel {
        val offlineRepository = mock(OfflineRepository::class.java)
        val offlineMusic = mock(OfflineMusicRepository::class.java)
        val appLocaleManager = mock(AppLocaleManager::class.java)

        `when`(offlineRepository.observeDownloadedSongIds()).thenReturn(flowOf(emptySet()))
        `when`(offlineMusic.downloadedSongIds).thenReturn(MutableStateFlow(emptySet()))
        `when`(repository.currentUid()).thenReturn("u_1")
        `when`(appLocaleManager.getString(anyInt())).thenReturn("Load error")

        return PlaylistDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("playlistId" to "pl_1")),
            repository = repository,
            playbackController = mock(PlaybackController::class.java),
            offlineRepository = offlineRepository,
            offlineMusic = offlineMusic,
            cloudinaryImageUploader = mock(CloudinaryImageUploader::class.java),
            networkMonitor = mock(NetworkMonitor::class.java),
            appLocaleManager = appLocaleManager
        )
    }
}
