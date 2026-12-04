package ntu.ntth.grandsoniq.feature.discover.viewmodel

import ntu.ntth.grandsoniq.core.model.Album
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Song

internal data class HomeUiState(
    val isLoading: Boolean = true,
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val errorCodes: List<String> = emptyList(),
    val errorMessage: String? = null,
    val isOfflineMode: Boolean = false,
    val isOfflineEmpty: Boolean = false,
    val isShowingCachedData: Boolean = false,
    val downloadedSongIds: Set<String> = emptySet(),
    val selectedGenreTitle: String? = null,
    val selectedGenreSongs: List<Song> = emptyList(),
    val isLoadingGenreSongs: Boolean = false
) {
    val hasAnyContent: Boolean
        get() = songs.isNotEmpty() || albums.isNotEmpty() || artists.isNotEmpty() || playlists.isNotEmpty()
}
