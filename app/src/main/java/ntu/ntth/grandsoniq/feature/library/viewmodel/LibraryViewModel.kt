package ntu.ntth.grandsoniq.feature.library.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.core.database.UserPreferences
import ntu.ntth.grandsoniq.core.model.LocalDeviceSong
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.feature.library.data.LibraryRepository
import ntu.ntth.grandsoniq.feature.library.data.LocalMusicScanner
import ntu.ntth.grandsoniq.feature.player.service.PlaybackController
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: LibraryRepository,
    private val localMusicScanner: LocalMusicScanner,
    private val userPreferences: UserPreferences,
    private val playbackController: PlaybackController
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LibraryUiState(hasLocalAudioPermission = localMusicScanner.hasPermission())
    )
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    init {
        observeLocalPermissionPrefs()
        refresh()
    }

    private fun observeLocalPermissionPrefs() {
        viewModelScope.launch {
            combine(
                userPreferences.localMusicPermissionDenied,
                userPreferences.localMusicPromptAsked
            ) { denied, asked -> denied to asked }
                .collect { (denied, asked) ->
                    val grantedNow = localMusicScanner.hasPermission()
                    if (grantedNow && denied) {
                        userPreferences.setLocalMusicPermissionDenied(false)
                    }
                    _uiState.update {
                        it.copy(
                            hasLocalAudioPermission = grantedNow,
                            isLocalPermissionDenied = if (grantedNow) false else denied,
                            hasAskedSystemLocalPermission = asked
                        )
                    }
                }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching { repository.loadLibraryOverview() }
                .onSuccess { data ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            user = data.user,
                            playlists = data.playlists,
                            favoriteSongs = data.favoriteSongs,
                            recentSongs = data.recentSongs,
                            savedAlbums = data.savedAlbums,
                            followingArtists = data.followingArtists
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.localizedMessage ?: "Không thể tải thư viện từ Firestore"
                        )
                    }
                }
        }
    }

    fun syncLocalPermissionOnResume() {
        val grantedNow = localMusicScanner.hasPermission()
        val wasGranted = _uiState.value.hasLocalAudioPermission
        _uiState.update {
            it.copy(
                hasLocalAudioPermission = grantedNow,
                isLocalPermissionDenied = if (grantedNow) false else it.isLocalPermissionDenied
            )
        }
        if (grantedNow) {
            viewModelScope.launch {
                userPreferences.setLocalMusicPermissionDenied(false)
            }
            if (!wasGranted || (_uiState.value.selectedFilter == LibraryFilter.LOCAL && !_uiState.value.hasScannedLocal)) {
                scanLocalMusic()
            }
        }
    }

    fun selectFilter(filter: LibraryFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
        if (filter == LibraryFilter.LOCAL) {
            val hasPerm = localMusicScanner.hasPermission()
            _uiState.update { it.copy(hasLocalAudioPermission = hasPerm) }
            if (hasPerm) {
                if (!_uiState.value.hasScannedLocal) {
                    scanLocalMusic()
                }
            } else if (!_uiState.value.isLocalPermissionDenied) {
                _uiState.update { it.copy(showLocalPermissionDialog = true) }
            }
        }
    }

    fun onScanLocalActionClicked() {
        val hasPerm = localMusicScanner.hasPermission()
        _uiState.update { it.copy(hasLocalAudioPermission = hasPerm) }
        if (hasPerm) {
            scanLocalMusic()
        } else {
            _uiState.update { it.copy(showLocalPermissionDialog = true) }
        }
    }

    fun dismissLocalPermissionDialog(markDenied: Boolean) {
        _uiState.update { it.copy(showLocalPermissionDialog = false) }
        if (markDenied) {
            viewModelScope.launch {
                userPreferences.setLocalMusicPermissionDenied(true)
            }
            _uiState.update {
                it.copy(
                    isLocalPermissionDenied = true,
                    feedbackMessage = "Bạn có thể cấp lại quyền quét nhạc trong Cài đặt hồ sơ người dùng."
                )
            }
        }
    }

    fun markSystemLocalPermissionAsked() {
        _uiState.update {
            it.copy(
                showLocalPermissionDialog = false,
                hasAskedSystemLocalPermission = true
            )
        }
        viewModelScope.launch {
            userPreferences.markLocalMusicPromptAsked()
        }
    }

    fun onSystemLocalPermissionResult(granted: Boolean) {
        _uiState.update {
            it.copy(
                hasLocalAudioPermission = granted,
                isLocalPermissionDenied = !granted,
                showLocalPermissionDialog = false
            )
        }
        viewModelScope.launch {
            userPreferences.setLocalMusicPermissionDenied(!granted)
        }
        if (granted) {
            scanLocalMusic()
        } else {
            _uiState.update {
                it.copy(
                    feedbackMessage = "Chưa được cấp quyền đọc nhạc. Bạn có thể bật lại trong Cài đặt hồ sơ người dùng."
                )
            }
        }
    }

    fun toggleSearch() {
        _uiState.update { state ->
            val nextActive = !state.isSearchActive
            state.copy(
                isSearchActive = nextActive,
                searchQuery = if (!nextActive) "" else state.searchQuery
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setCreatePlaylistDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showCreatePlaylistDialog = visible) }
    }

    fun createPlaylist(
        name: String,
        description: String,
        isPublic: Boolean,
        isCollaborative: Boolean
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            runCatching {
                repository.createPlaylist(name, description, isPublic, isCollaborative)
            }.onSuccess { created ->
                _uiState.update {
                    it.copy(
                        playlists = listOf(created) + it.playlists,
                        showCreatePlaylistDialog = false,
                        feedbackMessage = "Đã tạo playlist \"${created.name}\""
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(feedbackMessage = err.localizedMessage ?: "Không thể tạo playlist")
                }
            }
        }
    }

    fun playSong(song: Song, queue: List<Song>) {
        playbackController.playSong(song, queue, sourceTitle = "Thư viện")
        viewModelScope.launch { repository.recordSongPlayed(song.id) }
    }

    fun playFavorites() {
        val favs = _uiState.value.favoriteSongs
        if (favs.isNotEmpty()) {
            playbackController.playList(favs, shuffle = false, sourceTitle = "Bài hát đã thích")
            viewModelScope.launch { repository.recordSongPlayed(favs.first().id) }
        }
    }

    fun playLocalSong(localSong: LocalDeviceSong, queue: List<LocalDeviceSong> = _uiState.value.localDeviceSongs) {
        val mappedQueue = queue.map { it.toPlayableSong() }
        val target = localSong.toPlayableSong()
        playbackController.playSong(
            song = target,
            queue = mappedQueue.ifEmpty { listOf(target) },
            sourceTitle = "Nhạc trên thiết bị"
        )
    }

    fun toggleFavoriteSong(song: Song) {
        val isFav = _uiState.value.favoriteSongs.any { it.id == song.id }
        viewModelScope.launch {
            runCatching { repository.toggleFavoriteSong(song.id, isFav) }
                .onSuccess { nowFav ->
                    _uiState.update { state ->
                        val updatedFavs = if (nowFav) {
                            listOf(song) + state.favoriteSongs.filterNot { it.id == song.id }
                        } else {
                            state.favoriteSongs.filterNot { it.id == song.id }
                        }
                        state.copy(
                            favoriteSongs = updatedFavs,
                            feedbackMessage = if (nowFav) "Đã thêm vào Yêu thích" else "Đã bỏ khỏi Yêu thích"
                        )
                    }
                }
        }
    }

    fun scanLocalMusic() {
        if (!localMusicScanner.hasPermission()) {
            _uiState.update {
                it.copy(
                    hasLocalAudioPermission = false,
                    showLocalPermissionDialog = true
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningLocal = true) }
            val songs = localMusicScanner.scanDeviceSongs()
            _uiState.update {
                it.copy(
                    isScanningLocal = false,
                    hasScannedLocal = true,
                    localDeviceSongs = songs,
                    feedbackMessage = "Tìm thấy ${songs.size} bài nhạc trên thiết bị"
                )
            }
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    private fun LocalDeviceSong.toPlayableSong(): Song = Song(
        id = "local_$localId",
        title = title,
        artistName = artistName,
        audioUrl = filePath,
        duration = durationMs
    )
}
