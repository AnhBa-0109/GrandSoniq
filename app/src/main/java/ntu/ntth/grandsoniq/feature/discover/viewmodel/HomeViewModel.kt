package ntu.ntth.grandsoniq.feature.discover.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.network.NetworkErrorMapper
import ntu.ntth.grandsoniq.core.network.NetworkMonitor
import ntu.ntth.grandsoniq.feature.discover.data.DiscoverRepository
import ntu.ntth.grandsoniq.feature.offline.data.OfflineRepository
import javax.inject.Inject

@HiltViewModel
internal class HomeViewModel @Inject constructor(
    private val repository: DiscoverRepository,
    private val networkMonitor: NetworkMonitor,
    private val offlineRepository: OfflineRepository
) : ViewModel() {
    var state by mutableStateOf(HomeUiState())
        private set

    private var loadJob: Job? = null
    private var genreLoadJob: Job? = null

    init {
        observeDownloads()
        observeNetworkChanges()
        reload()
    }

    private fun observeDownloads() {
        viewModelScope.launch {
            offlineRepository.observeDownloadedSongIds()
                .catch { emit(emptySet()) }
                .collect { ids ->
                    state = state.copy(downloadedSongIds = ids)
                }
        }
    }

    private fun observeNetworkChanges() {
        viewModelScope.launch {
            var wasOffline = !networkMonitor.currentStatus().isOnline
            networkMonitor.status
                .map { it.isOnline }
                .distinctUntilChanged()
                .collect { online ->
                    state = state.copy(isOfflineMode = !online)
                    if (wasOffline && online && (state.isOfflineEmpty || state.isShowingCachedData || state.errorMessage != null)) {
                        reload(silent = state.hasAnyContent)
                    }
                    wasOffline = !online
                }
        }
    }

    fun reload(silent: Boolean = false) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val cached = repository.loadCachedHome()
            if (cached != null && !cached.isEmpty && !state.hasAnyContent) {
                val onlineNow = networkMonitor.currentStatus().isOnline
                state = state.copy(
                    isLoading = false,
                    songs = cached.songs,
                    albums = cached.albums,
                    artists = cached.artists,
                    playlists = cached.playlists,
                    errorCodes = emptyList(),
                    errorMessage = null,
                    isOfflineEmpty = false,
                    isShowingCachedData = !onlineNow
                )
            } else if (!silent && !state.hasAnyContent) {
                state = state.copy(
                    isLoading = true,
                    errorCodes = emptyList(),
                    errorMessage = null,
                    isOfflineEmpty = false
                )
            }

            val onlineNow = networkMonitor.currentStatus().isOnline
            if (!onlineNow) {
                val hasContent = state.hasAnyContent
                state = state.copy(
                    isLoading = false,
                    isOfflineMode = true,
                    isOfflineEmpty = !hasContent,
                    isShowingCachedData = hasContent,
                    errorMessage = if (hasContent) null else NetworkErrorMapper.OFFLINE_ERROR_MESSAGE
                )
                return@launch
            }

            repository.refreshHome()
                .onSuccess { fresh ->
                    state = state.copy(
                        isLoading = false,
                        songs = fresh.songs,
                        albums = fresh.albums,
                        artists = fresh.artists,
                        playlists = fresh.playlists,
                        errorCodes = emptyList(),
                        errorMessage = null,
                        isOfflineEmpty = false,
                        isShowingCachedData = false
                    )
                }
                .onFailure { error ->
                    val hasContent = state.hasAnyContent
                    val offlineError = NetworkErrorMapper.isNetworkUnavailable(error) ||
                        !networkMonitor.currentStatus().isOnline
                    state = state.copy(
                        isLoading = false,
                        errorCodes = emptyList(),
                        isOfflineEmpty = !hasContent && offlineError,
                        isShowingCachedData = hasContent,
                        errorMessage = if (hasContent) {
                            null
                        } else {
                            NetworkErrorMapper.toFriendlyMessage(error, networkMonitor.currentStatus().isOnline)
                        }
                    )
                }
        }
    }

    fun openGenreTop50(genreId: String, genreName: String) {
        val displayGenre = genreName.ifBlank { genreId }.trim()
        if (displayGenre.isBlank()) return
        genreLoadJob?.cancel()

        val cleanId = genreId.trim()
        val localTop = state.songs
            .filter { song ->
                (cleanId.isNotBlank() && song.genreID.equals(cleanId, ignoreCase = true)) ||
                    song.genre.trim().equals(displayGenre, ignoreCase = true)
            }
            .sortedWith(compareByDescending<Song> { it.playCount }.thenByDescending { it.createdAt })
            .take(50)

        state = state.copy(
            selectedGenreTitle = displayGenre,
            selectedGenreSongs = localTop,
            isLoadingGenreSongs = networkMonitor.currentStatus().isOnline
        )

        genreLoadJob = viewModelScope.launch {
            repository.loadTopGenreSongs(genreId = cleanId, genreName = displayGenre)
                .onSuccess { remoteTop ->
                    if (state.selectedGenreTitle == displayGenre) {
                        val merged = remoteTop.ifEmpty { localTop }
                        state = state.copy(
                            selectedGenreSongs = merged,
                            isLoadingGenreSongs = false
                        )
                    }
                }
                .onFailure {
                    if (state.selectedGenreTitle == displayGenre) {
                        state = state.copy(isLoadingGenreSongs = false)
                    }
                }
        }
    }

    fun closeGenreTop50() {
        genreLoadJob?.cancel()
        state = state.copy(
            selectedGenreTitle = null,
            selectedGenreSongs = emptyList(),
            isLoadingGenreSongs = false
        )
    }
}
