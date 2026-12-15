package ntu.ntth.grandsoniq.feature.aiplaylist.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.auth.ListeningTier
import ntu.ntth.grandsoniq.core.auth.PermissionDenialReason
import ntu.ntth.grandsoniq.core.auth.QuotaStatus
import ntu.ntth.grandsoniq.core.auth.QuotaType
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.GrandSoniqSnackbarHost
import ntu.ntth.grandsoniq.core.ui.PrimaryPlayPillButton
import ntu.ntth.grandsoniq.core.ui.browseBackdrop
import ntu.ntth.grandsoniq.core.ui.browseSurface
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
    viewModel: AiPlaylistViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is AiPlaylistUiEvent.PlaylistSaved -> {
                    snackbarHostState.showFeedback(
                        context.getString(R.string.ai_playlist_saved_toast, event.playlistName)
                    )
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
                    onPlaySongs(songs, state.playlistTitleInput.ifBlank { context.getString(R.string.ai_playlist_title) })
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
                .padding(bottom = 16.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiPlaylistScreen(
    state: AiPlaylistUiState,
    onBack: () -> Unit,
    onPromptChanged: (String) -> Unit,
    onQuickPromptSelected: (String) -> Unit,
    onGenerateClick: () -> Unit,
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
    val keyboard = LocalSoftwareKeyboardController.current
    val suggestions = listOf(
        stringResource(R.string.ai_playlist_suggestion_1),
        stringResource(R.string.ai_playlist_suggestion_2),
        stringResource(R.string.ai_playlist_suggestion_3),
        stringResource(R.string.ai_playlist_suggestion_4)
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .browseBackdrop()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        AiPlaylistTopBar(
            state = state,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!state.isSignedIn || state.isAccountLocked || state.quotaStatus.isExhausted) {
                item(key = "tier_banner") {
                    AiPlaylistAccessBanner(
                        state = state,
                        onOpenAuth = onOpenAuth,
                        onOpenPremium = onOpenPremium
                    )
                }
            }

            item(key = "prompt_card") {
                AiPromptInputCard(
                    prompt = state.promptInput,
                    isGenerating = state.isGenerating,
                    errorMessage = state.errorMessage,
                    canSubmit = state.isSignedIn && !state.isAccountLocked && !state.quotaStatus.isExhausted,
                    onPromptChanged = onPromptChanged,
                    onSubmit = {
                        keyboard?.hide()
                        onGenerateClick()
                    }
                )
            }

            item(key = "suggestions") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.ai_playlist_quick_suggestions),
                        color = HomeDesign.Muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        suggestions.forEach { sample ->
                            Box(
                                modifier = Modifier
                                    .browseSurface(RoundedCornerShape(50), BrowseDesign.Surface2)
                                    .clickable(enabled = !state.isGenerating) {
                                        keyboard?.hide()
                                        onQuickPromptSelected(sample)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = sample,
                                    color = HomeDesign.Text,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            state.activeFilter?.let { filter ->
                item(key = "active_filters") {
                    AppliedFiltersCard(
                        filter = filter,
                        showPlayableOnlyToggle = state.effectiveTier != ListeningTier.PREMIUM,
                        playableOnlyEnabled = state.playableOnlyForFreeTier,
                        isRefiltering = state.isRefiltering,
                        onTogglePlayableOnly = onTogglePlayableOnly,
                        onRemoveIncludeGenre = onRemoveIncludeGenre,
                        onRemoveIncludeMood = onRemoveIncludeMood,
                        onRemoveExcludeGenre = onRemoveExcludeGenre,
                        onRemoveExcludeKeyword = onRemoveExcludeKeyword,
                        onClearBpmRange = onClearBpmRange
                    )
                }
            }

            if (state.hasSearched) {
                if (state.visibleSongs.isEmpty()) {
                    item(key = "empty_matches") {
                        AiPlaylistEmptyResultCard(
                            removedCount = state.removedSongIds.size,
                            onRestoreRemovedSongs = onRestoreRemovedSongs
                        )
                    }
                } else {
                    item(key = "result_header_controls") {
                        AiPlaylistResultControlsCard(
                            totalSongs = state.visibleSongs.size,
                            exactCount = state.exactMatchCount,
                            relaxedCount = state.relaxedMatchCount,
                            removedCount = state.removedSongIds.size,
                            playlistTitle = state.playlistTitleInput,
                            isPublicPlaylist = state.isPublicPlaylist,
                            isSaving = state.isSaving,
                            onPlaylistTitleChanged = onPlaylistTitleChanged,
                            onTogglePublicPlaylist = onTogglePublicPlaylist,
                            onRestoreRemovedSongs = onRestoreRemovedSongs,
                            onPlayAll = onPlayAll,
                            onSavePlaylist = onSavePlaylist
                        )
                    }

                    items(state.visibleSongs, key = { "ai_song_${it.song.id}" }) { matched ->
                        AiMatchedSongRow(
                            item = matched,
                            onPlayClick = { onPlayTrack(matched.song) },
                            onRemoveClick = { onRemoveSong(matched.song.id) }
                        )
                    }
                }
            }
        }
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
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = GrandSoniqIcons.Back,
                contentDescription = stringResource(R.string.common_back),
                tint = HomeDesign.Text
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = GrandSoniqIcons.Sparkle,
                    contentDescription = null,
                    tint = HomeDesign.Lime,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.ai_playlist_title),
                    color = HomeDesign.Text,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Text(
                text = stringResource(R.string.ai_playlist_subtitle),
                color = HomeDesign.Muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        QuotaStatusBadge(state = state)
    }
}

@Composable
private fun QuotaStatusBadge(state: AiPlaylistUiState) {
    val label = when {
        !state.isSignedIn -> stringResource(R.string.tier_guest)
        else -> {
            val remaining = state.quotaStatus.remaining ?: 0
            val limit = state.quotaStatus.dailyLimit ?: 0
            "$remaining/$limit"
        }
    }
    val tierColor = when {
        state.effectiveTier == ListeningTier.PREMIUM -> HomeDesign.Lime
        state.quotaStatus.isExhausted -> GrandSoniqError
        else -> HomeDesign.Violet
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(tierColor.copy(alpha = 0.16f))
            .border(1.dp, tierColor.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (state.effectiveTier == ListeningTier.PREMIUM) {
            Icon(
                imageVector = GrandSoniqIcons.Premium,
                contentDescription = null,
                tint = tierColor,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = label,
            color = tierColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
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
    val accent = if (isLocked) GrandSoniqError else HomeDesign.Lime
    val title = when {
        isGuest -> stringResource(R.string.ai_playlist_quota_guest)
        isLocked -> state.denialState?.message ?: stringResource(R.string.account_status_locked)
        else -> state.denialState?.message ?: stringResource(R.string.ai_playlist_err_quota_reached)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(accent.copy(alpha = 0.12f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = if (isGuest || isLocked) GrandSoniqIcons.Lock else GrandSoniqIcons.Premium,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = title,
            color = HomeDesign.Text,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f)
        )
        if (isGuest) {
            TextButton(onClick = onOpenAuth) {
                Text(
                    text = stringResource(R.string.ai_playlist_guest_cta),
                    color = HomeDesign.Lime,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        } else if (!isLocked && state.effectiveTier != ListeningTier.PREMIUM) {
            TextButton(onClick = onOpenPremium) {
                Text(
                    text = stringResource(R.string.ai_playlist_upgrade_cta),
                    color = HomeDesign.Lime,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun AiPromptInputCard(
    prompt: String,
    isGenerating: Boolean,
    errorMessage: String?,
    canSubmit: Boolean,
    onPromptChanged: (String) -> Unit,
    onSubmit: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .browseSurface(RoundedCornerShape(18.dp), BrowseDesign.Surface1)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.ai_playlist_prompt_label),
                color = HomeDesign.Text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.ai_playlist_char_count, prompt.length),
                color = HomeDesign.Muted,
                fontSize = 11.sp
            )
        }

        OutlinedTextField(
            value = prompt,
            onValueChange = onPromptChanged,
            enabled = !isGenerating,
            minLines = 2,
            maxLines = 4,
            placeholder = {
                Text(
                    text = stringResource(R.string.ai_playlist_prompt_placeholder),
                    color = HomeDesign.Muted,
                    fontSize = 13.sp
                )
            },
            trailingIcon = {
                if (prompt.isNotEmpty() && !isGenerating) {
                    IconButton(onClick = { onPromptChanged("") }) {
                        Icon(
                            imageVector = GrandSoniqIcons.Close,
                            contentDescription = null,
                            tint = HomeDesign.Muted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (canSubmit) onSubmit() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = HomeDesign.Text,
                unfocusedTextColor = HomeDesign.Text,
                focusedBorderColor = HomeDesign.Lime,
                unfocusedBorderColor = HomeDesign.Outline,
                focusedContainerColor = BrowseDesign.Surface2,
                unfocusedContainerColor = BrowseDesign.Surface2,
                cursorColor = HomeDesign.Lime
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (!errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage,
                color = GrandSoniqError,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }

        Button(
            onClick = onSubmit,
            enabled = canSubmit && !isGenerating && prompt.trim().length >= 3,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = HomeDesign.Lime,
                contentColor = HomeDesign.OnLime,
                disabledContainerColor = BrowseDesign.Surface2,
                disabledContentColor = HomeDesign.Muted
            ),
            contentPadding = PaddingValues(vertical = 12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isGenerating) {
                CircularProgressIndicator(
                    color = HomeDesign.Lime,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.ai_playlist_generating_btn),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            } else {
                Icon(
                    imageVector = GrandSoniqIcons.Sparkle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.ai_playlist_generate_btn),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppliedFiltersCard(
    filter: AiPlaylistFilterSpec,
    showPlayableOnlyToggle: Boolean,
    playableOnlyEnabled: Boolean,
    isRefiltering: Boolean,
    onTogglePlayableOnly: (Boolean) -> Unit,
    onRemoveIncludeGenre: (String) -> Unit,
    onRemoveIncludeMood: (String) -> Unit,
    onRemoveExcludeGenre: (String) -> Unit,
    onRemoveExcludeKeyword: (String) -> Unit,
    onClearBpmRange: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .browseSurface(RoundedCornerShape(16.dp), BrowseDesign.Surface1)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.ai_playlist_filters_title),
                color = HomeDesign.Text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            if (isRefiltering) {
                CircularProgressIndicator(
                    color = HomeDesign.Lime,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        Text(
            text = stringResource(R.string.ai_playlist_filters_free_hint),
            color = HomeDesign.Muted,
            fontSize = 11.sp
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            filter.includeGenres.forEach { genre ->
                RemovableFilterChip(
                    label = "+ $genre",
                    containerColor = HomeDesign.Lime.copy(alpha = 0.16f),
                    contentColor = HomeDesign.Lime,
                    onRemove = { onRemoveIncludeGenre(genre) }
                )
            }
            filter.includeMoods.forEach { mood ->
                RemovableFilterChip(
                    label = "+ $mood",
                    containerColor = HomeDesign.Violet.copy(alpha = 0.18f),
                    contentColor = HomeDesign.Violet,
                    onRemove = { onRemoveIncludeMood(mood) }
                )
            }
            val bpmLabel = when {
                filter.bpmMin != null && filter.bpmMax != null ->
                    stringResource(R.string.ai_playlist_bpm_range, filter.bpmMin, filter.bpmMax)
                filter.bpmMin != null ->
                    stringResource(R.string.ai_playlist_bpm_min, filter.bpmMin)
                filter.bpmMax != null ->
                    stringResource(R.string.ai_playlist_bpm_max, filter.bpmMax)
                else -> null
            }
            if (bpmLabel != null) {
                RemovableFilterChip(
                    label = bpmLabel,
                    containerColor = HomeDesign.DnaMint.copy(alpha = 0.16f),
                    contentColor = HomeDesign.DnaMint,
                    onRemove = onClearBpmRange
                )
            }
            filter.excludeGenres.forEach { exGenre ->
                RemovableFilterChip(
                    label = stringResource(R.string.ai_playlist_exclude_prefix, exGenre),
                    containerColor = GrandSoniqError.copy(alpha = 0.16f),
                    contentColor = GrandSoniqError,
                    onRemove = { onRemoveExcludeGenre(exGenre) }
                )
            }
            filter.excludeKeywords.forEach { exKw ->
                RemovableFilterChip(
                    label = stringResource(R.string.ai_playlist_exclude_prefix, exKw),
                    containerColor = GrandSoniqError.copy(alpha = 0.16f),
                    contentColor = GrandSoniqError,
                    onRemove = { onRemoveExcludeKeyword(exKw) }
                )
            }
        }

        if (showPlayableOnlyToggle) {
            HorizontalDivider(color = HomeDesign.Outline)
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
    }
}

@Composable
private fun RemovableFilterChip(
    label: String,
    containerColor: Color,
    contentColor: Color,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .border(1.dp, contentColor.copy(alpha = 0.45f), RoundedCornerShape(50))
            .clickable(onClick = onRemove)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            color = contentColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Icon(
            imageVector = GrandSoniqIcons.Close,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(13.dp)
        )
    }
}

@Composable
private fun AiPlaylistResultControlsCard(
    totalSongs: Int,
    exactCount: Int,
    relaxedCount: Int,
    removedCount: Int,
    playlistTitle: String,
    isPublicPlaylist: Boolean,
    isSaving: Boolean,
    onPlaylistTitleChanged: (String) -> Unit,
    onTogglePublicPlaylist: (Boolean) -> Unit,
    onRestoreRemovedSongs: () -> Unit,
    onPlayAll: () -> Unit,
    onSavePlaylist: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .browseSurface(RoundedCornerShape(18.dp), BrowseDesign.Surface1)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.ai_playlist_result_summary, totalSongs),
            color = HomeDesign.Text,
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold
        )

        if (relaxedCount > 0) {
            Text(
                text = stringResource(R.string.ai_playlist_result_relaxed_note, exactCount, relaxedCount),
                color = HomeDesign.DnaMint,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }

        OutlinedTextField(
            value = playlistTitle,
            onValueChange = onPlaylistTitleChanged,
            singleLine = true,
            label = {
                Text(stringResource(R.string.ai_playlist_name_label), fontSize = 12.sp)
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = HomeDesign.Text,
                unfocusedTextColor = HomeDesign.Text,
                focusedBorderColor = HomeDesign.Lime,
                unfocusedBorderColor = HomeDesign.Outline,
                focusedLabelColor = HomeDesign.Lime,
                unfocusedLabelColor = HomeDesign.Muted,
                focusedContainerColor = BrowseDesign.Surface2,
                unfocusedContainerColor = BrowseDesign.Surface2
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.ai_playlist_public_label),
                color = HomeDesign.Muted,
                fontSize = 12.sp
            )
            Switch(
                checked = isPublicPlaylist,
                onCheckedChange = onTogglePublicPlaylist,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = HomeDesign.OnLime,
                    checkedTrackColor = HomeDesign.Lime
                )
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PrimaryPlayPillButton(
                text = stringResource(R.string.ai_playlist_play_now),
                onClick = onPlayAll,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = onSavePlaylist,
                enabled = !isSaving && totalSongs > 0,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = HomeDesign.Text),
                modifier = Modifier.weight(1f).height(44.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        color = HomeDesign.Lime,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.ai_playlist_saving_btn),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                } else {
                    Icon(
                        imageVector = GrandSoniqIcons.PlaylistAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.ai_playlist_save_btn),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        if (removedCount > 0) {
            TextButton(
                onClick = onRestoreRemovedSongs,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Icon(
                    imageVector = GrandSoniqIcons.Refresh,
                    contentDescription = null,
                    tint = HomeDesign.Lime,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.ai_playlist_restore_removed, removedCount),
                    color = HomeDesign.Lime,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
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
    val metaParts = buildList {
        if (song.genre.isNotBlank()) add(song.genre)
        if (song.mood.isNotBlank()) add(song.mood)
        item.effectiveBpm?.let { add(stringResource(R.string.ai_playlist_bpm_badge, it)) }
    }
    val reasonLabel = item.reasons.firstOrNull()?.let { reason ->
        when (reason) {
            AiMatchReason.GENRE_MATCH -> stringResource(R.string.ai_playlist_reason_genre)
            AiMatchReason.MOOD_MATCH -> stringResource(R.string.ai_playlist_reason_mood)
            AiMatchReason.BPM_IN_RANGE -> stringResource(R.string.ai_playlist_reason_bpm)
            AiMatchReason.BPM_ESTIMATED -> stringResource(R.string.ai_playlist_reason_bpm_est)
            AiMatchReason.KEYWORD_MATCH -> stringResource(R.string.ai_playlist_reason_keyword)
            AiMatchReason.ARTIST_MATCH -> stringResource(R.string.ai_playlist_reason_artist)
            AiMatchReason.RELAXED_SIMILAR_VIBE -> stringResource(R.string.ai_playlist_reason_relaxed)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .browseSurface(RoundedCornerShape(14.dp), BrowseDesign.Surface1)
            .clickable(onClick = onPlayClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GrandSoniqArtwork(
            url = song.coverUrl,
            modifier = Modifier.size(52.dp),
            shape = RoundedCornerShape(10.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = song.title,
                    color = HomeDesign.Text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (song.isPremium) {
                    Text(
                        text = stringResource(R.string.ai_playlist_premium_badge),
                        color = HomeDesign.Lime,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(HomeDesign.Lime.copy(alpha = 0.16f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = song.artistName,
                color = HomeDesign.Muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (metaParts.isNotEmpty() || reasonLabel != null) {
                val infoLine = (metaParts + listOfNotNull(reasonLabel)).joinToString(" • ")
                Text(
                    text = infoLine,
                    color = if (item.matchLevel == AiMatchLevel.EXACT) HomeDesign.DnaMint else HomeDesign.Violet,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
private fun AiPlaylistEmptyResultCard(
    removedCount: Int,
    onRestoreRemovedSongs: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .browseSurface(RoundedCornerShape(18.dp), BrowseDesign.Surface1)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(HomeDesign.Violet.copy(alpha = 0.25f), HomeDesign.Lime.copy(alpha = 0.2f)))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = GrandSoniqIcons.MusicNote,
                contentDescription = null,
                tint = HomeDesign.Lime,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = stringResource(R.string.ai_playlist_empty_match_title),
            color = HomeDesign.Text,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.ai_playlist_empty_match_subtitle),
            color = HomeDesign.Muted,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
        if (removedCount > 0) {
            OutlinedButton(
                onClick = onRestoreRemovedSongs,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = HomeDesign.Lime)
            ) {
                Text(stringResource(R.string.ai_playlist_restore_removed, removedCount))
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0E0D14, locale = "vi")
@Composable
private fun AiPlaylistScreenPreview() {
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
                playlistTitleInput = "Code Đêm Mưa — V-Pop Sâu Lắng",
                isSignedIn = true,
                effectiveTier = ListeningTier.FREE,
                quotaStatus = QuotaStatus(QuotaType.AI_PLAYLIST, usedToday = 1, dailyLimit = 2, dateKey = "2026-12-15"),
                activeFilter = AiPlaylistFilterSpec(
                    includeGenres = listOf("vpop", "ballad"),
                    excludeGenres = listOf("rap"),
                    includeMoods = listOf("sad", "chill"),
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
