package ntu.ntth.grandsoniq.feature.library.viewmodel

import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.PlaylistMember
import ntu.ntth.grandsoniq.core.model.PlaylistRole
import ntu.ntth.grandsoniq.core.model.Song

data class PlaylistDetailUiState(
    val isLoading: Boolean = true,
    val playlist: Playlist = Playlist(),
    val ownerAvatarUrl: String = "",
    val songs: List<Song> = emptyList(),
    val availableSongsToAdd: List<Song> = emptyList(),
    val favoriteSongIds: Set<String> = emptySet(),
    val downloadedSongIds: Set<String> = emptySet(),
    val members: List<PlaylistMember> = emptyList(),
    val currentUserUid: String = "",
    val currentUserRole: PlaylistRole = PlaylistRole.NONE,
    val isSaved: Boolean = false,
    val isOwner: Boolean = false,
    val canSaveAsPersonalCopy: Boolean = false,
    val showSaveAsPersonalDialog: Boolean = false,
    val isSavingPersonalCopy: Boolean = false,
    val saveAsPersonalError: String? = null,
    val clonedPersonalPlaylistId: String? = null,
    val canEdit: Boolean = false,
    val canEditMetadata: Boolean = false,
    val canManageMembers: Boolean = false,
    val canDelete: Boolean = false,
    val canShare: Boolean = false,
    val isReorderingSongs: Boolean = false,
    val addingSongIds: Set<String> = emptySet(),
    val isBatchAddingSongs: Boolean = false,
    val accessBase: ntu.ntth.grandsoniq.core.model.Playlist? = null,
    val inviteMode: Boolean = false,
    val savingAccess: Boolean = false,
    val accessError: String? = null,
    val showMembersSheet: Boolean = false,
    val showMenuSheet: Boolean = false,
    val showShareSheet: Boolean = false,
    val showEditDialog: Boolean = false,
    val isUpdatingPlaylist: Boolean = false,
    val editErrorMessage: String? = null,
    val showDeleteConfirmDialog: Boolean = false,
    val showAddSongsSheet: Boolean = false,
    val isDeleted: Boolean = false,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
)
