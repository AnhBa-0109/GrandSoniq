package ntu.ntth.grandsoniq.feature.discover.viewmodel

import ntu.ntth.grandsoniq.core.model.Album
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Publisher
import ntu.ntth.grandsoniq.core.model.Song

data class PublisherDetailUiState(
    val isLoading: Boolean = true,
    val publisher: Publisher = Publisher(),
    val playlists: List<Playlist> = emptyList(),
    val albums: List<Album> = emptyList(),
    val topSongs: List<Song> = emptyList(),
    val isFollowing: Boolean = false,
    val favoriteSongIds: Set<String> = emptySet(),
    val downloadedSongIds: Set<String> = emptySet(),
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
)
