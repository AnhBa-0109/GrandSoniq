package ntu.ntth.grandsoniq.feature.discover.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.core.common.PlaylistSyncCoordinator
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.HomeBanner
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.network.NetworkErrorMapper
import ntu.ntth.grandsoniq.core.network.NetworkMonitor
import ntu.ntth.grandsoniq.feature.auth.data.AuthRepository
import ntu.ntth.grandsoniq.feature.discover.data.BannerClickOutcome
import ntu.ntth.grandsoniq.feature.discover.data.DiscoverRepository
import ntu.ntth.grandsoniq.feature.discover.data.MusicDnaRepository
import ntu.ntth.grandsoniq.feature.discover.data.UserPersonalizationSnapshot
import ntu.ntth.grandsoniq.feature.discover.data.WeeklyMusicDna
import ntu.ntth.grandsoniq.feature.discover.domain.HomePersonalization
import ntu.ntth.grandsoniq.feature.discover.domain.HomePersonalizationSignals
import ntu.ntth.grandsoniq.feature.offline.data.OfflineRepository
import javax.inject.Inject

internal const val HOME_RECOMMENDATION_REFRESH_INTERVAL_MS = 10 * 60_000L
private const val HOME_RECOMMENDATION_LIMIT = 9

@HiltViewModel
internal class HomeViewModel @Inject constructor(
    private val repository: DiscoverRepository,
    private val networkMonitor: NetworkMonitor,
    private val offlineRepository: OfflineRepository,
    private val authRepository: AuthRepository,
    private val musicDnaRepository: MusicDnaRepository,
    private val playlistSyncCoordinator: PlaylistSyncCoordinator,
    private val appLocaleManager: AppLocaleManager
) : ViewModel() {
    var state by mutableStateOf(HomeUiState())
        private set

    private var loadJob: Job? = null
    private var bannerResolveJob: Job? = null
    private var candidateFetchJob: Job? = null
    private var recommendationRefreshJob: Job? = null
    private var hasReceivedPersonalization = false
    private var lastDiscoveryFetchKey: String = ""

    init {
        observeDownloads()
        observePersonalization()
        observeNetworkChanges()
        observeDeletedPlaylists()
        observeHomeBannersRealtime()
        reload(forceRefresh = false)
    }

    private fun observeHomeBannersRealtime() {
        viewModelScope.launch {
            repository.observeActiveHomeBanners()
                .catch { }
                .collect { liveBanners ->
                    state = state.copy(banners = liveBanners)
                }
        }
    }

    fun dismissNewsBanner() {
        if (state.selectedNewsBanner != null) {
            state = state.copy(selectedNewsBanner = null)
        }
    }

    fun onBannerClick(
        banner: HomeBanner,
        onNavigatePlaylist: (String) -> Unit,
        onNavigateAlbum: (String) -> Unit,
        onNavigateArtist: (String) -> Unit,
        onPlaySong: (Song) -> Unit,
        onTargetUnavailable: (String) -> Unit,
        onNavigatePremium: () -> Unit,
        onNavigateNews: ((HomeBanner) -> Unit)? = null
    ) {
        bannerResolveJob?.cancel()
        if (banner.isPremiumBanner) {
            onNavigatePremium()
            return
        }
        if (banner.isNewsBanner) {
            if (onNavigateNews != null) {
                onNavigateNews(banner)
            } else {
                state = state.copy(selectedNewsBanner = banner)
            }
            return
        }
        bannerResolveJob = viewModelScope.launch {
            val outcome = repository.resolveBannerClickOutcome(
                banner = banner,
                isOnline = networkMonitor.currentStatus().isOnline,
                isPlaylistDeletedLocally = playlistSyncCoordinator::isDeleted,
                cachedSongs = state.songs,
                cachedAlbums = state.albums,
                cachedArtists = state.artists,
                cachedPlaylists = state.playlists
            )
            when (outcome) {
                is BannerClickOutcome.NavigatePlaylist -> onNavigatePlaylist(outcome.playlistId)
                is BannerClickOutcome.NavigateAlbum -> onNavigateAlbum(outcome.albumId)
                is BannerClickOutcome.NavigateArtist -> onNavigateArtist(outcome.artistId)
                is BannerClickOutcome.PlaySong -> onPlaySong(outcome.song)
                is BannerClickOutcome.OpenNewsDetail -> {
                    if (onNavigateNews != null) onNavigateNews(outcome.banner)
                    else state = state.copy(selectedNewsBanner = outcome.banner)
                }
                is BannerClickOutcome.Unavailable -> onTargetUnavailable(outcome.message)
            }
        }
    }

    private fun observeDeletedPlaylists() {
        viewModelScope.launch {
            playlistSyncCoordinator.deletedPlaylistEvents.collect { deletedId ->
                if (state.playlists.any { it.id == deletedId }) {
                    state = state.copy(playlists = state.playlists.filterNot { it.id == deletedId })
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observePersonalization() {
        viewModelScope.launch {
            val userSignalsFlow = authRepository.observeCurrentUser()
                .catch { emit(null) }
                .distinctUntilChangedBy { user -> user.toPersonalizationKey() }
                .mapLatest { user ->
                    val uid = user?.uid.orEmpty()
                    val cloudSignals = if (uid.isNotBlank()) {
                        repository.loadUserPersonalizationSignals(uid)
                    } else {
                        UserPersonalizationSnapshot()
                    }
                    user to cloudSignals
                }

            val weeklyDnaFlow = musicDnaRepository.observeWeeklyMusicDna()
                .catch {
                    emit(
                        runCatching { musicDnaRepository.loadWeeklyMusicDna() }
                            .getOrDefault(WeeklyMusicDna())
                    )
                }
                .distinctUntilChanged()

            combine(userSignalsFlow, weeklyDnaFlow) { (user, cloudSignals), dna ->
                val weeklyArtistPlays = dna.topArtists
                    .filter { it.artistId.isNotBlank() && it.playCount > 0 }
                    .associate { it.artistId to it.playCount }
                val weeklyGenrePlays = dna.topGenres
                    .filter { it.genre.isNotBlank() && it.playCount > 0 }
                    .associate { it.genre to it.playCount }
                val weeklySongPlays = dna.topSongs
                    .filter { it.song.id.isNotBlank() && it.playCount > 0 }
                    .associate { it.song.id to it.playCount }

                HomePersonalizationSignals(
                    preferredArtistIds = (cloudSignals.followingArtistIds + user?.preferredArtistIds.orEmpty()),
                    favoriteSongIds = (cloudSignals.favoriteSongIds + user?.favoriteSongIds.orEmpty()),
                    recentSongIds = (cloudSignals.recentSongIds + user?.recentSongIds.orEmpty()).distinct(),
                    recentPlayCounts = cloudSignals.recentPlayCounts,
                    savedAlbumIds = (cloudSignals.savedAlbumIds + user?.savedAlbumIds.orEmpty()),
                    weeklyArtistPlayCounts = weeklyArtistPlays,
                    weeklyGenrePlayCounts = weeklyGenrePlays,
                    weeklySongPlayCounts = weeklySongPlays,
                    signalReferenceSongs = cloudSignals.signalReferenceSongs
                ) to dna
            }.collect { (signals, dna) ->
                state = state.copy(
                    personalizationSignals = signals,
                    musicDnaSummary = dna
                )
                hasReceivedPersonalization = true
                initializeRecommendations()
                refreshPersonalizedCandidatesIfNeeded(state.songs, signals)
            }
        }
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

    private fun initializeRecommendations() {
        if (!hasReceivedPersonalization || state.songs.isEmpty() || recommendationRefreshJob != null) return
        publishRecommendations()
        recommendationRefreshJob = viewModelScope.launch {
            while (isActive) {
                delay(HOME_RECOMMENDATION_REFRESH_INTERVAL_MS)
                publishRecommendations()
            }
        }
    }

    private fun publishRecommendations() {
        val signals = state.personalizationSignals.copy(
            recentlyRecommendedIds = state.recommendedSongs.mapTo(mutableSetOf()) { it.id }
        )
        state = state.copy(
            recommendedSongs = HomePersonalization.selectPersonalizedSongs(
                songs = state.songs,
                signals = signals,
                limit = HOME_RECOMMENDATION_LIMIT
            )
        )
    }

    fun reload(silent: Boolean = false, forceRefresh: Boolean = state.errorMessage != null) {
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
                    playlists = cached.playlists.filterNot { playlistSyncCoordinator.isDeleted(it.id) },
                    errorCodes = emptyList(),
                    errorMessage = null,
                    isOfflineEmpty = false,
                    isShowingCachedData = !onlineNow
                )
                initializeRecommendations()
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
                    errorMessage = if (hasContent) null else NetworkErrorMapper.toFriendlyMessage(null, false, appLocaleManager)
                )
                return@launch
            }

            val bannersDeferred = viewModelScope.async {
                repository.loadActiveHomeBanners(forceRefresh = forceRefresh)
            }
            repository.refreshHome(forceRefresh = forceRefresh)
                .onSuccess { fresh ->
                    val loadedBanners = bannersDeferred.await()
                    state = state.copy(
                        isLoading = false,
                        songs = fresh.songs,
                        albums = fresh.albums,
                        artists = fresh.artists,
                        playlists = fresh.playlists.filterNot { playlistSyncCoordinator.isDeleted(it.id) },
                        banners = loadedBanners,
                        errorCodes = emptyList(),
                        errorMessage = null,
                        isOfflineEmpty = false,
                        isShowingCachedData = false
                    )
                    initializeRecommendations()
                    refreshPersonalizedCandidatesIfNeeded(fresh.songs, state.personalizationSignals)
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
                            NetworkErrorMapper.toFriendlyMessage(
                                error,
                                networkMonitor.currentStatus().isOnline,
                                appLocaleManager
                            )
                        }
                    )
                }
        }
    }

    private fun refreshPersonalizedCandidatesIfNeeded(
        catalogSongs: List<Song>,
        signals: HomePersonalizationSignals
    ) {
        if (!networkMonitor.currentStatus().isOnline || !signals.hasSignals) return
        val hints = HomePersonalization.extractDiscoveryHints(catalogSongs, signals)
        if (hints.topGenreIds.isEmpty() && hints.topArtistIds.isEmpty()) return

        val fetchKey = "${hints.topGenreIds.joinToString(",")}|${hints.topArtistIds.joinToString(",")}"
        if (fetchKey == lastDiscoveryFetchKey) return
        lastDiscoveryFetchKey = fetchKey

        candidateFetchJob?.cancel()
        candidateFetchJob = viewModelScope.launch {
            val candidates = repository.fetchPersonalizedCandidateSongs(
                genreIds = hints.topGenreIds,
                artistIds = hints.topArtistIds,
                excludeSongIds = signals.recentSongIds.take(10).toSet()
            )
            if (candidates.isEmpty()) return@launch
            val existingIds = state.songs.mapTo(mutableSetOf()) { it.id }
            val newlyDiscovered = candidates.filter { it.id !in existingIds && it.isPubliclyApproved }
            if (newlyDiscovered.isNotEmpty()) {
                state = state.copy(
                    songs = (state.songs + newlyDiscovered).distinctBy { it.id }
                )
                initializeRecommendations()
            }
        }
    }
}

internal data class PersonalizationUserKey(
    val uid: String = "",
    val preferredArtistIds: List<String> = emptyList(),
    val favoriteSongIds: List<String> = emptyList(),
    val recentSongIds: List<String> = emptyList(),
    val savedAlbumIds: List<String> = emptyList()
)

internal fun ntu.ntth.grandsoniq.core.model.User?.toPersonalizationKey(): PersonalizationUserKey =
    PersonalizationUserKey(
        uid = this?.uid.orEmpty(),
        preferredArtistIds = this?.preferredArtistIds.orEmpty(),
        favoriteSongIds = this?.favoriteSongIds.orEmpty(),
        recentSongIds = this?.recentSongIds.orEmpty(),
        savedAlbumIds = this?.savedAlbumIds.orEmpty()
    )
