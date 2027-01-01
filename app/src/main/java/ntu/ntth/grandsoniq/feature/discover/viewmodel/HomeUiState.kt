package ntu.ntth.grandsoniq.feature.discover.viewmodel

import ntu.ntth.grandsoniq.core.model.Album
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.HomeBanner
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.feature.discover.data.WeeklyMusicDna
import ntu.ntth.grandsoniq.feature.discover.domain.HomePersonalizationSignals

internal data class HomeUiState(
    val isLoading: Boolean = true,
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val playlistReferenceSongs: List<Song> = emptyList(),
    val banners: List<HomeBanner> = emptyList(),
    val selectedNewsBanner: HomeBanner? = null,
    val errorCodes: List<String> = emptyList(),
    val errorMessage: String? = null,
    val isOfflineMode: Boolean = false,
    val isOfflineEmpty: Boolean = false,
    val isShowingCachedData: Boolean = false,
    val downloadedSongIds: Set<String> = emptySet(),
    val personalizationSignals: HomePersonalizationSignals = HomePersonalizationSignals(),
    val musicDnaSummary: WeeklyMusicDna? = null,
    val recommendedSongs: List<Song> = emptyList()
) {
    val hasAnyContent: Boolean
        get() = songs.isNotEmpty() || albums.isNotEmpty() || artists.isNotEmpty() || playlists.isNotEmpty()
}
