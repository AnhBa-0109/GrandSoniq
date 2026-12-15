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
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.network.CatalogHydrator
import ntu.ntth.grandsoniq.feature.library.data.LibraryRepository
import ntu.ntth.grandsoniq.feature.library.data.OfflineMusicRepository
import ntu.ntth.grandsoniq.feature.offline.data.BatchDownloadOutcome
import ntu.ntth.grandsoniq.feature.offline.data.OfflineRepository
import ntu.ntth.grandsoniq.feature.player.data.PlayerRepository
import ntu.ntth.grandsoniq.feature.player.service.PlaybackController
import ntu.ntth.grandsoniq.feature.player.service.QueueAddResult
import javax.inject.Inject

@HiltViewModel
class AlbumDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: LibraryRepository,
    private val playerRepository: PlayerRepository,
    private val catalogHydrator: CatalogHydrator,
    private val playbackController: PlaybackController,
    private val offlineRepository: OfflineRepository,
    private val offlineMusic: OfflineMusicRepository,
    private val appLocaleManager: AppLocaleManager
) : ViewModel() {

    private val albumId: String = savedStateHandle.get<String>("albumId").orEmpty()

    private val _uiState = MutableStateFlow(AlbumDetailUiState())
    val uiState: StateFlow<AlbumDetailUiState> = _uiState.asStateFlow()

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
        if (albumId.isNotBlank()) {
            load(albumId)
        }
    }

    fun load(id: String = albumId) {
        if (id.isBlank()) return
        viewModelScope.launch {
            _uiState.update { current ->
                current.copy(
                    isLoading = current.album.id.isBlank() && current.songs.isEmpty(),
                    errorMessage = null
                )
            }
            runCatching { repository.loadAlbumDetail(id) }
                .onSuccess { data ->
                    val albumPublisher = data.album.publisher ?: catalogHydrator.fetchPublisherById(data.album.publisherId)
                    val resolvedAlbum = if (albumPublisher != null && data.album.publisher == null) {
                        data.album.copy(publisher = albumPublisher)
                    } else {
                        data.album
                    }
                    val resolvedSongs = if (data.songs.any { it.publisher == null && it.publisherId.isNotBlank() }) {
                        val pubIds = data.songs.mapNotNull { it.publisherId.takeIf(String::isNotBlank) }.distinct()
                        val pubsById = catalogHydrator.fetchPublishersByIds(pubIds)
                        data.songs.map { song ->
                            if (song.publisher == null && song.publisherId.isNotBlank()) {
                                song.copy(publisher = pubsById[song.publisherId.trim()] ?: albumPublisher)
                            } else {
                                song
                            }
                        }
                    } else {
                        data.songs
                    }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            album = resolvedAlbum,
                            artist = data.artist,
                            songs = resolvedSongs,
                            isSaved = data.isSaved,
                            favoriteSongIds = data.favoriteSongIds
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            errorMessage = if (current.album.id.isBlank() && current.songs.isEmpty()) {
                                err.localizedMessage ?: appLocaleManager.getString(R.string.album_load_failed)
                            } else {
                                null
                            }
                        )
                    }
                }
        }
    }

    fun playAll(shuffle: Boolean = false) {
        val songs = _uiState.value.songs
        if (songs.isEmpty()) return
        playbackController.playList(songs, shuffle = shuffle, sourceTitle = _uiState.value.album.title)
        viewModelScope.launch { repository.recordSongPlayed(songs.first().id) }
    }

    fun playSong(song: Song) {
        val songs = _uiState.value.songs
        playbackController.playSong(song, songs, sourceTitle = _uiState.value.album.title)
        viewModelScope.launch { repository.recordSongPlayed(song.id) }
    }

    fun toggleShuffle() {
        val songs = _uiState.value.songs
        playbackController.toggleShuffle()
        if (playbackController.snapshot.value.currentSong == null && songs.isNotEmpty()) {
            playAll(shuffle = true)
        }
    }

    fun toggleSaveAlbum() {
        val current = _uiState.value
        if (current.album.id.isBlank()) return
        viewModelScope.launch {
            runCatching { repository.toggleSaveAlbum(current.album.id, current.isSaved) }
                .onSuccess { saved ->
                    _uiState.update {
                        it.copy(
                            isSaved = saved,
                            feedbackMessage = if (saved) {
                                appLocaleManager.getString(R.string.album_saved_msg)
                            } else {
                                appLocaleManager.getString(R.string.album_unsaved_msg)
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            feedbackMessage = err.localizedMessage
                                ?: appLocaleManager.getString(R.string.album_save_err)
                        )
                    }
                }
        }
    }

    fun toggleDownloadAlbum(onPremiumRequired: () -> Unit) =
        toggleDownloads(_uiState.value.songs, onPremiumRequired)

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

    fun openPlaylistPicker() {
        if (_uiState.value.songs.isEmpty() || _uiState.value.isAddingAlbumToPlaylist) return
        _uiState.update { it.copy(showPlaylistPicker = true) }
        loadEditablePlaylists()
    }

    fun closePlaylistPicker() {
        _uiState.update { it.copy(showPlaylistPicker = false) }
    }

    fun loadEditablePlaylists() {
        if (_uiState.value.isLoadingEditablePlaylists) return
        _uiState.update { it.copy(isLoadingEditablePlaylists = true, playlistPickerError = null) }
        viewModelScope.launch {
            val result = playerRepository.loadEditablePlaylists()
            _uiState.update {
                it.copy(
                    editablePlaylists = result.getOrDefault(emptyList()),
                    isLoadingEditablePlaylists = false,
                    playlistPickerError = if (result.isFailure) {
                        appLocaleManager.getString(R.string.player_err_load_playlists)
                    } else {
                        null
                    }
                )
            }
        }
    }

    fun addAlbumToPlaylist(playlist: Playlist) {
        val current = _uiState.value
        if (current.isAddingAlbumToPlaylist || current.isLoadingEditablePlaylists) return
        val songIds = current.songs.map { it.id }.filter { it.isNotBlank() && !it.startsWith("local_") }
        if (songIds.isEmpty()) return
        _uiState.update { it.copy(isAddingAlbumToPlaylist = true, playlistPickerError = null) }
        viewModelScope.launch {
            playerRepository.addSongsToPlaylist(playlist.id, songIds)
                .onSuccess { added ->
                    val message = if (added > 0) {
                        appLocaleManager.getString(R.string.album_playlist_songs_added, added, playlist.name)
                    } else {
                        appLocaleManager.getString(R.string.album_playlist_already_added, playlist.name)
                    }
                    _uiState.update {
                        it.copy(showPlaylistPicker = false, isAddingAlbumToPlaylist = false, feedbackMessage = message)
                    }
                }
                .onFailure {
                    val message = appLocaleManager.getString(R.string.player_err_add_to_playlist)
                    _uiState.update {
                        it.copy(
                            isAddingAlbumToPlaylist = false,
                            playlistPickerError = if (it.showPlaylistPicker) message else null,
                            feedbackMessage = if (it.showPlaylistPicker) it.feedbackMessage else message
                        )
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
