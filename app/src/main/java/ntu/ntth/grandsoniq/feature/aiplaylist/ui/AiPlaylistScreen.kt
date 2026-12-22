package ntu.ntth.grandsoniq.feature.aiplaylist.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import ntu.ntth.grandsoniq.ui.theme.MontserratFontFamily
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.auth.ListeningTier
import ntu.ntth.grandsoniq.core.auth.QuotaStatus
import ntu.ntth.grandsoniq.core.auth.QuotaType
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.GrandSoniqSnackbarHost
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.core.ui.showFeedback
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiMatchLevel
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiMatchReason
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiMatchedSong
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiPlaylistFilterSpec
import ntu.ntth.grandsoniq.feature.aiplaylist.viewmodel.AiPlaylistUiEvent
import ntu.ntth.grandsoniq.feature.aiplaylist.viewmodel.AiPlaylistUiState
import ntu.ntth.grandsoniq.feature.aiplaylist.viewmodel.AiPlaylistViewModel
import ntu.ntth.grandsoniq.ui.theme.BrowseDesign
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import ntu.ntth.grandsoniq.ui.theme.HomeDesign

@Composable
fun AiPlaylistRoute(
    onBack: () -> Unit,
    onOpenPlaylistDetail: (playlistId: String) -> Unit,
    onOpenAuth: () -> Unit,
    onOpenPremium: () -> Unit,
    onPlaySongs: (songs: List<Song>, sourceTitle: String) -> Unit,
    onPlaySingleSong: (song: Song, queue: List<Song>) -> Unit,
    onPlaylistSavedMessage: ((String) -> Unit)? = null,
    viewModel: AiPlaylistViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources by rememberUpdatedState(LocalResources.current)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is AiPlaylistUiEvent.PlaylistSaved -> {
                    val savedMsg = resources.getString(R.string.ai_playlist_saved_toast, event.playlistName)
                    onPlaylistSavedMessage?.invoke(savedMsg)
                    onOpenPlaylistDetail(event.playlistId)
                }

                is AiPlaylistUiEvent.ShowFeedback -> {
                    snackbarHostState.showFeedback(event.message)
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AiPlaylistScreen(
            state = state,
            onBack = onBack,
            onPromptChanged = viewModel::onPromptChanged,
            onQuickPromptSelected = viewModel::onQuickPromptSelected,
            onGenerateClick = viewModel::generate,
            onEditPrompt = viewModel::startEditingPrompt,
            onCancelEditPrompt = viewModel::cancelEditingPrompt,
            onPlaylistTitleChanged = viewModel::onPlaylistTitleChanged,
            onTogglePublicPlaylist = viewModel::onTogglePublicPlaylist,
            onTogglePlayableOnly = viewModel::onTogglePlayableOnly,
            onRemoveIncludeGenre = viewModel::removeIncludeGenre,
            onRemoveIncludeMood = viewModel::removeIncludeMood,
            onRemoveExcludeGenre = viewModel::removeExcludeGenre,
            onRemoveExcludeKeyword = viewModel::removeExcludeKeyword,
            onClearBpmRange = viewModel::clearBpmRange,
            onRemoveSong = viewModel::removeSongFromPreview,
            onRestoreRemovedSongs = viewModel::restoreRemovedSongs,
            onPlayAll = {
                val songs = state.visibleSongs.map { it.song }
                if (songs.isNotEmpty()) {
                    onPlaySongs(
                        songs,
                        state.playlistTitleInput.ifBlank { resources.getString(R.string.ai_playlist_title) }
                    )
                }
            },
            onPlayTrack = { song ->
                val queue = state.visibleSongs.map { it.song }
                onPlaySingleSong(song, queue)
            },
            onSavePlaylist = viewModel::savePlaylist,
            onOpenAuth = onOpenAuth,
            onOpenPremium = onOpenPremium
        )

        GrandSoniqSnackbarHost(
            hostState = snackbarHostState,
            showIcon = false,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (state.isShowingResults) 92.dp else 16.dp)
        )
    }
}

@Composable
internal fun AiPlaylistScreen(
    state: AiPlaylistUiState,
    onBack: () -> Unit,
    onPromptChanged: (String) -> Unit,
    onQuickPromptSelected: (String) -> Unit,
    onGenerateClick: () -> Unit,
    onEditPrompt: () -> Unit,
    onCancelEditPrompt: () -> Unit,
    onPlaylistTitleChanged: (String) -> Unit,
    onTogglePublicPlaylist: (Boolean) -> Unit,
    onTogglePlayableOnly: (Boolean) -> Unit,
    onRemoveIncludeGenre: (String) -> Unit,
    onRemoveIncludeMood: (String) -> Unit,
    onRemoveExcludeGenre: (String) -> Unit,
    onRemoveExcludeKeyword: (String) -> Unit,
    onClearBpmRange: () -> Unit,
    onRemoveSong: (String) -> Unit,
    onRestoreRemovedSongs: () -> Unit,
    onPlayAll: () -> Unit,
    onPlayTrack: (Song) -> Unit,
    onSavePlaylist: () -> Unit,
    onOpenAuth: () -> Unit,
    onOpenPremium: () -> Unit,
    modifier: Modifier = Modifier
) {
    val canCancelEdit = state.isEditingPrompt && state.hasSearched && state.activeFilter != null
    BackHandler(enabled = canCancelEdit) {
        onCancelEditPrompt()
    }

    val handleTopBack: () -> Unit = {
        if (canCancelEdit) onCancelEditPrompt() else onBack()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(HomeDesign.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        AiPlaylistTopBar(
            state = state,
            onBack = handleTopBack
        )

        if (state.isShowingResults) {
            AiPlaylistResultContent(
                state = state,
                onEditPrompt = onEditPrompt,
                onPlaylistTitleChanged = onPlaylistTitleChanged,
                onTogglePublicPlaylist = onTogglePublicPlaylist,
                onTogglePlayableOnly = onTogglePlayableOnly,
                onRemoveIncludeGenre = onRemoveIncludeGenre,
                onRemoveIncludeMood = onRemoveIncludeMood,
                onRemoveExcludeGenre = onRemoveExcludeGenre,
                onRemoveExcludeKeyword = onRemoveExcludeKeyword,
                onClearBpmRange = onClearBpmRange,
                onRemoveSong = onRemoveSong,
                onRestoreRemovedSongs = onRestoreRemovedSongs,
                onPlayAll = onPlayAll,
                onPlayTrack = onPlayTrack,
                onSavePlaylist = onSavePlaylist,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        } else {
            AiPlaylistPromptContent(
                state = state,
                onPromptChanged = onPromptChanged,
                onQuickPromptSelected = onQuickPromptSelected,
                onGenerateClick = onGenerateClick,
                onOpenAuth = onOpenAuth,
                onOpenPremium = onOpenPremium,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AiPlaylistPromptContent(
    state: AiPlaylistUiState,
    onPromptChanged: (String) -> Unit,
    onQuickPromptSelected: (String) -> Unit,
    onGenerateClick: () -> Unit,
    onOpenAuth: () -> Unit,
    onOpenPremium: () -> Unit,
    modifier: Modifier = Modifier
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val suggestions = listOf(
        stringResource(R.string.ai_playlist_suggestion_1),
        stringResource(R.string.ai_playlist_suggestion_2),
        stringResource(R.string.ai_playlist_suggestion_3),
        stringResource(R.string.ai_playlist_suggestion_4)
    )
    val visibleSuggestions = remember(suggestions, state.promptInput) {
        val current = state.promptInput.trim()
        suggestions.filterNot { it.equals(current, ignoreCase = true) }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item(key = "hero_header") {
            AiPlaylistHeroHeader()
        }

        val showInlineAccessBanner = !state.isSignedIn || state.isAccountLocked || state.isPremiumRequired
        if (showInlineAccessBanner) {
            item(key = "tier_banner") {
                AiPlaylistAccessBanner(
                    state = state,
                    onOpenAuth = onOpenAuth,
                    onOpenPremium = onOpenPremium
                )
            }
        }

        item(key = "prompt_section") {
            AiPromptEditorialSection(
                prompt = state.promptInput,
                isGenerating = state.isGenerating,
                canSubmit = state.canSubmitPrompt,
                onPromptChanged = onPromptChanged,
                onSubmit = {
                    keyboard?.hide()
                    onGenerateClick()
                },
                onBlockedClick = {
                    keyboard?.hide()
                    onGenerateClick()
                }
            )
        }

        if (!state.errorMessage.isNullOrBlank() && state.canSubmitPrompt) {
            item(key = "inline_error") {
                AiInlineErrorRow(
                    message = state.errorMessage,
                    onRetry = {
                        keyboard?.hide()
                        onGenerateClick()
                    }
                )
            }
        }

        item(key = "generate_cta") {
            val isReadyToGenerate = state.canSubmitPrompt && !state.isGenerating && state.promptInput.trim().length >= 3
            val canTapGenerate = !state.isGenerating && (!state.canSubmitPrompt || isReadyToGenerate)
            AiGenerateEditorialButton(
                isGenerating = state.isGenerating,
                activeVisual = isReadyToGenerate,
                enabled = canTapGenerate,
                onClick = {
                    keyboard?.hide()
                    onGenerateClick()
                }
            )
        }

        if (visibleSuggestions.isNotEmpty()) {
            item(key = "suggestions") {
                AiSuggestionsEditorialList(
                    suggestions = visibleSuggestions,
                    enabled = !state.isGenerating,
                    dimmed = !state.canSubmitPrompt,
                    onSelect = { sample ->
                        keyboard?.hide()
                        onQuickPromptSelected(sample)
                    }
                )
            }
        }
    }
}

@Composable
private fun AiPlaylistResultContent(
    state: AiPlaylistUiState,
    onEditPrompt: () -> Unit,
    onPlaylistTitleChanged: (String) -> Unit,
    onTogglePublicPlaylist: (Boolean) -> Unit,
    onTogglePlayableOnly: (Boolean) -> Unit,
    onRemoveIncludeGenre: (String) -> Unit,
    onRemoveIncludeMood: (String) -> Unit,
    onRemoveExcludeGenre: (String) -> Unit,
    onRemoveExcludeKeyword: (String) -> Unit,
    onClearBpmRange: () -> Unit,
    onRemoveSong: (String) -> Unit,
    onRestoreRemovedSongs: () -> Unit,
    onPlayAll: () -> Unit,
    onPlayTrack: (Song) -> Unit,
    onSavePlaylist: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeFilter = state.activeFilter ?: return

    Column(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "result_header") {
                AiResultHeaderSection(
                    songCount = state.visibleSongs.size,
                    playlistTitle = state.playlistTitleInput,
                    promptText = state.lastGeneratedPrompt.ifBlank { state.promptInput },
                    onPlaylistTitleChanged = onPlaylistTitleChanged,
                    onEditPrompt = onEditPrompt
                )
            }

            item(key = "active_filters") {
                AppliedFiltersSection(
                    filter = activeFilter,
                    showPlayableOnlyToggle = state.effectiveTier != ListeningTier.PREMIUM,
                    playableOnlyEnabled = state.playableOnlyForFreeTier,
                    isRefiltering = state.isRefiltering,
                    removedCount = state.removedSongIds.size,
                    onTogglePlayableOnly = onTogglePlayableOnly,
                    onRemoveIncludeGenre = onRemoveIncludeGenre,
                    onRemoveIncludeMood = onRemoveIncludeMood,
                    onRemoveExcludeGenre = onRemoveExcludeGenre,
                    onRemoveExcludeKeyword = onRemoveExcludeKeyword,
                    onClearBpmRange = onClearBpmRange,
                    onRestoreRemovedSongs = onRestoreRemovedSongs
                )
            }

            item(key = "public_toggle") {
                PublicPlaylistToggleSection(
                    isPublic = state.isPublicPlaylist,
                    onToggle = onTogglePublicPlaylist
                )
            }

            item(key = "tracks_eyebrow") {
                Text(
                    text = stringResource(R.string.ai_playlist_tracks_eyebrow),
                    color = HomeDesign.Muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.8.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            if (state.visibleSongs.isEmpty()) {
                item(key = "empty_matches") {
                    AiPlaylistEmptyResultSection(
                        removedCount = state.removedSongIds.size,
                        onRestoreRemovedSongs = onRestoreRemovedSongs
                    )
                }
            } else {
                itemsIndexed(
                    items = state.visibleSongs,
                    key = { _, item -> "ai_song_${item.song.id}" }
                ) { _, matched ->
                    AiMatchedSongRow(
                        item = matched,
                        onPlayClick = { onPlayTrack(matched.song) },
                        onRemoveClick = { onRemoveSong(matched.song.id) }
                    )
                }
            }
        }

        AiResultBottomActionBar(
            hasSongs = state.visibleSongs.isNotEmpty(),
            isSaving = state.isSaving,
            onPlayAll = onPlayAll,
            onSavePlaylist = onSavePlaylist
        )
    }
}

@Composable
private fun AiPlaylistTopBar(
    state: AiPlaylistUiState,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 24.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = GrandSoniqIcons.Back,
                contentDescription = stringResource(R.string.common_back),
                tint = HomeDesign.Text
            )
        }

        EditorialQuotaIndicator(state = state)
    }
}

@Composable
private fun EditorialQuotaIndicator(state: AiPlaylistUiState) {
    val isNumericQuota = state.isSignedIn && !state.isAccountLocked && !state.isPremiumRequired
    val remaining = state.quotaStatus.remaining ?: 0
    val limit = state.quotaStatus.dailyLimit ?: 0
    val barColor = when {
        state.isAccountLocked -> GrandSoniqError
        !state.isSignedIn -> HomeDesign.Violet
        state.isPremiumRequired -> HomeDesign.Lime
        remaining > 0 -> HomeDesign.Lime
        else -> GrandSoniqError
    }

    Column(
        modifier = Modifier.width(IntrinsicSize.Max),
        horizontalAlignment = Alignment.End
    ) {
        if (isNumericQuota) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = remaining.toString(),
                    color = if (remaining > 0) HomeDesign.Lime else GrandSoniqError,
                    fontSize = 28.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = stringResource(R.string.ai_playlist_quota_unit, limit),
                    color = HomeDesign.Muted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
        } else {
            val statusText = when {
                !state.isSignedIn -> stringResource(R.string.tier_guest)
                state.isAccountLocked -> stringResource(R.string.account_status_locked)
                else -> stringResource(R.string.ai_playlist_premium_badge)
            }
            Text(
                text = statusText,
                color = barColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Spacer(Modifier.height(5.dp))
        val progressFraction = if (isNumericQuota && limit > 0) {
            (remaining.toFloat() / limit.toFloat()).coerceIn(0f, 1f)
        } else {
            1f
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .background(HomeDesign.Outline)
        ) {
            if (progressFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction)
                        .fillMaxHeight()
                        .background(barColor)
                )
            }
        }
    }
}

@Composable
private fun AiPlaylistHeroHeader() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.ai_playlist_eyebrow),
            color = HomeDesign.Lime,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )
        Text(
            text = stringResource(R.string.ai_playlist_hero_title),
            color = HomeDesign.Text,
            fontSize = 34.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun AiPlaylistAccessBanner(
    state: AiPlaylistUiState,
    onOpenAuth: () -> Unit,
    onOpenPremium: () -> Unit
) {
    val isGuest = !state.isSignedIn
    val isLocked = state.isAccountLocked
    val isPremiumGate = !isGuest && !isLocked && state.isPremiumRequired
    val dotColor = if (isLocked) GrandSoniqError else HomeDesign.Lime
    val headline = when {
        isGuest -> stringResource(R.string.denial_title_guest)
        isLocked -> stringResource(R.string.denial_title_account_locked)
        state.isPremiumExpired -> stringResource(R.string.denial_title_premium_expired)
        isPremiumGate -> stringResource(R.string.denial_title_premium_required)
        else -> stringResource(R.string.denial_title_quota_exceeded)
    }
    val message = when {
        isGuest -> state.denialState?.message ?: stringResource(R.string.ai_playlist_quota_guest)
        isLocked -> state.denialState?.message ?: stringResource(R.string.account_status_locked)
        isPremiumGate -> state.denialState?.message ?: stringResource(
            R.string.denial_msg_premium_required,
            stringResource(R.string.perm_generate_ai_playlist),
            stringResource(R.string.ai_playlist_tier_free)
        )
        else -> state.denialState?.message ?: stringResource(R.string.ai_playlist_err_quota_reached)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BrowseDesign.Surface1)
            .border(1.dp, HomeDesign.Outline, RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = headline,
                color = HomeDesign.Text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = message,
            color = HomeDesign.Muted,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
        if (isGuest) {
            EditorialActionArrowButton(
                label = stringResource(R.string.ai_playlist_guest_cta),
                onClick = onOpenAuth
            )
        } else if (!isLocked && state.effectiveTier != ListeningTier.PREMIUM) {
            EditorialActionArrowButton(
                label = stringResource(
                    if (state.isPremiumExpired) R.string.permission_action_renew_premium
                    else R.string.ai_playlist_upgrade_cta
                ),
                onClick = onOpenPremium
            )
        }
    }
}

@Composable
private fun EditorialActionArrowButton(
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(HomeDesign.Lime)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = HomeDesign.OnLime,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        Icon(
            imageVector = GrandSoniqIcons.ArrowForward,
            contentDescription = null,
            tint = HomeDesign.OnLime,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun AiPromptEditorialSection(
    prompt: String,
    isGenerating: Boolean,
    canSubmit: Boolean,
    onPromptChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onBlockedClick: () -> Unit
) {
    val blockedClickInteraction = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (!canSubmit && !isGenerating) {
                    Modifier.clickable(
                        interactionSource = blockedClickInteraction,
                        indication = null,
                        onClick = onBlockedClick
                    )
                } else {
                    Modifier
                }
            )
    ) {
        Text(
            text = stringResource(R.string.ai_playlist_editorial_prompt_hint),
            color = HomeDesign.Muted,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(10.dp))

        Box(modifier = Modifier.fillMaxWidth()) {
            if (prompt.isEmpty()) {
                Text(
                    text = stringResource(R.string.ai_playlist_prompt_placeholder),
                    color = HomeDesign.Muted.copy(alpha = 0.42f),
                    fontSize = 19.sp,
                    lineHeight = 27.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            BasicTextField(
                value = prompt,
                onValueChange = onPromptChanged,
                enabled = canSubmit && !isGenerating,
                textStyle = TextStyle(
                    color = if (canSubmit) HomeDesign.Text else HomeDesign.Muted,
                    fontSize = 21.sp,
                    lineHeight = 29.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = MontserratFontFamily
                ),
                cursorBrush = SolidColor(HomeDesign.Lime),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (canSubmit) onSubmit() }),
                minLines = 1,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(if (canSubmit) HomeDesign.Lime else HomeDesign.Outline)
        )
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.ai_playlist_char_count, prompt.length),
                color = HomeDesign.Muted,
                fontSize = 12.sp
            )
            if (prompt.isNotEmpty() && !isGenerating && canSubmit) {
                Text(
                    text = stringResource(R.string.ai_playlist_clear_btn),
                    color = HomeDesign.Muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onPromptChanged("") }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun AiInlineErrorRow(
    message: String,
    onRetry: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = message,
            color = GrandSoniqError,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = stringResource(R.string.common_retry),
            color = HomeDesign.Text,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onRetry)
                .padding(horizontal = 4.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun AiGenerateEditorialButton(
    isGenerating: Boolean,
    activeVisual: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val containerColor = if (activeVisual || isGenerating) HomeDesign.Lime else BrowseDesign.Surface2
    val contentColor = if (activeVisual || isGenerating) HomeDesign.OnLime else HomeDesign.Muted
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = stringResource(
                if (isGenerating) R.string.ai_playlist_generating_btn
                else R.string.ai_playlist_cta_create
            ),
            color = contentColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        if (isGenerating) {
            CircularProgressIndicator(
                color = contentColor,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp)
            )
        } else {
            Icon(
                imageVector = GrandSoniqIcons.ArrowForward,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun AiSuggestionsEditorialList(
    suggestions: List<String>,
    enabled: Boolean,
    dimmed: Boolean,
    onSelect: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (dimmed) 0.55f else 1f)
    ) {
        Text(
            text = stringResource(R.string.ai_playlist_suggestions_eyebrow),
            color = HomeDesign.Muted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.8.sp
        )
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = HomeDesign.Outline)
        suggestions.forEach { sample ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = enabled) { onSelect(sample) }
                    .padding(vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(HomeDesign.Lime)
                )
                Text(
                    text = sample,
                    color = HomeDesign.Text,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            }
            HorizontalDivider(color = HomeDesign.Outline)
        }
    }
}

private data class AiFilterChipItem(
    val key: String,
    val label: String,
    val onRemove: () -> Unit
)

@Composable
private fun AiResultHeaderSection(
    songCount: Int,
    playlistTitle: String,
    promptText: String,
    onPlaylistTitleChanged: (String) -> Unit,
    onEditPrompt: () -> Unit
) {
    var isEditingTitle by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val defaultTitle = stringResource(R.string.ai_playlist_default_name)

    LaunchedEffect(isEditingTitle) {
        if (isEditingTitle) {
            focusRequester.requestFocus()
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.ai_playlist_result_eyebrow, songCount),
            color = HomeDesign.Lime,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.8.sp
        )
        Spacer(Modifier.height(6.dp))

        if (isEditingTitle) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BasicTextField(
                    value = playlistTitle,
                    onValueChange = onPlaylistTitleChanged,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = HomeDesign.Text,
                        fontSize = 24.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = MontserratFontFamily
                    ),
                    cursorBrush = SolidColor(HomeDesign.Lime),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            isEditingTitle = false
                            keyboard?.hide()
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                )
                IconButton(
                    onClick = {
                        isEditingTitle = false
                        keyboard?.hide()
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = GrandSoniqIcons.Check,
                        contentDescription = stringResource(R.string.ai_playlist_save_title_desc),
                        tint = HomeDesign.Lime,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(HomeDesign.Lime)
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = playlistTitle.ifBlank { defaultTitle },
                    color = HomeDesign.Text,
                    fontSize = 27.sp,
                    lineHeight = 33.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { isEditingTitle = true }
                        .padding(end = 10.dp)
                )
                IconButton(
                    onClick = { isEditingTitle = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = GrandSoniqIcons.Edit,
                        contentDescription = stringResource(R.string.ai_playlist_edit_title_desc),
                        tint = HomeDesign.Muted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.ai_playlist_from_prompt, promptText.trim()),
                color = HomeDesign.Muted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.ai_playlist_edit_prompt),
                color = HomeDesign.Text,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onEditPrompt)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun AppliedFiltersSection(
    filter: AiPlaylistFilterSpec,
    showPlayableOnlyToggle: Boolean,
    playableOnlyEnabled: Boolean,
    isRefiltering: Boolean,
    removedCount: Int,
    onTogglePlayableOnly: (Boolean) -> Unit,
    onRemoveIncludeGenre: (String) -> Unit,
    onRemoveIncludeMood: (String) -> Unit,
    onRemoveExcludeGenre: (String) -> Unit,
    onRemoveExcludeKeyword: (String) -> Unit,
    onClearBpmRange: () -> Unit,
    onRestoreRemovedSongs: () -> Unit
) {
    val bpmLabel = formatBpmRangeLabel(filter.bpmMin, filter.bpmMax)
    val chips = buildList {
        filter.includeGenres.forEach { genre ->
            add(AiFilterChipItem("in_g_$genre", formatGenreLabel(genre)) { onRemoveIncludeGenre(genre) })
        }
        filter.includeMoods.forEach { mood ->
            add(AiFilterChipItem("in_m_$mood", formatMoodLabel(mood)) { onRemoveIncludeMood(mood) })
        }
        if (bpmLabel != null) {
            add(AiFilterChipItem("bpm", bpmLabel, onClearBpmRange))
        }
        filter.excludeGenres.forEach { exGenre ->
            add(
                AiFilterChipItem(
                    "ex_g_$exGenre",
                    stringResource(R.string.ai_playlist_exclude_prefix, formatGenreLabel(exGenre))
                ) { onRemoveExcludeGenre(exGenre) }
            )
        }
        filter.excludeKeywords.forEach { exKw ->
            add(
                AiFilterChipItem(
                    "ex_k_$exKw",
                    stringResource(R.string.ai_playlist_exclude_prefix, exKw)
                ) { onRemoveExcludeKeyword(exKw) }
            )
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (chips.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(chips, key = { it.key }) { chip ->
                    EditorialFilterChip(
                        label = chip.label,
                        onRemove = chip.onRemove
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.ai_playlist_filters_chip_hint),
                color = HomeDesign.Muted,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            if (isRefiltering) {
                CircularProgressIndicator(
                    color = HomeDesign.Lime,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        if (showPlayableOnlyToggle) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.ai_playlist_playable_only_toggle),
                    color = HomeDesign.Text,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Switch(
                    checked = playableOnlyEnabled,
                    onCheckedChange = onTogglePlayableOnly,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = HomeDesign.OnLime,
                        checkedTrackColor = HomeDesign.Lime
                    )
                )
            }
        }

        if (removedCount > 0) {
            Text(
                text = stringResource(R.string.ai_playlist_restore_removed, removedCount),
                color = HomeDesign.Lime,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onRestoreRemovedSongs)
                    .padding(vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun EditorialFilterChip(
    label: String,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(BrowseDesign.Surface1)
            .border(1.dp, HomeDesign.Outline, RoundedCornerShape(10.dp))
            .clickable(onClick = onRemove)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            color = HomeDesign.Text,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Icon(
            imageVector = GrandSoniqIcons.Close,
            contentDescription = null,
            tint = HomeDesign.Muted,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun PublicPlaylistToggleSection(
    isPublic: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = HomeDesign.Outline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.ai_playlist_public_on_save),
                color = HomeDesign.Text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Switch(
                checked = isPublic,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = HomeDesign.OnLime,
                    checkedTrackColor = HomeDesign.Lime,
                    uncheckedThumbColor = HomeDesign.Muted,
                    uncheckedTrackColor = BrowseDesign.Surface2,
                    uncheckedBorderColor = HomeDesign.Outline
                )
            )
        }
        HorizontalDivider(color = HomeDesign.Outline)
    }
}

@Composable
private fun AiResultBottomActionBar(
    hasSongs: Boolean,
    isSaving: Boolean,
    onPlayAll: () -> Unit,
    onSavePlaylist: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(HomeDesign.Background)
    ) {
        HorizontalDivider(color = HomeDesign.Outline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1.15f)
                    .height(52.dp)
                    .alpha(if (hasSongs) 1f else 0.45f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(HomeDesign.Lime)
                    .clickable(enabled = hasSongs, onClick = onPlayAll)
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.ai_playlist_play_now),
                    color = HomeDesign.OnLime,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = GrandSoniqIcons.ArrowForward,
                    contentDescription = null,
                    tint = HomeDesign.OnLime,
                    modifier = Modifier.size(18.dp)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .alpha(if (hasSongs && !isSaving) 1f else 0.55f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(BrowseDesign.Surface1)
                    .border(1.dp, HomeDesign.Outline, RoundedCornerShape(14.dp))
                    .clickable(enabled = hasSongs && !isSaving, onClick = onSavePlaylist),
                contentAlignment = Alignment.Center
            ) {
                if (isSaving) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CircularProgressIndicator(
                            color = HomeDesign.Lime,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.ai_playlist_saving_btn),
                            color = HomeDesign.Text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.ai_playlist_save_btn),
                        color = HomeDesign.Text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun AiMatchedSongRow(
    item: AiMatchedSong,
    onPlayClick: () -> Unit,
    onRemoveClick: () -> Unit
) {
    val song = item.song

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlayClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GrandSoniqArtwork(
            url = song.coverUrl,
            modifier = Modifier.size(48.dp),
            shape = RoundedCornerShape(10.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = song.title,
                color = HomeDesign.Text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artistName,
                color = HomeDesign.Muted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onRemoveClick, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = GrandSoniqIcons.Close,
                contentDescription = stringResource(R.string.ai_playlist_remove_song_desc),
                tint = HomeDesign.Muted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun AiPlaylistEmptyResultSection(
    removedCount: Int,
    onRestoreRemovedSongs: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(HomeDesign.Lime)
            )
            Text(
                text = stringResource(R.string.ai_playlist_empty_match_title),
                color = HomeDesign.Text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = stringResource(R.string.ai_playlist_empty_match_subtitle),
            color = HomeDesign.Muted,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
        if (removedCount > 0) {
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onRestoreRemovedSongs,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrowseDesign.Surface2,
                    contentColor = HomeDesign.Lime
                )
            ) {
                Text(stringResource(R.string.ai_playlist_restore_removed, removedCount))
            }
        }
    }
}

private fun formatGenreLabel(raw: String): String = when (raw.trim().lowercase()) {
    "vpop", "v-pop" -> "V-Pop"
    "rap" -> "Rap"
    "ballad" -> "Ballad"
    "indie" -> "Indie"
    "chill" -> "Chill"
    "pop" -> "Pop"
    "electronica" -> "Electronica"
    else -> raw.trim().replaceFirstChar { it.uppercase() }
}

@Composable
private fun formatMoodLabel(raw: String): String = when (raw.trim().lowercase()) {
    "sad" -> stringResource(R.string.ai_playlist_mood_sad)
    "chill" -> stringResource(R.string.ai_playlist_mood_chill)
    "focus" -> stringResource(R.string.ai_playlist_mood_focus)
    "happy" -> stringResource(R.string.ai_playlist_mood_happy)
    "energetic" -> stringResource(R.string.ai_playlist_mood_energetic)
    "romantic" -> stringResource(R.string.ai_playlist_mood_romantic)
    "dark" -> stringResource(R.string.ai_playlist_mood_dark)
    else -> raw.trim().lowercase()
}

@Composable
private fun formatBpmRangeLabel(bpmMin: Int?, bpmMax: Int?): String? = when {
    bpmMin != null && bpmMax != null -> stringResource(R.string.ai_playlist_bpm_range, bpmMin, bpmMax)
    bpmMin != null -> stringResource(R.string.ai_playlist_bpm_min, bpmMin)
    bpmMax != null -> stringResource(R.string.ai_playlist_bpm_max, bpmMax)
    else -> null
}

@Preview(showBackground = true, backgroundColor = 0xFF0E0D14, locale = "vi")
@Composable
private fun AiPlaylistEditorialInputPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        AiPlaylistScreen(
            state = AiPlaylistUiState(
                promptInput = "nhạc V-Pop buồn để code đêm mưa, không rap",
                isSignedIn = true,
                effectiveTier = ListeningTier.PREMIUM,
                quotaStatus = QuotaStatus(QuotaType.AI_PLAYLIST, usedToday = 0, dailyLimit = 50, dateKey = "2026-12-16"),
                errorMessage = "Không thể phân tích yêu cầu lúc này. Vui lòng thử lại."
            ),
            onBack = {},
            onPromptChanged = {},
            onQuickPromptSelected = {},
            onGenerateClick = {},
            onEditPrompt = {},
            onCancelEditPrompt = {},
            onPlaylistTitleChanged = {},
            onTogglePublicPlaylist = {},
            onTogglePlayableOnly = {},
            onRemoveIncludeGenre = {},
            onRemoveIncludeMood = {},
            onRemoveExcludeGenre = {},
            onRemoveExcludeKeyword = {},
            onClearBpmRange = {},
            onRemoveSong = {},
            onRestoreRemovedSongs = {},
            onPlayAll = {},
            onPlayTrack = {},
            onSavePlaylist = {},
            onOpenAuth = {},
            onOpenPremium = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0E0D14, locale = "vi")
@Composable
private fun AiPlaylistResultsPreview() {
    val sampleSongs = listOf(
        AiMatchedSong(
            song = Song(
                id = "s1",
                title = "Nàng Thơ",
                artistName = "Hoàng Dũng",
                genre = "Ballad",
                genreID = "ballad",
                mood = "Sad",
                bpm = 72,
                audioUrl = "https://cdn/1.mp3"
            ),
            score = 95,
            matchLevel = AiMatchLevel.EXACT,
            reasons = listOf(AiMatchReason.GENRE_MATCH, AiMatchReason.MOOD_MATCH, AiMatchReason.BPM_IN_RANGE),
            effectiveBpm = 72
        ),
        AiMatchedSong(
            song = Song(
                id = "s2",
                title = "Lạ Lùng",
                artistName = "Vũ.",
                genre = "Ballad",
                genreID = "ballad",
                mood = "Sad",
                bpm = 76,
                isPremium = true,
                audioUrl = "https://cdn/2.mp3"
            ),
            score = 88,
            matchLevel = AiMatchLevel.EXACT,
            reasons = listOf(AiMatchReason.MOOD_MATCH),
            effectiveBpm = 76
        )
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        AiPlaylistScreen(
            state = AiPlaylistUiState(
                promptInput = "nhạc V-Pop buồn để code đêm mưa, không rap",
                lastGeneratedPrompt = "nhạc V-Pop buồn để code đêm mưa, không rap",
                playlistTitleInput = "Code Đêm Mưa — V-Pop Sâu Lắng",
                isSignedIn = true,
                effectiveTier = ListeningTier.PREMIUM,
                quotaStatus = QuotaStatus(QuotaType.AI_PLAYLIST, usedToday = 1, dailyLimit = 50, dateKey = "2026-12-16"),
                activeFilter = AiPlaylistFilterSpec(
                    includeGenres = listOf("vpop", "ballad"),
                    excludeGenres = listOf("rap"),
                    includeMoods = listOf("sad", "focus"),
                    bpmMin = 60,
                    bpmMax = 98
                ),
                matchedSongs = sampleSongs,
                hasSearched = true
            ),
            onBack = {},
            onPromptChanged = {},
            onQuickPromptSelected = {},
            onGenerateClick = {},
            onEditPrompt = {},
            onCancelEditPrompt = {},
            onPlaylistTitleChanged = {},
            onTogglePublicPlaylist = {},
            onTogglePlayableOnly = {},
            onRemoveIncludeGenre = {},
            onRemoveIncludeMood = {},
            onRemoveExcludeGenre = {},
            onRemoveExcludeKeyword = {},
            onClearBpmRange = {},
            onRemoveSong = {},
            onRestoreRemovedSongs = {},
            onPlayAll = {},
            onPlayTrack = {},
            onSavePlaylist = {},
            onOpenAuth = {},
            onOpenPremium = {}
        )
    }
}
