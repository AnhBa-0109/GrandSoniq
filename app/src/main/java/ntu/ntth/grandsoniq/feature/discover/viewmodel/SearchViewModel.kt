package ntu.ntth.grandsoniq.feature.discover.viewmodel

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.common.PlaylistSyncCoordinator
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.feature.discover.data.SearchRepository
import ntu.ntth.grandsoniq.feature.library.data.LocalMusicScanner
import javax.inject.Inject

@HiltViewModel
internal class SearchViewModel @Inject constructor(
    private val repository: SearchRepository,
    private val localScanner: LocalMusicScanner,
    private val playlistSyncCoordinator: PlaylistSyncCoordinator,
    private val appLocaleManager: AppLocaleManager,
    @ApplicationContext applicationContext: Context
) : ViewModel() {
    private val prefs = applicationContext.getSharedPreferences("grandsoniq_search_prefs", Context.MODE_PRIVATE)
    private var searchJob: Job? = null

    var uiState by mutableStateOf(SearchUiState(recentSearches = loadRecentSearches()))
        private set

    init {
        viewModelScope.launch {
            playlistSyncCoordinator.deletedPlaylistEvents.collect { deletedId ->
                repository.removePlaylistFromMemory(deletedId)
                removeDeletedPlaylistFromUi(deletedId)
                if (uiState.query.isNotBlank()) {
                    searchJob?.cancel()
                    searchJob = viewModelScope.launch {
                        executeSearch(uiState.query)
                    }
                }
            }
        }
    }

    private fun removeDeletedPlaylistFromUi(deletedId: String) {
        val current = uiState
        val removedPlaylists = current.playlists.filter { it.id == deletedId }
        val removedNames = removedPlaylists.map { it.name.trim().lowercase() }.toSet()
        val updatedPlaylists = current.playlists.filterNot { it.id == deletedId }
        val updatedQuickEntities = current.quickEntities.filterNot {
            it is QuickEntityItem.PlaylistItem && it.playlist.id == deletedId
        }
        val updatedTopResult = current.topResult?.takeUnless {
            it is QuickEntityItem.PlaylistItem && it.playlist.id == deletedId
        } ?: updatedPlaylists.firstOrNull()?.let { QuickEntityItem.PlaylistItem(it) }
        val updatedSuggestions = if (removedNames.isEmpty()) {
            current.suggestionTexts
        } else {
            current.suggestionTexts.filterNot { text ->
                text.trim().lowercase() in removedNames &&
                    current.songs.none { it.title.equals(text, ignoreCase = true) } &&
                    current.artists.none { it.name.equals(text, ignoreCase = true) } &&
                    current.albums.none { it.title.equals(text, ignoreCase = true) }
            }
        }
        uiState = current.copy(
            playlists = updatedPlaylists,
            quickEntities = updatedQuickEntities,
            topResult = updatedTopResult,
            suggestionTexts = updatedSuggestions
        )
    }

    fun onQueryChange(newQuery: String, openAllImmediately: Boolean = false) {
        uiState = uiState.copy(
            query = newQuery,
            showAllResults = if (newQuery.isBlank()) false else openAllImmediately,
            selectedTab = SearchResultTab.ALL,
            errorMessage = null
        )
        searchJob?.cancel()

        if (newQuery.isBlank()) {
            uiState = SearchUiState(recentSearches = loadRecentSearches())
            return
        }

        searchJob = viewModelScope.launch {
            if (!openAllImmediately) delay(350L)
            executeSearch(newQuery)
        }
    }

    fun openAllResults(initialTab: SearchResultTab = SearchResultTab.ALL) {
        if (uiState.query.isNotBlank()) {
            saveRecentSearch(uiState.query)
            uiState = uiState.copy(showAllResults = true, selectedTab = initialTab)
        }
    }

    fun backToSuggestions() {
        uiState = uiState.copy(showAllResults = false)
    }

    fun selectTab(tab: SearchResultTab) {
        uiState = uiState.copy(selectedTab = tab)
    }

    fun saveRecentSearch(keyword: String) {
        val clean = keyword.trim()
        if (clean.isBlank()) return
        val updated = (listOf(clean) + uiState.recentSearches.filterNot { it.equals(clean, ignoreCase = true) })
            .take(10)
        prefs.edit().putString("history_list", updated.joinToString("|||")).apply()
        uiState = uiState.copy(recentSearches = updated)
    }

    fun removeRecentSearch(keyword: String) {
        val updated = uiState.recentSearches.filterNot { it == keyword }
        prefs.edit().putString("history_list", updated.joinToString("|||")).apply()
        uiState = uiState.copy(recentSearches = updated)
    }

    fun clearAllRecentSearches() {
        prefs.edit().remove("history_list").apply()
        uiState = uiState.copy(recentSearches = emptyList())
    }

    private fun loadRecentSearches(): List<String> {
        val raw = prefs.getString("history_list", "").orEmpty()
        return if (raw.isBlank()) emptyList() else raw.split("|||").filter { it.isNotBlank() }
    }

    fun retry() {
        if (uiState.query.isNotBlank()) {
            searchJob?.cancel()
            searchJob = viewModelScope.launch { executeSearch(uiState.query, forceRefresh = true) }
        }
    }

    private suspend fun executeSearch(query: String, forceRefresh: Boolean = false) {
        uiState = uiState.copy(isLoading = true, errorMessage = null)
        try {
            val normalizedQuery = repository.normalizeKeyword(query)
            val catalog = repository.loadSearchCatalog(forceRefresh = forceRefresh)
            val allSongs = catalog.songs
            val allArtists = catalog.artists
            val allAlbums = catalog.albums
            val allPlaylists = catalog.playlists
                .filterNot { playlistSyncCoordinator.isDeleted(it.id) }

            // 1. Lọc Bài hát theo tên, nghệ sĩ tham gia & theo lời bài hát
            val titleMatched = allSongs.filter { song ->
                repository.normalizeKeyword(song.title).contains(normalizedQuery) ||
                    song.resolvedArtistNames().any { artistName ->
                        repository.normalizeKeyword(artistName).contains(normalizedQuery)
                    }
            }
            val snippetsMap = mutableMapOf<String, String>()
            val lyricsMatched = allSongs.filter { song ->
                if (song.lyrics.isBlank()) return@filter false
                val line = extractMatchingLyricLine(song.lyrics, normalizedQuery)
                if (line != null) {
                    snippetsMap[song.id] = line
                    true
                } else {
                    false
                }
            }
            val combinedSongs = (titleMatched + lyricsMatched).distinctBy { it.id }

            // 2. Lọc Nghệ sĩ, Nhà phát hành, Album, Playlist (chỉ lấy playlist công khai và chưa bị xóa)
            val matchedArtists = allArtists.filter {
                repository.normalizeKeyword(it.name).contains(normalizedQuery)
            }
            val matchedPublishers = catalog.publishers.filter {
                repository.normalizeKeyword(it.name).contains(normalizedQuery)
            }
            val matchedAlbums = allAlbums.filter {
                repository.normalizeKeyword(it.title).contains(normalizedQuery)
            }
            val matchedPlaylists = allPlaylists.filter {
                it.isPublic && repository.normalizeKeyword(it.name).contains(normalizedQuery)
            }

            // 3. Lọc Nhạc trên máy
            val matchedLocalSongs = runCatching {
                localScanner.scanDeviceSongs().filter {
                    repository.normalizeKeyword(it.title).contains(normalizedQuery) ||
                        repository.normalizeKeyword(it.artistName).contains(normalizedQuery)
                }
            }.getOrDefault(emptyList())

            // 4. Chọn "Kết quả phù hợp nhất"
            val bestMatch: QuickEntityItem? =
                titleMatched.firstOrNull()?.let { QuickEntityItem.SongItem(it) }
                    ?: matchedArtists.firstOrNull()?.let { QuickEntityItem.ArtistItem(it) }
                    ?: matchedPublishers.firstOrNull()?.let { QuickEntityItem.PublisherItem(it) }
                    ?: matchedAlbums.firstOrNull()?.let { QuickEntityItem.AlbumItem(it) }
                    ?: matchedPlaylists.firstOrNull()?.let { QuickEntityItem.PlaylistItem(it) }
                    ?: lyricsMatched.firstOrNull()?.let { QuickEntityItem.SongItem(it) }

            // 5. Tạo 3 dòng gợi ý chữ & 3 dòng truy cập nhanh chủ thể
            val mixedTexts = buildList {
                matchedArtists.forEach { add(it.name) }
                matchedPublishers.forEach { add(it.name) }
                matchedAlbums.forEach { add(it.title) }
                matchedPlaylists.forEach { add(it.name) }
                combinedSongs.forEach { add(it.title) }
            }.distinctBy { it.lowercase() }.take(3)

            val mixedEntities = buildList<QuickEntityItem> {
                matchedArtists.firstOrNull()?.let { add(QuickEntityItem.ArtistItem(it)) }
                matchedPublishers.firstOrNull()?.let { add(QuickEntityItem.PublisherItem(it)) }
                matchedAlbums.firstOrNull()?.let { add(QuickEntityItem.AlbumItem(it)) }
                combinedSongs.firstOrNull()?.let { add(QuickEntityItem.SongItem(it)) }
                matchedPlaylists.firstOrNull()?.let { if (size < 3) add(QuickEntityItem.PlaylistItem(it)) }
                matchedArtists.drop(1).forEach { if (size < 3) add(QuickEntityItem.ArtistItem(it)) }
                matchedPublishers.drop(1).forEach { if (size < 3) add(QuickEntityItem.PublisherItem(it)) }
                matchedAlbums.drop(1).forEach { if (size < 3) add(QuickEntityItem.AlbumItem(it)) }
                combinedSongs.drop(1).forEach { if (size < 3) add(QuickEntityItem.SongItem(it)) }
            }.take(3)

            uiState = uiState.copy(
                isLoading = false,
                suggestionTexts = mixedTexts,
                quickEntities = mixedEntities,
                topResult = bestMatch,
                titleMatchedSongs = titleMatched,
                lyricsMatchedSongs = lyricsMatched,
                matchedLyricsSnippets = snippetsMap,
                songs = combinedSongs,
                artists = matchedArtists,
                publishers = matchedPublishers,
                albums = matchedAlbums,
                playlists = matchedPlaylists,
                localSongs = matchedLocalSongs
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            uiState = uiState.copy(
                isLoading = false,
                errorMessage = e.localizedMessage ?: appLocaleManager.getString(R.string.search_error_generic)
            )
        }
    }

    private fun extractMatchingLyricLine(lyrics: String, normalizedQuery: String): String? {
        for (line in lyrics.lines()) {
            val clean = line.trim()
            if (clean.isNotEmpty() && repository.normalizeKeyword(clean).contains(normalizedQuery)) {
                return clean
            }
        }
        return null
    }
}
