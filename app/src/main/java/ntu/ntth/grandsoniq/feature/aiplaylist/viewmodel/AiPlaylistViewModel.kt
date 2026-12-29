package ntu.ntth.grandsoniq.feature.aiplaylist.viewmodel

import ntu.ntth.grandsoniq.core.model.PlaylistAccessChange
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.auth.AppPermission
import ntu.ntth.grandsoniq.core.auth.ListeningTier
import ntu.ntth.grandsoniq.core.auth.PermissionCheckResult
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.auth.PermissionDenialReason
import ntu.ntth.grandsoniq.core.auth.QuotaType
import ntu.ntth.grandsoniq.core.auth.StringResArg
import ntu.ntth.grandsoniq.core.auth.TierConfigAndQuotaRepository
import ntu.ntth.grandsoniq.core.common.PlaylistSyncCoordinator
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.feature.aiplaylist.data.AiPlaylistRepository
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiPlaylistFilterSpec
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiPlaylistOutcome
import javax.inject.Inject

@HiltViewModel
class AiPlaylistViewModel @Inject constructor(
    private val aiPlaylistRepository: AiPlaylistRepository,
    private val accessControlManager: AccessControlManager,
    private val tierConfigAndQuotaRepository: TierConfigAndQuotaRepository,
    private val playlistSyncCoordinator: PlaylistSyncCoordinator,
    private val appLocaleManager: AppLocaleManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiPlaylistUiState())
    val uiState: StateFlow<AiPlaylistUiState> = _uiState.asStateFlow()

    private val _events = Channel<AiPlaylistUiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var savedSnapshot: SavedPlaylistSnapshot? = null

    init {
        viewModelScope.launch {
            runCatching { aiPlaylistRepository.warmUpCatalogCache() }
        }
        viewModelScope.launch {
            combine(
                accessControlManager.currentUser,
                tierConfigAndQuotaRepository.config,
                tierConfigAndQuotaRepository.dailyUsage
            ) { user, config, usage ->
                Triple(user, config, usage)
            }.collect { (user, config, usage) ->
                val tier = PermissionChecker.resolveEffectiveTier(user)
                val locked = user != null && PermissionChecker.isLocked(user)
                val expired = PermissionChecker.isPremiumExpired(user)
                val status = PermissionChecker.quotaStatus(user, QuotaType.AI_PLAYLIST, config, usage)
                val currentDenial = (PermissionChecker.check(
                    user = user,
                    permission = AppPermission.GENERATE_AI_PLAYLIST,
                    config = config,
                    usage = usage
                ) as? PermissionCheckResult.Denied)?.localizedWith(appLocaleManager)
                _uiState.update { state ->
                    state.copy(
                        effectiveTier = tier,
                        isSignedIn = user != null,
                        isAccountLocked = locked,
                        isPremiumExpired = expired,
                        quotaStatus = status,
                        denialState = currentDenial
                    )
                }
            }
        }
    }

    fun onPromptChanged(value: String) {
        val clipped = if (value.length <= MAX_PROMPT_CHARS) value else value.take(MAX_PROMPT_CHARS)
        _uiState.update { it.copy(promptInput = clipped, errorMessage = null) }
    }

    fun startEditingPrompt() {
        _uiState.update { it.copy(isEditingPrompt = true, errorMessage = null) }
    }

    fun cancelEditingPrompt() {
        val current = _uiState.value
        if (current.hasSearched && current.activeFilter != null) {
            _uiState.update { it.copy(isEditingPrompt = false, errorMessage = null) }
        }
    }

    fun onQuickPromptSelected(prompt: String) {
        if (!_uiState.value.canSubmitPrompt) {
            reportAccessDenied()
            return
        }
        val clipped = prompt.take(MAX_PROMPT_CHARS)
        _uiState.update { it.copy(promptInput = clipped, errorMessage = null) }
        generate()
    }

    fun onPlaylistTitleChanged(title: String) {
        _uiState.update { it.copy(playlistTitleInput = title.take(MAX_TITLE_CHARS)) }
    }

    fun onDescriptionChanged(description: String) {
        _uiState.update { it.copy(playlistDescription = description) }
    }

    fun onAccessSelected(accessChoice: PlaylistAccessChange) {
        _uiState.update { it.copy(accessChoice = accessChoice) }
    }

    fun onTogglePlayableOnly(enabled: Boolean) {
        _uiState.update { it.copy(playableOnlyForFreeTier = enabled) }
        if (_uiState.value.activeFilter != null) {
            refilterCurrentResult()
        }
    }

    fun generate() {
        val current = _uiState.value
        if (current.isGenerating) return
        if (!current.canSubmitPrompt) {
            reportAccessDenied()
            return
        }
        val prompt = current.promptInput.trim()
        if (prompt.length < MIN_PROMPT_CHARS) {
            _uiState.update {
                it.copy(errorMessage = appLocaleManager.getString(R.string.ai_playlist_err_prompt_short))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    errorMessage = null,
                    denialState = null
                )
            }
            when (val outcome = aiPlaylistRepository.generatePlaylist(prompt, current.playableOnlyForFreeTier)) {
                is AiPlaylistOutcome.Success -> {
                    savedSnapshot = null
                    val res = outcome.result
                    _uiState.update { state ->
                        state.copy(
                            isGenerating = false,
                            lastGeneratedPrompt = res.prompt,
                            accessChoice = null,
                            playlistDescription = "",
                            activeFilter = res.filter,
                            matchedSongs = res.matches,
                            removedSongIds = emptySet(),
                            playlistTitleInput = res.filter.suggestedTitle.ifBlank {
                                appLocaleManager.getString(R.string.ai_playlist_default_name)
                            },
                            effectiveTier = res.effectiveTier,
                            quotaStatus = res.quotaStatus ?: state.quotaStatus,
                            hasSearched = true,
                            isEditingPrompt = false,
                            emptyCatalogMatch = res.emptyCatalogMatch,
                            errorMessage = null,
                            denialState = null
                        )
                    }
                }

                is AiPlaylistOutcome.Denied -> {
                    _uiState.update { state ->
                        state.copy(
                            isGenerating = false,
                            denialState = outcome.check,
                            quotaStatus = outcome.check.quotaStatus ?: state.quotaStatus,
                            errorMessage = outcome.check.message
                        )
                    }
                }

                is AiPlaylistOutcome.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            isGenerating = false,
                            errorMessage = outcome.message
                        )
                    }
                }
            }
        }
    }

    fun removeIncludeGenre(genre: String) {
        updateFilterAndRefilter { it.copy(includeGenres = it.includeGenres.filterNot { g -> g.equals(genre, true) }) }
    }

    fun removeIncludeMood(mood: String) {
        updateFilterAndRefilter { it.copy(includeMoods = it.includeMoods.filterNot { m -> m.equals(mood, true) }) }
    }

    fun removeExcludeGenre(genre: String) {
        updateFilterAndRefilter { it.copy(excludeGenres = it.excludeGenres.filterNot { g -> g.equals(genre, true) }) }
    }

    fun removeExcludeKeyword(keyword: String) {
        updateFilterAndRefilter {
            it.copy(excludeKeywords = it.excludeKeywords.filterNot { k -> k.equals(keyword, true) })
        }
    }

    fun clearBpmRange() {
        updateFilterAndRefilter { it.copy(bpmMin = null, bpmMax = null) }
    }

    fun removeSongFromPreview(songId: String) {
        _uiState.update { it.copy(removedSongIds = it.removedSongIds + songId) }
    }

    fun restoreRemovedSongs() {
        _uiState.update { it.copy(removedSongIds = emptySet()) }
    }

    fun savePlaylist() {
        val current = _uiState.value
        val songs = current.visibleSongs.map { it.song }
        if (current.accessChoice == null || current.isSaving || songs.isEmpty()) return

        val normalizedTitle = current.playlistTitleInput.trim().ifBlank {
            appLocaleManager.getString(R.string.ai_playlist_default_name)
        }
        val signature = SavedPlaylistSignature(
            title = normalizedTitle,
            description = current.playlistDescription.trim(),
            accessChoice = current.accessChoice,
            songIds = songs.map { it.id }
        )
        val cached = savedSnapshot?.takeUnless { playlistSyncCoordinator.isDeleted(it.playlist.id) }
        if (cached != null && cached.signature == signature) {
            viewModelScope.launch {
                _events.send(AiPlaylistUiEvent.PlaylistSaved(cached.playlist.id, cached.playlist.name))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val result = aiPlaylistRepository.savePlaylist(
                name = current.playlistTitleInput,
                description = signature.description,
                songs = songs,
                accessChoice = current.accessChoice
            )
            _uiState.update { it.copy(isSaving = false) }
            result.onSuccess { playlist ->
                savedSnapshot = SavedPlaylistSnapshot(signature, playlist)
                _events.send(AiPlaylistUiEvent.PlaylistSaved(playlist.id, playlist.name))
            }.onFailure { err ->
                _events.send(
                    AiPlaylistUiEvent.ShowFeedback(
                        appLocaleManager.getString(R.string.ai_playlist_err_save)
                    )
                )
            }
        }
    }

    private inline fun updateFilterAndRefilter(transform: (AiPlaylistFilterSpec) -> AiPlaylistFilterSpec) {
        val currentFilter = _uiState.value.activeFilter ?: return
        val updated = transform(currentFilter)
        _uiState.update { it.copy(activeFilter = updated) }
        refilterCurrentResult()
    }

    private fun refilterCurrentResult() {
        val state = _uiState.value
        val filter = state.activeFilter ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefiltering = true) }
            val matches = aiPlaylistRepository.refilterCachedCatalog(
                filter = filter,
                playableOnlyForFreeTier = state.playableOnlyForFreeTier
            )
            _uiState.update {
                it.copy(
                    isRefiltering = false,
                    matchedSongs = matches,
                    removedSongIds = emptySet(),
                    emptyCatalogMatch = matches.isEmpty()
                )
            }
        }
    }

    private fun reportAccessDenied() {
        val current = _uiState.value
        val check = accessControlManager.check(AppPermission.GENERATE_AI_PLAYLIST, emitDenialEvent = false)
        val denial = when {
            check is PermissionCheckResult.Denied -> check
            current.denialState != null -> current.denialState
            current.quotaStatus.isExhausted -> {
                val limit = current.quotaStatus.dailyLimit ?: 0
                PermissionCheckResult.Denied(
                    reason = PermissionDenialReason.DAILY_QUOTA_EXCEEDED,
                    message = appLocaleManager.getString(R.string.ai_playlist_err_quota_reached),
                    quotaStatus = current.quotaStatus,
                    messageRes = R.string.denial_msg_quota_reached,
                    messageArgs = listOf(
                        StringResArg(QuotaType.AI_PLAYLIST.displayNameRes, lowercase = true),
                        limit
                    ),
                    allowUpgradeAction = current.effectiveTier != ListeningTier.PREMIUM
                ).localizedWith(appLocaleManager)
            }
            else -> null
        } ?: return
        accessControlManager.reportDenial(denial)
        _uiState.update { state ->
            state.copy(
                denialState = denial,
                quotaStatus = denial.quotaStatus ?: state.quotaStatus,
                errorMessage = denial.message
            )
        }
    }

    private data class SavedPlaylistSignature(
        val description: String,
        val title: String,
        val accessChoice: PlaylistAccessChange,
        val songIds: List<String>
    )

    private data class SavedPlaylistSnapshot(
        val signature: SavedPlaylistSignature,
        val playlist: Playlist
    )

    private companion object {
        const val MIN_PROMPT_CHARS = 3
        const val MAX_PROMPT_CHARS = 220
        const val MAX_TITLE_CHARS = 60
    }
}
