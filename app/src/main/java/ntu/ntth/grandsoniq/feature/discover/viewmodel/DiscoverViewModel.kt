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
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.common.PlaylistSyncCoordinator
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.network.NetworkErrorMapper
import ntu.ntth.grandsoniq.core.network.NetworkMonitor
import ntu.ntth.grandsoniq.feature.discover.data.DiscoverRepository
import ntu.ntth.grandsoniq.feature.offline.data.OfflineRepository
import ntu.ntth.grandsoniq.feature.player.data.PlayerRepository
import javax.inject.Inject

internal data class DiscoverGenre(
    val id: String,
    val name: String,
    val coverUrl: String = ""
)

internal data class DiscoverList<T>(
    val items: List<T> = emptyList(),
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val errorMessage: String? = null,
    val isOfflineError: Boolean = false
)

@HiltViewModel
internal class DiscoverViewModel @Inject constructor(
    private val repository: DiscoverRepository,
    private val playerRepository: PlayerRepository,
    private val networkMonitor: NetworkMonitor,
    private val offlineRepository: OfflineRepository,
    private val appLocaleManager: AppLocaleManager,
    private val playlistSyncCoordinator: PlaylistSyncCoordinator
) : ViewModel() {
    private var genreLoad: Job? = null
    private var chartJob: Job? = null
    private var expandedChart = false
    private var favoriteResolveJob: Job? = null
    private val knownSongCache = linkedMapOf<String, Song>()
    private var remoteFavoriteIds: Set<String> = emptySet()
    private var syncedPlayerFavoriteIds: Set<String>? = null

    var chart by mutableStateOf(DiscoverList<Song>())
        private set
    var releases by mutableStateOf(DiscoverList<Song>())
        private set
    var genres by mutableStateOf(DiscoverList<DiscoverGenre>())
        private set
    var genreSongs by mutableStateOf(DiscoverList<Song>())
        private set
    var genreSongsId by mutableStateOf<String?>(null)
        private set
    var isOfflineMode by mutableStateOf(false)
        private set
    var downloadedSongIds by mutableStateOf<Set<String>>(emptySet())
        private set
    var favoriteSongIds by mutableStateOf<Set<String>>(emptySet())
        private set
    var favoriteSongs by mutableStateOf<List<Song>>(emptyList())
        private set

    val isOfflineOverviewEmpty: Boolean
        get() = !chart.isLoading && !releases.isLoading && !genres.isLoading &&
            chart.items.isEmpty() && releases.items.isEmpty() && genres.items.isEmpty() &&
            (isOfflineMode || chart.isOfflineError || releases.isOfflineError || genres.isOfflineError) &&
            (chart.hasError || releases.hasError || genres.hasError)

    init {
        observeDownloads()
        observeFavorites()
        observeNetworkChanges()
        viewModelScope.launch {
            playlistSyncCoordinator.libraryRefreshEvents.collect {
                loadChart(forceRefresh = true)
                loadReleases(forceRefresh = true)
            }
        }
        loadAll(forceRefresh = false)
    }

    private fun observeFavorites() {
        viewModelScope.launch {
            playerRepository.observeFavoriteSongIds()
                .catch { emit(emptySet()) }
                .collect { ids ->
                    remoteFavoriteIds = ids
                    val effectiveIds = syncedPlayerFavoriteIds ?: ids
                    favoriteSongIds = effectiveIds
                    resolveFavoriteSongsForIds(effectiveIds)
                }
        }
    }

    /**
     * Đồng bộ tức thì danh sách ID bài hát yêu thích và metadata bài hát đang phát từ Player/MiniPlayer
     * để màn hình Khám phá luôn khớp real-time với PlayerScreen (kể cả khi đang phát bài từ màn khác hoặc offline).
     */
    fun syncFromPlayer(
        playerFavoriteIds: Set<String>,
        knownSongs: List<Song>
    ) {
        rememberSongs(knownSongs)
        val previous = syncedPlayerFavoriteIds
        syncedPlayerFavoriteIds = playerFavoriteIds
        if (previous != playerFavoriteIds || favoriteSongIds != playerFavoriteIds || favoriteSongs.size < playerFavoriteIds.size) {
            favoriteSongIds = playerFavoriteIds
            resolveFavoriteSongsForIds(playerFavoriteIds)
        }
    }

    private fun rememberSongs(songs: List<Song>) {
        songs.forEach { song ->
            if (song.id.isNotBlank()) {
                knownSongCache[song.id] = song
            }
        }
    }

    private fun resolveFavoriteSongsForIds(ids: Set<String>) {
        favoriteResolveJob?.cancel()
        if (ids.isEmpty()) {
            favoriteSongs = emptyList()
            return
        }
        rememberSongs(favoriteSongs + chart.items + releases.items + genreSongs.items)
        val orderedIds = ids.toList()
        val immediate = orderedIds.mapNotNull { knownSongCache[it] }
        if (immediate.isNotEmpty() || favoriteSongs.isNotEmpty()) {
            favoriteSongs = immediate
        }
        val missingIds = orderedIds.filterNot { it in knownSongCache || it.startsWith("local_") }
        if (missingIds.isNotEmpty()) {
            favoriteResolveJob = viewModelScope.launch {
                val fetched = repository.resolveSongsByIds(missingIds)
                rememberSongs(fetched)
                if (favoriteSongIds == ids) {
                    favoriteSongs = orderedIds.mapNotNull { knownSongCache[it] }
                }
            }
        }
    }

    fun toggleFavorite(song: Song) {
        if (song.id.isBlank()) return
        rememberSongs(listOf(song))
        val wasFavorite = song.id in favoriteSongIds
        val optimisticIds = if (wasFavorite) {
            favoriteSongIds - song.id
        } else {
            (linkedSetOf(song.id) + favoriteSongIds)
        }
        syncedPlayerFavoriteIds = optimisticIds
        favoriteSongIds = optimisticIds
        favoriteSongs = if (wasFavorite) {
            favoriteSongs.filterNot { it.id == song.id }
        } else {
            (listOf(song) + favoriteSongs).distinctBy { it.id }
        }
        viewModelScope.launch {
            playerRepository.toggleFavoriteSong(song.id)
                .onFailure {
                    // Nếu thao tác thất bại (vd: offline/thiếu quyền), đồng bộ lại theo nguồn chuẩn
                    syncedPlayerFavoriteIds = null
                    favoriteSongIds = remoteFavoriteIds
                    resolveFavoriteSongsForIds(remoteFavoriteIds)
                }
        }
    }

    private fun observeDownloads() {
        viewModelScope.launch {
            offlineRepository.observeDownloadedSongIds()
                .catch { emit(emptySet()) }
                .collect { ids -> downloadedSongIds = ids }
        }
    }

    private fun observeNetworkChanges() {
        viewModelScope.launch {
            var wasOffline = !networkMonitor.currentStatus().isOnline
            networkMonitor.status
                .map { it.isOnline }
                .distinctUntilChanged()
                .collect { online ->
                    isOfflineMode = !online
                    if (wasOffline && online) {
                        // Reuse today's chart on reconnect unless its last load failed.
                        loadChart()
                        loadReleases(forceRefresh = true)
                        loadGenres(forceRefresh = true)
                        genreSongsId?.let { activeGenreId ->
                            if (genreSongs.hasError || genreSongs.items.isEmpty()) {
                                loadGenre(activeGenreId)
                            }
                        }
                        if (favoriteSongIds.isNotEmpty() && favoriteSongs.size < favoriteSongIds.size) {
                            resolveFavoriteSongsForIds(favoriteSongIds)
                        }
                    }
                    wasOffline = !online
                }
        }
    }

    private fun loadAll(forceRefresh: Boolean) {
        loadChart(forceRefresh = forceRefresh)
        loadReleases(forceRefresh = forceRefresh)
        loadGenres(forceRefresh = forceRefresh)
    }

    fun retryAll() {
        loadAll(forceRefresh = true)
    }


    fun setChartExpanded(expanded: Boolean) {
        expandedChart = expanded
        if (expanded || chartJob?.isActive != true) loadChart()
    }

    fun loadChart(forceRefresh: Boolean = chart.hasError) {
        chartJob?.cancel()
        chartJob = viewModelScope.launch {
            loadSectionWithCache(
                readCache = { repository.readCachedChart() },
                refresh = { repository.refreshChart(forceRefresh = forceRefresh, expanded = expandedChart) },
                currentState = { chart },
                updateState = { chart = it }
            )
        }
    }

    fun loadReleases(forceRefresh: Boolean = releases.hasError) {
        viewModelScope.launch {
            loadSectionWithCache(
                readCache = { repository.readCachedReleases() },
                refresh = { repository.refreshReleases(forceRefresh = forceRefresh) },
                currentState = { releases },
                updateState = { releases = it }
            )
        }
    }

    fun loadGenres(forceRefresh: Boolean = genres.hasError) {
        viewModelScope.launch {
            loadSectionWithCache(
                readCache = {
                    repository.readCachedGenreShowcase().map { (id, name, coverUrl) ->
                        DiscoverGenre(id = id, name = name, coverUrl = coverUrl)
                    }
                },
                refresh = {
                    repository.refreshGenreShowcase(forceRefresh = forceRefresh).map { list ->
                        list.map { (id, name, coverUrl) ->
                            DiscoverGenre(id = id, name = name, coverUrl = coverUrl)
                        }
                    }
                },
                currentState = { genres },
                updateState = { genres = it }
            )
        }
    }

    fun loadGenre(genreId: String) {
        genreLoad?.cancel()
        if (genreSongsId != genreId) genreSongs = DiscoverList()
        genreSongsId = genreId
        genreLoad = viewModelScope.launch {
            loadSectionWithCache(
                readCache = { repository.readCachedGenreSongs(genreId) },
                refresh = { repository.loadGenreSongs(genreId) },
                currentState = { genreSongs },
                updateState = { genreSongs = it }
            )
        }
    }

    private suspend fun <T : Any> loadSectionWithCache(
        readCache: suspend () -> List<T>,
        refresh: suspend () -> Result<List<T>>,
        currentState: () -> DiscoverList<T>,
        updateState: (DiscoverList<T>) -> Unit
    ) {
        val cached = readCache()
        val onlineNow = networkMonitor.currentStatus().isOnline
        if (cached.isNotEmpty()) {
            updateState(DiscoverList(items = cached, isLoading = false, hasError = false))
        } else {
            val currentItems = currentState().items
            updateState(
                DiscoverList(
                    items = currentItems,
                    isLoading = onlineNow && currentItems.isEmpty(),
                    hasError = false
                )
            )
        }

        if (!onlineNow) {
            val existing = currentState().items.ifEmpty { cached }
            updateState(
                if (existing.isNotEmpty()) {
                    DiscoverList(items = existing, isLoading = false, hasError = false)
                } else {
                    DiscoverList(
                        items = emptyList(),
                        isLoading = false,
                        hasError = true,
                        errorMessage = appLocaleManager.getString(R.string.error_network_offline),
                        isOfflineError = true
                    )
                }
            )
            return
        }

        refresh()
            .onSuccess { fresh ->
                updateState(DiscoverList(items = fresh, isLoading = false, hasError = false))
            }
            .onFailure { error ->
                val fallbackItems = currentState().items.ifEmpty { cached }
                if (fallbackItems.isNotEmpty()) {
                    updateState(DiscoverList(items = fallbackItems, isLoading = false, hasError = false))
                } else {
                    val onlineAfter = networkMonitor.currentStatus().isOnline
                    val isOfflineErr = !onlineAfter || NetworkErrorMapper.isNetworkUnavailable(error)
                    updateState(
                        DiscoverList(
                            items = emptyList(),
                            isLoading = false,
                            hasError = true,
                            errorMessage = NetworkErrorMapper.toFriendlyMessage(error, onlineAfter, appLocaleManager),
                            isOfflineError = isOfflineErr
                        )
                    )
                }
            }
    }
}
