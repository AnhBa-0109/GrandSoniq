package ntu.ntth.grandsoniq.feature.aiplaylist.viewmodel

import ntu.ntth.grandsoniq.core.model.PlaylistAccessChange
import ntu.ntth.grandsoniq.core.auth.ListeningTier
import ntu.ntth.grandsoniq.core.auth.PermissionCheckResult
import ntu.ntth.grandsoniq.core.auth.QuotaStatus
import ntu.ntth.grandsoniq.core.auth.QuotaType
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiMatchLevel
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiMatchedSong
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiPlaylistFilterSpec

data class AiPlaylistUiState(
    val promptInput: String = "",
    val playlistTitleInput: String = "",
    val lastGeneratedPrompt: String = "",
    val playlistDescription: String = "",
    val accessChoice: PlaylistAccessChange? = null,
    val playableOnlyForFreeTier: Boolean = false,
    val isGenerating: Boolean = false,
    val isRefiltering: Boolean = false,
    val isSaving: Boolean = false,
    val effectiveTier: ListeningTier = ListeningTier.GUEST,
    val isSignedIn: Boolean = false,
    val isAccountLocked: Boolean = false,
    val isPremiumExpired: Boolean = false,
    val quotaStatus: QuotaStatus = QuotaStatus(
        type = QuotaType.AI_PLAYLIST,
        usedToday = 0,
        dailyLimit = 0,
        dateKey = ""
    ),
    val activeFilter: AiPlaylistFilterSpec? = null,
    val matchedSongs: List<AiMatchedSong> = emptyList(),
    val removedSongIds: Set<String> = emptySet(),
    val hasSearched: Boolean = false,
    val isEditingPrompt: Boolean = false,
    val emptyCatalogMatch: Boolean = false,
    val errorMessage: String? = null,
    val denialState: PermissionCheckResult.Denied? = null
) {
    val isPremiumRequired: Boolean
        get() = isSignedIn &&
            !isAccountLocked &&
            effectiveTier != ListeningTier.PREMIUM &&
            (quotaStatus.dailyLimit ?: 0) <= 0

    val isShowingResults: Boolean
        get() = hasSearched && activeFilter != null && !isEditingPrompt

    val canSubmitPrompt: Boolean
        get() = isSignedIn && !isAccountLocked && !quotaStatus.isExhausted

    val visibleSongs: List<AiMatchedSong>
        get() = matchedSongs.filterNot { it.song.id in removedSongIds }

    val exactMatchCount: Int
        get() = visibleSongs.count { it.matchLevel == AiMatchLevel.EXACT }

    val relaxedMatchCount: Int
        get() = visibleSongs.count { it.matchLevel == AiMatchLevel.RELAXED }
}

sealed interface AiPlaylistUiEvent {
    data class PlaylistSaved(val playlistId: String, val playlistName: String) : AiPlaylistUiEvent
    data class ShowFeedback(val message: String) : AiPlaylistUiEvent
}
