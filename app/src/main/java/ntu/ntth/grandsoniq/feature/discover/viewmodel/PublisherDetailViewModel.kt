package ntu.ntth.grandsoniq.feature.discover.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.common.PlaylistSyncCoordinator
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.feature.library.data.LibraryRepository
import ntu.ntth.grandsoniq.feature.library.data.OfflineMusicRepository
import ntu.ntth.grandsoniq.feature.offline.data.BatchDownloadOutcome
import ntu.ntth.grandsoniq.feature.offline.data.OfflineRepository
import ntu.ntth.grandsoniq.feature.player.service.PlaybackController
import ntu.ntth.grandsoniq.feature.player.service.QueueAddResult
import javax.inject.Inject
import kotlin.math.max

@HiltViewModel
class PublisherDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: LibraryRepository,
    private val playbackController: PlaybackController,
    private val offlineRepository: OfflineRepository,
    private val offlineMusic: OfflineMusicRepository,
    private val playlistSyncCoordinator: PlaylistSyncCoordinator,
    private val appLocaleManager: AppLocaleManager
) : ViewModel() {

    private val publisherId: String = savedStateHandle.get<String>("publisherId").orEmpty()

    private val _uiState = MutableStateFlow(PublisherDetailUiState())
    val uiState: StateFlow<PublisherDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            offlineMusic.refresh()
            combine(
                offlineRepository.observeDownloadedSongIds().catch { emit(emptySet()) },
                offlineMusic.downloadedSongIds
            ) { roomIds, legacyIds -> roomIds + legacyIds }
                .collect { ids ->
                    _uiState.update { it.copy(downloadedSongIds = ids) }
                }
        }
        viewModelScope.launch {
            playlistSyncCoordinator.deletedPlaylistEvents.collect { deletedId ->
                _uiState.update { state ->
                    if (state.playlists.none { it.id == deletedId }) state
                    else state.copy(playlists = state.playlists.filterNot { it.id == deletedId })
                }
            }
        }
        if (publisherId.isNotBlank()) {
            load(publisherId)
        }
    }

    fun load(id: String = publisherId) {
        if (id.isBlank()) return
        viewModelScope.launch {
            _uiState.update { current ->
                current.copy(
                    isLoading = current.publisher.id.isBlank() && current.topSongs.isEmpty(),
                    errorMessage = null
                )
            }
            runCatching { repository.loadPublisherProfile(id) }
                .onSuccess { data ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            publisher = data.publisher,
                            topSongs = data.topSongs,
                            albums = data.albums,
                            playlists = data.playlists,
                            isFollowing = data.isFollowing,
                            favoriteSongIds = data.favoriteSongIds
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            errorMessage = if (current.publisher.id.isBlank() && current.topSongs.isEmpty()) {
                                err.localizedMessage ?: appLocaleManager.getString(R.string.publisher_load_failed)
                            } else {
                                null
                            }
                        )
                    }
                }
        }
    }

    fun toggleFollow() {
        val current = _uiState.value
        if (current.publisher.id.isBlank()) return
        viewModelScope.launch {
            runCatching { repository.toggleFollowPublisher(current.publisher.id, current.isFollowing) }
                .onSuccess { nowFollowing ->
                    _uiState.update { state ->
                        val delta = if (nowFollowing) 1L else -1L
                        val updatedCount = max(0L, state.publisher.followerCount + delta)
                        state.copy(
                            isFollowing = nowFollowing,
                            publisher = state.publisher.copy(followerCount = updatedCount),
                            feedbackMessage = if (nowFollowing) {
                                appLocaleManager.getString(R.string.publisher_followed_msg, state.publisher.name)
                            } else {
                                appLocaleManager.getString(R.string.publisher_unfollowed_msg, state.publisher.name)
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            feedbackMessage = err.localizedMessage
                                ?: appLocaleManager.getString(R.string.publisher_follow_failed_msg)
                        )
                    }
                }
        }
    }

    fun playAll(shuffle: Boolean = false) {
        val songs = _uiState.value.topSongs
        if (songs.isEmpty()) return
        playbackController.playList(songs, shuffle = shuffle, sourceTitle = _uiState.value.publisher.name)
    }

    fun playSong(song: Song) {
        val songs = _uiState.value.topSongs
        playbackController.playSong(song, songs, sourceTitle = _uiState.value.publisher.name)
    }

    fun toggleShuffle() {
        val songs = _uiState.value.topSongs
        playbackController.toggleShuffle()
        if (playbackController.snapshot.value.currentSong == null && songs.isNotEmpty()) {
            playAll(shuffle = true)
        }
    }

    fun toggleFavoriteSong(song: Song) {
        val isFav = song.id in _uiState.value.favoriteSongIds
        viewModelScope.launch {
            runCatching { repository.toggleFavoriteSong(song.id, isFav) }
                .onSuccess { nowFav ->
                    _uiState.update { state ->
                        val next = if (nowFav) state.favoriteSongIds + song.id else state.favoriteSongIds - song.id
                        state.copy(
                            favoriteSongIds = next,
                            feedbackMessage = if (nowFav) {
                                appLocaleManager.getString(R.string.song_favorite_added)
                            } else {
                                appLocaleManager.getString(R.string.song_favorite_removed)
                            }
                        )
                    }
                }
        }
    }

    fun toggleDownloadSong(song: Song, onPremiumRequired: () -> Unit) =
        toggleDownloads(listOf(song), onPremiumRequired)

    private fun toggleDownloads(songs: List<Song>, onPremiumRequired: () -> Unit) {
        if (songs.isEmpty()) return
        viewModelScope.launch {
            val unique = songs.filter { it.id.isNotBlank() }.distinctBy { it.id }
            val legacyToRemove = unique.filter {
                it.id in offlineMusic.downloadedSongIds.value &&
                    offlineRepository.getLocalAudioPathIfDownloaded(it.id) == null
            }
            if (legacyToRemove.size == unique.size && unique.isNotEmpty()) {
                offlineMusic.toggle(legacyToRemove)
                _uiState.update {
                    it.copy(feedbackMessage = appLocaleManager.getString(R.string.download_removed_msg))
                }
                return@launch
            }
            when (val outcome = offlineRepository.toggleDownloads(unique)) {
                is BatchDownloadOutcome.PremiumRequired -> onPremiumRequired()
                BatchDownloadOutcome.Removed -> {
                    if (legacyToRemove.isNotEmpty()) offlineMusic.toggle(legacyToRemove)
                    _uiState.update {
                        it.copy(feedbackMessage = outcome.feedbackMessage(appLocaleManager))
                    }
                }
                else -> _uiState.update {
                    it.copy(feedbackMessage = outcome.feedbackMessage(appLocaleManager))
                }
            }
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun enqueueSong(song: Song): QueueAddResult = playbackController.enqueueSong(song)

    fun undoEnqueueSong(songId: String) = playbackController.removeLastFromQueueIfMatches(songId)
}
