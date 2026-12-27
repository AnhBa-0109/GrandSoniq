package ntu.ntth.grandsoniq.feature.library.viewmodel

import ntu.ntth.grandsoniq.core.model.PlaylistAccessChange
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.common.PlaylistSyncCoordinator
import ntu.ntth.grandsoniq.core.database.UserPreferences
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.LocalDeviceSong
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.network.NetworkErrorMapper
import ntu.ntth.grandsoniq.core.network.NetworkMonitor
import ntu.ntth.grandsoniq.feature.auth.data.AuthRepository
import ntu.ntth.grandsoniq.feature.library.data.LibraryRepository
import ntu.ntth.grandsoniq.feature.library.data.LocalMusicScanner
import ntu.ntth.grandsoniq.feature.offline.data.OfflineRepository
import ntu.ntth.grandsoniq.feature.offline.viewmodel.toOfflinePlayableSong
import ntu.ntth.grandsoniq.feature.player.data.PlayerRepository
import ntu.ntth.grandsoniq.feature.player.service.PlaybackController
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: LibraryRepository,
    private val playerRepository: PlayerRepository,
    private val authRepository: AuthRepository,
    private val localMusicScanner: LocalMusicScanner,
    private val userPreferences: UserPreferences,
    private val playbackController: PlaybackController,
    private val offlineRepository: OfflineRepository,
    private val networkMonitor: NetworkMonitor,
    private val playlistSyncCoordinator: PlaylistSyncCoordinator,
    private val appLocaleManager: AppLocaleManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LibraryUiState(
            hasLocalAudioPermission = localMusicScanner.hasPermission(),
            isSignedIn = authRepository.currentUserUid != null,
            isOfflineMode = !networkMonitor.currentStatus().isOnline
        )
    )
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()
    private var favoriteResolveJob: Job? = null
    private var refreshJob: Job? = null
    private var lastSyncedMutationVersion: Long = -1L
    private val knownFavoriteSongCache = linkedMapOf<String, Song>()
    private var syncedPlayerFavoriteIds: Set<String>? = null

    init {
        observeAuthUser()
        observeFavoriteSongs()
        observeLocalPermissionPrefs()
        observeOfflineDownloads()
        observeNetworkChanges()
        observeDeletedPlaylists()
        observePlaylistMutations()
        refresh()
        if (localMusicScanner.hasPermission()) {
            scanLocalMusic(showFeedback = false)
        }
    }

    private fun observeFavoriteSongs() {
        viewModelScope.launch {
            var lastEmittedFavIds: Set<String>? = null
            playerRepository.observeFavoriteSongIds()
                .catch { emit(emptySet()) }
                .collect { favIds ->
                    val effectiveIds = syncedPlayerFavoriteIds ?: favIds
                    val shouldPreserveOverview = effectiveIds.isEmpty() &&
                        lastEmittedFavIds.isNullOrEmpty() &&
                        _uiState.value.favoriteSongs.isNotEmpty()
                    lastEmittedFavIds = effectiveIds
                    if (!shouldPreserveOverview) {
                        resolveFavoriteSongs(effectiveIds)
                    }
                }
        }
    }

    fun syncFromPlayer(
        playerFavoriteIds: Set<String>,
        knownSongs: List<Song>
    ) {
        knownSongs.forEach { song ->
            if (song.id.isNotBlank()) knownFavoriteSongCache[song.id] = song
        }
        val prev = syncedPlayerFavoriteIds
        if (playerFavoriteIds.isEmpty() && prev.isNullOrEmpty() && _uiState.value.favoriteSongs.isNotEmpty()) {
            return
        }
        syncedPlayerFavoriteIds = playerFavoriteIds
        if (prev != playerFavoriteIds || _uiState.value.favoriteSongs.size != playerFavoriteIds.size) {
            resolveFavoriteSongs(playerFavoriteIds)
        }
    }

    private fun resolveFavoriteSongs(favIds: Set<String>) {
        favoriteResolveJob?.cancel()
        if (favIds.isEmpty()) {
            if (authRepository.currentUserUid != null) {
                _uiState.update { state -> state.copy(favoriteSongs = emptyList()) }
            }
            return
        }
        val currentState = _uiState.value
        (currentState.favoriteSongs + currentState.recentSongs).forEach { song ->
            if (song.id.isNotBlank()) knownFavoriteSongCache[song.id] = song
        }
        val orderedIds = favIds.toList()
        val immediate = orderedIds.mapNotNull { knownFavoriteSongCache[it] }
        if (immediate.isNotEmpty() || currentState.favoriteSongs.isNotEmpty()) {
            _uiState.update { state -> state.copy(favoriteSongs = immediate) }
        }
        val missingIds = orderedIds.filterNot { it in knownFavoriteSongCache || it.startsWith("local_") }
        if (missingIds.isNotEmpty()) {
            favoriteResolveJob = viewModelScope.launch {
                val fetched = runCatching { repository.fetchSongsByIds(missingIds) }
                    .getOrDefault(emptyList())
                fetched.forEach { song ->
                    if (song.id.isNotBlank()) knownFavoriteSongCache[song.id] = song
                }
                val resolved = orderedIds.mapNotNull { knownFavoriteSongCache[it] }
                _uiState.update { state -> state.copy(favoriteSongs = resolved) }
            }
        }
    }

    private fun observeDeletedPlaylists() {
        viewModelScope.launch {
            playlistSyncCoordinator.deletedPlaylistEvents.collect { deletedId ->
                lastSyncedMutationVersion = playlistSyncCoordinator.mutationVersion.value
                _uiState.update { state ->
                    if (state.playlists.none { it.id == deletedId }) state
                    else state.copy(playlists = state.playlists.filterNot { it.id == deletedId })
                }
            }
        }
    }

    private fun observePlaylistMutations() {
        viewModelScope.launch {
            playlistSyncCoordinator.upsertedPlaylistEvents.collect { playlist ->
                if (playlistSyncCoordinator.isDeleted(playlist.id)) return@collect
                val uid = _uiState.value.user.uid.ifBlank { repository.currentUid() }
                if (uid.isBlank() || !isPlaylistOwnedOrJoined(playlist, uid)) return@collect
                if (lastSyncedMutationVersion >= 0L) {
                    lastSyncedMutationVersion = playlistSyncCoordinator.mutationVersion.value
                }
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        errorMessage = null,
                        playlists = mergeUpsertedPlaylist(state.playlists, playlist, uid)
                    )
                }
            }
        }
        viewModelScope.launch {
            playlistSyncCoordinator.libraryRefreshEvents.collect {
                if (_uiState.value.isSignedIn || repository.currentUid().isNotBlank()) {
                    refresh(forceRefresh = true)
                }
            }
        }
    }

    private fun observeAuthUser() {
        viewModelScope.launch {
            authRepository.observeCurrentUser().collect { authUser ->
                val signedIn = authUser != null
                val previousUid = _uiState.value.user.uid
                val newUid = authUser?.uid.orEmpty()
                if (newUid != previousUid) {
                    // Reset sạch dữ liệu thư viện của tài khoản trước đó
                    _uiState.update { state ->
                        state.copy(
                            isSignedIn = signedIn,
                            user = authUser ?: User(
                                uid = "",
                                displayName = appLocaleManager.getString(R.string.library_guest_name),
                                listeningTier = "guest"
                            ),
                            playlists = emptyList(),
                            favoriteSongs = emptyList(),
                            recentSongs = emptyList(),
                            savedAlbums = emptyList(),
                            followingArtists = emptyList()
                        )
                    }
                    refresh()
                } else {
                    _uiState.update { state ->
                        state.copy(
                            isSignedIn = signedIn,
                            user = authUser ?: state.user
                        )
                    }
                }
            }
        }
    }

    private fun observeOfflineDownloads() {
        viewModelScope.launch {
            combine(
                offlineRepository.observeDownloadedSongs().catch { emit(emptyList()) },
                offlineRepository.downloadingSongIds,
                offlineRepository.observeTotalSizeBytes().catch { emit(0L) }
            ) { downloaded, downloadingIds, totalBytes ->
                Triple(downloaded, downloadingIds.size, totalBytes)
            }.collect { (downloaded, downloadingCount, totalBytes) ->
                    _uiState.update {
                    it.copy(
                        downloadedCount = downloaded.size,
                        downloadingCount = downloadingCount,
                        downloadedBytes = totalBytes,
                        downloadedSongIds = downloaded.mapTo(mutableSetOf()) { item -> item.songId },
                        downloadedSongs = downloaded.map { item -> item.toOfflinePlayableSong() }
                    )
                }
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
                    _uiState.update { it.copy(isOfflineMode = !online) }
                    if (wasOffline && online && _uiState.value.errorMessage != null) {
                        refresh(forceRefresh = true)
                    }
                    wasOffline = !online
                }
        }
    }

    fun signOut() {
        authRepository.signOut()
        _uiState.update {
            it.copy(
                isSignedIn = false,
                user = User(
                    uid = "",
                    displayName = appLocaleManager.getString(R.string.library_guest_name),
                    listeningTier = "guest"
                ),
                playlists = emptyList(),
                favoriteSongs = emptyList(),
                recentSongs = emptyList(),
                savedAlbums = emptyList(),
                followingArtists = emptyList(),
                feedbackMessage = appLocaleManager.getString(R.string.library_signed_out_msg)
            )
        }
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

    fun refresh(forceRefresh: Boolean = false) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val versionAtStart = playlistSyncCoordinator.mutationVersion.value
            _uiState.update { current ->
                current.copy(
                    isLoading = !current.hasAnyContent,
                    errorMessage = null
                )
            }
            runCatching { repository.loadLibraryOverview(forceRefresh = forceRefresh) }
                .onSuccess { data ->
                    val currentVersion = playlistSyncCoordinator.mutationVersion.value
                    lastSyncedMutationVersion = versionAtStart
                    _uiState.update { state ->
                        (data.favoriteSongs + data.recentSongs).forEach { song ->
                            if (song.id.isNotBlank()) knownFavoriteSongCache[song.id] = song
                        }
                        val resolvedAvatar = if (
                            state.isSignedIn &&
                            state.user.uid == data.user.uid &&
                            state.user.avatarUrl.isNotBlank() &&
                            (
                                data.user.avatarUrl.isBlank() ||
                                    (data.user.avatarUrl.contains("graph.facebook.com", ignoreCase = true) &&
                                        !data.user.avatarUrl.contains("access_token=", ignoreCase = true))
                                )
                        ) {
                            state.user.avatarUrl
                        } else {
                            data.user.avatarUrl
                        }
                        val mergedFavorites = syncedPlayerFavoriteIds?.takeIf { it.isNotEmpty() }?.let { ids ->
                            ids.mapNotNull { knownFavoriteSongCache[it] }
                        } ?: data.favoriteSongs
                        state.copy(
                            isLoading = false,
                            isOfflineError = false,
                            errorMessage = null,
                            user = data.user.copy(avatarUrl = resolvedAvatar),
                            playlists = data.playlists
                                .filterNot { playlistSyncCoordinator.isDeleted(it.id) }
                                .distinctBy { it.id },
                            favoriteSongs = mergedFavorites,
                            recentSongs = data.recentSongs,
                            savedAlbums = data.savedAlbums,
                            followingArtists = data.followingArtists
                        )
                    }
                    if (currentVersion != versionAtStart) {
                        refresh(forceRefresh = true)
                    }
                }
                .onFailure { err ->
                    val onlineNow = networkMonitor.currentStatus().isOnline
                    val offlineErr = !onlineNow || NetworkErrorMapper.isNetworkUnavailable(err)
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            isOfflineMode = !onlineNow,
                            isOfflineError = offlineErr && !current.hasAnyContent,
                            errorMessage = if (current.hasAnyContent) {
                                null
                            } else {
                                NetworkErrorMapper.toFriendlyMessage(err, onlineNow, appLocaleManager)
                            }
                        )
                    }
                }
        }
    }

    fun syncOnResume() {
        syncLocalPermissionOnResume()
        val hasAccount = _uiState.value.isSignedIn || repository.currentUid().isNotBlank()
        if (hasAccount &&
            lastSyncedMutationVersion != playlistSyncCoordinator.mutationVersion.value &&
            refreshJob?.isActive != true
        ) {
            refresh(forceRefresh = true)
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
                scanLocalMusic(showFeedback = !wasGranted)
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
                    feedbackMessage = appLocaleManager.getString(R.string.library_local_perm_settings_toast)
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
                    feedbackMessage = appLocaleManager.getString(R.string.library_local_perm_missing_toast)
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

    fun createPlaylist(name: String, accessChoice: PlaylistAccessChange) {
        val cleanName = name.trim()
        if (cleanName.isBlank() || _uiState.value.isCreatingPlaylist) return
        _uiState.update { it.copy(isCreatingPlaylist = true) }
        viewModelScope.launch {
            runCatching {
                repository.createPlaylist(name = cleanName, accessChoice = accessChoice)
            }.onSuccess { created ->
                _uiState.update {
                    it.copy(
                        playlists = (listOf(created) + it.playlists).distinctBy { pl -> pl.id },
                        isCreatingPlaylist = false,
                        showCreatePlaylistDialog = false,
                        newlyCreatedPlaylistId = created.id,
                        feedbackMessage = appLocaleManager.getString(
                            R.string.library_playlist_created_msg,
                            created.name
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isCreatingPlaylist = false,
                        feedbackMessage = appLocaleManager.getString(R.string.library_playlist_create_err)
                    )
                }
            }
        }
    }

    fun playSong(song: Song, queue: List<Song>) {
        playbackController.playSong(song, queue, sourceTitle = appLocaleManager.getString(R.string.library_source_title))
    }

    fun playFavorites() {
        val favs = _uiState.value.favoriteSongs
        if (favs.isNotEmpty()) {
            playbackController.playList(
                favs,
                shuffle = false,
                sourceTitle = appLocaleManager.getString(R.string.library_liked_songs_title)
            )
        }
    }

    fun playLocalSong(localSong: LocalDeviceSong, queue: List<LocalDeviceSong> = _uiState.value.localDeviceSongs) {
        val mappedQueue = queue.map { it.toPlayableSong() }
        val target = localSong.toPlayableSong()
        playbackController.playSong(
            song = target,
            queue = mappedQueue.ifEmpty { listOf(target) },
            sourceTitle = appLocaleManager.getString(R.string.library_local_source_title)
        )
    }

    fun toggleFavoriteSong(song: Song) {
        val isFav = _uiState.value.favoriteSongs.any { it.id == song.id }
        if (song.id.isNotBlank()) knownFavoriteSongCache[song.id] = song
        viewModelScope.launch {
            runCatching { repository.toggleFavoriteSong(song.id, isFav) }
                .onSuccess { nowFav ->
                    syncedPlayerFavoriteIds = syncedPlayerFavoriteIds?.let { ids ->
                        if (nowFav) linkedSetOf(song.id) + ids else ids - song.id
                    }
                    _uiState.update { state ->
                        val updatedFavs = if (nowFav) {
                            listOf(song) + state.favoriteSongs.filterNot { it.id == song.id }
                        } else {
                            state.favoriteSongs.filterNot { it.id == song.id }
                        }
                        state.copy(
                            favoriteSongs = updatedFavs,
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

    fun scanLocalMusic(showFeedback: Boolean = true) {
        if (!localMusicScanner.hasPermission()) {
            _uiState.update {
                it.copy(
                    hasLocalAudioPermission = false,
                    showLocalPermissionDialog = showFeedback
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
                    feedbackMessage = if (showFeedback) {
                        appLocaleManager.getString(R.string.library_local_found_count, songs.size)
                    } else {
                        it.feedbackMessage
                    }
                )
            }
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun consumeNewlyCreatedPlaylist() {
        _uiState.update { it.copy(newlyCreatedPlaylistId = null) }
    }

    private fun LocalDeviceSong.toPlayableSong(): Song = Song(
        id = "local_$localId",
        title = title,
        artistName = artistName,
        audioUrl = filePath,
        duration = durationMs
    )

    internal companion object {
        fun isPlaylistOwnedOrJoined(playlist: Playlist, uid: String): Boolean =
            playlist.ownerId == uid ||
                playlist.collaboratorIds.contains(uid) ||
                playlist.memberRoles.containsKey(uid)

        fun mergeUpsertedPlaylist(
            existing: List<Playlist>,
            incoming: Playlist,
            uid: String
        ): List<Playlist> = (listOf(incoming) + existing.filterNot { it.id == incoming.id })
            .sortedWith(
                compareByDescending<Playlist> { isPlaylistOwnedOrJoined(it, uid) }
                    .thenByDescending { it.createdAt }
            )
    }
}
