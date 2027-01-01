package ntu.ntth.grandsoniq.core.common

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ntu.ntth.grandsoniq.core.model.Playlist
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Điều phối sự kiện thay đổi Playlist trên toàn ứng dụng để mọi màn hình (Khám phá, Tìm kiếm,
 * Trang chủ, Thư viện) đồng bộ ngay lập tức dữ liệu sau khi tạo, cập nhật hoặc xóa trên Firestore.
 */
@Singleton
class PlaylistSyncCoordinator @Inject constructor() {

    private val _deletedPlaylistIds = MutableStateFlow<Set<String>>(emptySet())
    val deletedPlaylistIds: StateFlow<Set<String>> = _deletedPlaylistIds.asStateFlow()

    private val _deletedPlaylistEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val deletedPlaylistEvents: SharedFlow<String> = _deletedPlaylistEvents.asSharedFlow()

    private val _upsertedPlaylistEvents = MutableSharedFlow<Playlist>(extraBufferCapacity = 16)
    val upsertedPlaylistEvents: SharedFlow<Playlist> = _upsertedPlaylistEvents.asSharedFlow()

    private val _libraryRefreshEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 16)
    val libraryRefreshEvents: SharedFlow<Unit> = _libraryRefreshEvents.asSharedFlow()

    private val _artistFollowEvents = MutableSharedFlow<Pair<String, Boolean>>(extraBufferCapacity = 16)
    val artistFollowEvents: SharedFlow<Pair<String, Boolean>> = _artistFollowEvents.asSharedFlow()

    private val _songFavoriteEvents = MutableSharedFlow<Pair<String, Boolean>>(extraBufferCapacity = 16)
    val songFavoriteEvents: SharedFlow<Pair<String, Boolean>> = _songFavoriteEvents.asSharedFlow()

    private val _albumSaveEvents = MutableSharedFlow<Pair<String, Boolean>>(extraBufferCapacity = 16)
    val albumSaveEvents: SharedFlow<Pair<String, Boolean>> = _albumSaveEvents.asSharedFlow()

    private val _recentPlayEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val recentPlayEvents: SharedFlow<String> = _recentPlayEvents.asSharedFlow()

    private val _earlySkipEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val earlySkipEvents: SharedFlow<String> = _earlySkipEvents.asSharedFlow()

    private val _mutationVersion = MutableStateFlow(0L)
    val mutationVersion: StateFlow<Long> = _mutationVersion.asStateFlow()

    fun notifyPlaylistUpserted(playlist: Playlist) {
        val cleanId = playlist.id.trim()
        if (cleanId.isBlank()) return
        val normalized = if (playlist.id == cleanId) playlist else playlist.copy(id = cleanId)
        _deletedPlaylistIds.update { it - cleanId }
        _mutationVersion.update { it + 1L }
        _upsertedPlaylistEvents.tryEmit(normalized)
    }

    fun notifyLibraryRefreshNeeded() {
        _mutationVersion.update { it + 1L }
        _libraryRefreshEvents.tryEmit(Unit)
    }

    fun notifyArtistFollowChanged(artistId: String, isFollowing: Boolean) {
        val cleanId = artistId.trim()
        if (cleanId.isNotBlank()) _artistFollowEvents.tryEmit(cleanId to isFollowing)
    }

    fun notifySongFavoriteChanged(songId: String, isFavorite: Boolean) {
        val cleanId = songId.trim()
        if (cleanId.isNotBlank()) _songFavoriteEvents.tryEmit(cleanId to isFavorite)
    }

    fun notifyAlbumSaveChanged(albumId: String, isSaved: Boolean) {
        val cleanId = albumId.trim()
        if (cleanId.isNotBlank()) _albumSaveEvents.tryEmit(cleanId to isSaved)
    }

    fun notifySongPlayed(songId: String) {
        val cleanId = songId.trim()
        if (cleanId.isNotBlank() && !cleanId.startsWith("local_")) {
            _recentPlayEvents.tryEmit(cleanId)
        }
    }

    fun notifySongSkippedEarly(songId: String) {
        val cleanId = songId.trim()
        if (cleanId.isNotBlank() && !cleanId.startsWith("local_")) {
            _earlySkipEvents.tryEmit(cleanId)
        }
    }

    fun notifyPlaylistDeleted(playlistId: String) {
        val cleanId = playlistId.trim()
        if (cleanId.isBlank()) return
        _deletedPlaylistIds.update { it + cleanId }
        _mutationVersion.update { it + 1L }
        _deletedPlaylistEvents.tryEmit(cleanId)
    }

    fun isDeleted(playlistId: String): Boolean = playlistId in _deletedPlaylistIds.value
}
