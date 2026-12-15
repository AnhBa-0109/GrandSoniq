package ntu.ntth.grandsoniq.feature.library.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.Normalizer
import java.util.regex.Pattern
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.common.DateTimeUtils
import ntu.ntth.grandsoniq.core.common.LocalAudioPermissionHelper
import ntu.ntth.grandsoniq.core.model.Album
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.LocalDeviceSong
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.ui.BrowseChip
import ntu.ntth.grandsoniq.core.ui.BrowseEmptyState
import ntu.ntth.grandsoniq.core.ui.BrowseSearchField
import ntu.ntth.grandsoniq.core.ui.BrowseSectionHeader
import ntu.ntth.grandsoniq.core.ui.BrowseVerifiedBadge
import ntu.ntth.grandsoniq.core.ui.ErrorStateView
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.GrandSoniqBottomBar
import ntu.ntth.grandsoniq.core.ui.GrandSoniqHeader
import ntu.ntth.grandsoniq.core.ui.GrandSoniqHeaderAction
import ntu.ntth.grandsoniq.core.ui.GrandSoniqSnackbarHost
import ntu.ntth.grandsoniq.core.ui.GrandSoniqTabLayout
import ntu.ntth.grandsoniq.core.ui.LibraryLoadingSkeleton
import ntu.ntth.grandsoniq.core.ui.MainTab
import ntu.ntth.grandsoniq.core.ui.MiniPlayerBar
import ntu.ntth.grandsoniq.core.ui.OfflineEmptyState
import ntu.ntth.grandsoniq.core.ui.PlayerDockLayout
import ntu.ntth.grandsoniq.core.ui.SongListItem
import ntu.ntth.grandsoniq.core.ui.SongSkeleton
import ntu.ntth.grandsoniq.core.ui.SongSwipeOptionsRow
import ntu.ntth.grandsoniq.core.ui.browseBackdrop
import ntu.ntth.grandsoniq.core.ui.browseSurface
import ntu.ntth.grandsoniq.core.ui.homeScrollBlur
import ntu.ntth.grandsoniq.core.ui.rememberSongLongPressFeedback
import ntu.ntth.grandsoniq.core.ui.showFeedback
import ntu.ntth.grandsoniq.core.ui.songRowInteractive
import ntu.ntth.grandsoniq.feature.library.viewmodel.LibraryFilter
import ntu.ntth.grandsoniq.feature.library.viewmodel.LibraryUiState
import ntu.ntth.grandsoniq.feature.library.viewmodel.LibraryViewModel
import ntu.ntth.grandsoniq.feature.offline.data.StorageManager
import ntu.ntth.grandsoniq.feature.player.service.PlaybackUiSnapshot
import ntu.ntth.grandsoniq.ui.theme.BrowseDesign
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqArtworkBg
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqElevated
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import ntu.ntth.grandsoniq.ui.theme.HomeDesign
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons


@Composable
fun LibraryScreen(
    playbackSnapshot: PlaybackUiSnapshot,
    onPlaylistClick: (String) -> Unit,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onOpenOffline: () -> Unit = {},
    onOpenAuth: () -> Unit = {},
    onOpenAiPlaylist: () -> Unit = {},
    onAvatarClick: (() -> Unit)? = null,
    onAddToQueue: ((Song) -> Unit)? = null,
    onSongMoreClick: ((Song) -> Unit)? = null,
    resetTrigger: Int = 0,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showAccountDialog by remember { mutableStateOf(false) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onSystemLocalPermissionResult(granted)
    }

    val requestOrOpenSettings: () -> Unit = {
        val canAskSystem = !state.hasAskedSystemLocalPermission ||
            LocalAudioPermissionHelper.shouldShowRationale(context)
        if (canAskSystem) {
            viewModel.markSystemLocalPermissionAsked()
            audioPermissionLauncher.launch(LocalAudioPermissionHelper.requiredPermission())
        } else {
            viewModel.dismissLocalPermissionDialog(markDenied = false)
            LocalAudioPermissionHelper.openAppPermissionSettings(context)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.syncLocalPermissionOnResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showFeedback(msg)
            viewModel.clearFeedback()
        }
    }

    LaunchedEffect(state.newlyCreatedPlaylistId) {
        val createdId = state.newlyCreatedPlaylistId ?: return@LaunchedEffect
        viewModel.consumeNewlyCreatedPlaylist()
        onPlaylistClick(createdId)
    }

    Box(Modifier.fillMaxSize()) {
        val listState = rememberLazyListState()
        androidx.compose.runtime.LaunchedEffect(resetTrigger) {
            if (resetTrigger > 0) {
                if (state.isSearchActive) {
                    viewModel.toggleSearch()
                }
                listState.animateScrollToItem(0)
            }
        }
        LibraryContent(
            state = state,
            currentPlayingSongId = playbackSnapshot.currentSong?.id,
            onToggleSearch = viewModel::toggleSearch,
            onSearchQueryChange = viewModel::onSearchQueryChange,
            onFilterSelect = viewModel::selectFilter,
            onOpenCreatePlaylist = { viewModel.setCreatePlaylistDialogVisible(true) },
            onRetry = viewModel::refresh,
            onPlayFavorites = viewModel::playFavorites,
            onPlaySong = viewModel::playSong,
            onPlayLocalSong = { song -> viewModel.playLocalSong(song) },
            onToggleFavoriteSong = viewModel::toggleFavoriteSong,
            onScanLocal = viewModel::onScanLocalActionClicked,
            onRequestLocalPermission = requestOrOpenSettings,
            onOpenAppSettings = { LocalAudioPermissionHelper.openAppPermissionSettings(context) },
            onPlaylistClick = onPlaylistClick,
            onAlbumClick = onAlbumClick,
            onArtistClick = onArtistClick,
            onOpenOffline = onOpenOffline,
            onOpenAiPlaylist = onOpenAiPlaylist,
            onAddToQueue = onAddToQueue,
            onSongMoreClick = onSongMoreClick,
            listState = listState,
            onAvatarClick = {
                if (onAvatarClick != null) {
                    onAvatarClick()
                } else if (state.isSignedIn) {
                    showAccountDialog = true
                } else {
                    onOpenAuth()
                }
            }
        )

        GrandSoniqSnackbarHost(
            hostState = snackbarHostState,
            showIcon = false,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    bottom = if (playbackSnapshot.currentSong != null) HomeDesign.DockContentPadding
                    else HomeDesign.NavHeight + 12.dp
                )
        )
    }

    if (state.showLocalPermissionDialog) {
        LocalMusicPermissionDialog(
            permanentlyDenied = state.hasAskedSystemLocalPermission &&
                !LocalAudioPermissionHelper.shouldShowRationale(context),
            onDismiss = { viewModel.dismissLocalPermissionDialog(markDenied = true) },
            onConfirm = requestOrOpenSettings
        )
    }

    if (state.showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            isSubmitting = state.isCreatingPlaylist,
            onDismiss = { viewModel.setCreatePlaylistDialogVisible(false) },
            onConfirm = viewModel::createPlaylist
        )
    }

    if (showAccountDialog) {
        AlertDialog(
            onDismissRequest = { showAccountDialog = false },
            containerColor = GrandSoniqPanel,
            titleContentColor = GrandSoniqTextPrimary,
            textContentColor = GrandSoniqTextMuted,
            title = {
                Text(
                    text = state.user.displayName.ifBlank { stringResource(R.string.library_account_title) },
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val userEmail = state.user.email.trim()
                    if (userEmail.isNotEmpty()) {
                        Text(
                            text = userEmail,
                            fontSize = 13.sp
                        )
                    }
                    TextButton(
                        onClick = {
                            showAccountDialog = false
                            onOpenAuth()
                        },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(stringResource(R.string.library_switch_account), color = GrandSoniqAccent)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAccountDialog = false
                        viewModel.signOut()
                    }
                ) {
                    Text(
                        stringResource(R.string.common_sign_out),
                        color = GrandSoniqAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccountDialog = false }) {
                    Text(stringResource(R.string.common_close), color = GrandSoniqTextMuted)
                }
            }
        )
    }
}

@Composable
internal fun LibraryContent(
    state: LibraryUiState,
    currentPlayingSongId: String?,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onFilterSelect: (LibraryFilter) -> Unit,
    onOpenCreatePlaylist: () -> Unit,
    onRetry: () -> Unit,
    onPlayFavorites: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onPlayLocalSong: (LocalDeviceSong) -> Unit,
    onToggleFavoriteSong: (Song) -> Unit,
    onScanLocal: () -> Unit,
    onRequestLocalPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onPlaylistClick: (String) -> Unit,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onOpenOffline: () -> Unit = {},
    onOpenAiPlaylist: () -> Unit = {},
    onAvatarClick: () -> Unit = {},
    onAddToQueue: ((Song) -> Unit)? = null,
    onSongMoreClick: ((Song) -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    val query = remember(state.searchQuery) { state.searchQuery.removeAccents() }

    val filteredPlaylists = remember(state.playlists, query) {
        if (query.isEmpty()) state.playlists
        else state.playlists.filter {
            it.name.removeAccents().contains(query) ||
                it.ownerName.removeAccents().contains(query)
        }
    }
    val filteredAlbums = remember(state.savedAlbums, query) {
        if (query.isEmpty()) state.savedAlbums
        else state.savedAlbums.filter {
            it.title.removeAccents().contains(query) ||
                it.artistName.removeAccents().contains(query)
        }
    }
    val filteredArtists = remember(state.followingArtists, query) {
        if (query.isEmpty()) state.followingArtists
        else state.followingArtists.filter {
            it.name.removeAccents().contains(query)
        }
    }
    val filteredFavorites = remember(state.favoriteSongs, query) {
        if (query.isEmpty()) state.favoriteSongs
        else state.favoriteSongs.filter {
            it.title.removeAccents().contains(query) ||
                it.artistName.removeAccents().contains(query)
        }
    }
    val filteredRecent = remember(state.recentSongs, query) {
        if (query.isEmpty()) state.recentSongs
        else state.recentSongs.filter {
            it.title.removeAccents().contains(query) ||
                it.artistName.removeAccents().contains(query)
        }
    }
    val filteredLocal = remember(state.localDeviceSongs, query) {
        if (query.isEmpty()) state.localDeviceSongs
        else state.localDeviceSongs.filter {
            it.title.removeAccents().contains(query) ||
                it.artistName.removeAccents().contains(query)
        }
    }
    val filteredDownloaded = remember(state.downloadedSongs, query) {
        if (query.isEmpty()) state.downloadedSongs
        else state.downloadedSongs.filter {
            it.title.removeAccents().contains(query) ||
                it.artistName.removeAccents().contains(query)
        }
    }

    val filterRowState = rememberLazyListState()
    var showAllRecent by rememberSaveable { mutableStateOf(false) }
    var showAllArtists by rememberSaveable { mutableStateOf(false) }
    val libraryPreviewLimit = 10
    LaunchedEffect(state.selectedFilter) {
        val index = LibraryFilter.entries.indexOf(state.selectedFilter)
        if (index < 0) return@LaunchedEffect
        val layoutInfo = filterRowState.layoutInfo
        if (layoutInfo.visibleItemsInfo.isEmpty() && index == 0) return@LaunchedEffect
        val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
        val viewportStart = layoutInfo.viewportStartOffset + layoutInfo.beforeContentPadding
        val viewportEnd = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
        val isClippedOrHidden = visibleItem == null ||
            visibleItem.offset < viewportStart ||
            (visibleItem.offset + visibleItem.size) > viewportEnd
        if (isClippedOrHidden) {
            val viewportSpan = (viewportEnd - viewportStart).coerceAtLeast(0)
            val centerOffset = if (visibleItem != null && viewportSpan > visibleItem.size) {
                -((viewportSpan - visibleItem.size) / 2)
            } else {
                -(viewportSpan / 3)
            }
            filterRowState.animateScrollToItem(index = index, scrollOffset = centerOffset)
        }
    }

    Box(modifier.fillMaxSize()) {
        GrandSoniqTabLayout(
            header = {
                GrandSoniqHeader(
                    title = stringResource(R.string.nav_library),
                    avatarUrl = state.user.avatarUrl,
                    onAvatarClick = onAvatarClick,
                    browseStyle = true,
                    trailingContent = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GrandSoniqHeaderAction(onToggleSearch, browseStyle = true) {
                                Icon(
                                    if (state.isSearchActive) GrandSoniqIcons.Close else GrandSoniqIcons.Search,
                                    stringResource(R.string.library_search_desc),
                                    tint = HomeDesign.Text
                                )
                            }
                            GrandSoniqHeaderAction(onOpenAiPlaylist, browseStyle = true) {
                                Icon(
                                    GrandSoniqIcons.Sparkle,
                                    stringResource(R.string.ai_playlist_entry_title),
                                    tint = HomeDesign.Lime
                                )
                            }
                            GrandSoniqHeaderAction(onOpenCreatePlaylist, browseStyle = true) {
                                Icon(
                                    GrandSoniqIcons.Add,
                                    stringResource(R.string.library_create_playlist_desc),
                                    tint = HomeDesign.Text
                                )
                            }
                        }
                    }
                )
            }
        ) { headerHeight ->
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().homeScrollBlur(),
                contentPadding = PaddingValues(top = headerHeight + 4.dp, bottom = HomeDesign.DockContentPadding),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {

            if (state.isSearchActive) {
                item {
                    BrowseSearchField(
                        value = state.searchQuery,
                        onValueChange = onSearchQueryChange,
                        hint = stringResource(R.string.library_search_placeholder),
                        modifier = Modifier.padding(horizontal = 16.dp),
                        showClear = true
                    )
                }
            }

            item {
                LazyRow(
                    state = filterRowState,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(LibraryFilter.entries) { filter ->
                        BrowseChip(
                            stringResource(filter.labelRes), filter == state.selectedFilter,
                            onClick = { onFilterSelect(filter) }
                        )
                    }
                }
            }

            if (state.isLoading && !state.hasAnyContent &&
                state.selectedFilter != LibraryFilter.LOCAL &&
                state.selectedFilter != LibraryFilter.DOWNLOADS
            ) {
                item {
                    LibraryLoadingSkeleton(
                        showRoundItems = state.selectedFilter == LibraryFilter.ALL ||
                            state.selectedFilter == LibraryFilter.ARTISTS,
                        showSquareItems = state.selectedFilter != LibraryFilter.ARTISTS,
                        songOnly = state.selectedFilter == LibraryFilter.FAVORITES,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                return@LazyColumn
            }

            val showAll = state.selectedFilter == LibraryFilter.ALL

            if (state.errorMessage != null &&
                state.selectedFilter != LibraryFilter.LOCAL &&
                state.selectedFilter != LibraryFilter.DOWNLOADS
            ) {
                if (showAll) {
                    item {
                        DownloadsSummaryCard(
                            downloadedCount = state.downloadedCount,
                            downloadingCount = state.downloadingCount,
                            downloadedBytes = state.downloadedBytes,
                            onClick = onOpenOffline
                        )
                    }
                }
                item {
                    if (state.isOfflineError) {
                        OfflineEmptyState(
                            onOpenDownloads = onOpenOffline,
                            onRetry = onRetry,
                            title = stringResource(R.string.library_offline_title),
                            subtitle = stringResource(R.string.library_offline_subtitle)
                        )
                    } else {
                        ErrorStateView(
                            message = state.errorMessage,
                            onRetry = onRetry,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                return@LazyColumn
            }

            if (showAll && filteredRecent.isNotEmpty()) {
                val displayedRecent = if (showAllRecent) filteredRecent else filteredRecent.take(libraryPreviewLimit)
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = GrandSoniqIcons.History,
                                contentDescription = null,
                                tint = GrandSoniqAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.library_recent_title),
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (filteredRecent.size > libraryPreviewLimit) {
                            Text(
                                text = stringResource(
                                    if (showAllRecent) R.string.common_collapse else R.string.common_see_more
                                ),
                                color = GrandSoniqAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { showAllRecent = !showAllRecent }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                items(displayedRecent, key = { "rec_${it.id}" }) { song ->
                    val downloaded = song.id in state.downloadedSongIds
                    val handleMore: () -> Unit = {
                        onSongMoreClick?.invoke(song) ?: onToggleFavoriteSong(song)
                    }
                    SongSwipeOptionsRow(
                        song = song,
                        onPlayClick = { onPlaySong(song, listOf(song)) },
                        onAddToQueue = onAddToQueue?.let { addFn -> { addFn(song) } },
                        onMoreClick = handleMore
                    ) {
                        SongListItem(
                            song = song,
                            isPlaying = song.id == currentPlayingSongId,
                            isDownloaded = downloaded,
                            onClick = { onPlaySong(song, listOf(song)) },
                            onMoreClick = handleMore,
                            onLongClick = onAddToQueue?.let { addFn -> { addFn(song) } }
                        )
                    }
                }
            }

            if (showAll || state.selectedFilter == LibraryFilter.PLAYLISTS) {
                item {
                    AiPlaylistEntryCard(onClick = onOpenAiPlaylist)
                }
                item {
                    LibrarySectionHeader(
                        title = stringResource(R.string.library_filter_playlists),
                        trailingAction = stringResource(R.string.library_create_new_action),
                        onTrailingClick = onOpenCreatePlaylist
                    )
                }
                if (filteredPlaylists.isEmpty()) {
                    item {
                        EmptyFilterMessage(
                            if (query.isNotBlank()) {
                                stringResource(R.string.library_empty_playlist_filter)
                            } else {
                                stringResource(R.string.library_empty_playlist)
                            }
                        )
                    }
                } else {
                    items(filteredPlaylists, key = { "pl_${it.id}" }) { playlist ->
                        PlaylistRowItem(
                            playlist = playlist,
                            onClick = { onPlaylistClick(playlist.id) }
                        )
                    }
                }
            }

            if ((showAll || state.selectedFilter == LibraryFilter.ALBUMS) && filteredAlbums.isNotEmpty()) {
                item { LibrarySectionHeader(title = stringResource(R.string.library_section_saved_albums)) }
                items(filteredAlbums, key = { "alb_${it.id}" }) { album ->
                    AlbumRowItem(
                        album = album,
                        onClick = { onAlbumClick(album.id) }
                    )
                }
            }

            if ((showAll || state.selectedFilter == LibraryFilter.ARTISTS) && filteredArtists.isNotEmpty()) {
                val displayedArtists = if (showAllArtists) {
                    filteredArtists
                } else {
                    filteredArtists.take(libraryPreviewLimit)
                }
                item {
                    LibrarySectionHeader(
                        title = stringResource(R.string.library_section_following_artists),
                        trailingAction = if (filteredArtists.size > libraryPreviewLimit) {
                            stringResource(if (showAllArtists) R.string.common_collapse else R.string.common_see_more)
                        } else {
                            null
                        },
                        onTrailingClick = if (filteredArtists.size > libraryPreviewLimit) {
                            { showAllArtists = !showAllArtists }
                        } else {
                            null
                        }
                    )
                }
                items(displayedArtists, key = { "art_${it.id}" }) { artist ->
                    ArtistRowItem(
                        artist = artist,
                        onClick = { onArtistClick(artist.id) }
                    )
                }
            }

                if (showAll || state.selectedFilter == LibraryFilter.FAVORITES) {
                    item {
                        LikedSongsCard(
                            count = state.favoriteSongs.size,
                            onClick = {
                                if (showAll) onFilterSelect(LibraryFilter.FAVORITES) else onPlayFavorites()
                            },
                            onPlay = onPlayFavorites
                        )
                    }
                }

                if (showAll) {
                    item {
                        DownloadsSummaryCard(
                            downloadedCount = state.downloadedCount,
                            downloadingCount = state.downloadingCount,
                            downloadedBytes = state.downloadedBytes,
                            onClick = onOpenOffline
                        )
                    }
                }


                if (state.selectedFilter == LibraryFilter.FAVORITES) {
                if (filteredFavorites.isEmpty()) {
                    item {
                        EmptyFilterMessage(stringResource(R.string.library_empty_favorites))
                    }
                } else {
                    items(filteredFavorites, key = { "fav_${it.id}" }) { song ->
                        val downloaded = song.id in state.downloadedSongIds
                        val handleMore: () -> Unit = {
                            onSongMoreClick?.invoke(song) ?: onToggleFavoriteSong(song)
                        }
                        SongSwipeOptionsRow(
                            song = song,
                            onPlayClick = { onPlaySong(song, filteredFavorites) },
                            onAddToQueue = onAddToQueue?.let { addFn -> { addFn(song) } },
                            onMoreClick = handleMore
                        ) {
                            SongListItem(
                                song = song,
                                isPlaying = song.id == currentPlayingSongId,
                                isDownloaded = downloaded,
                                onClick = { onPlaySong(song, filteredFavorites) },
                                onMoreClick = handleMore,
                                onLongClick = onAddToQueue?.let { addFn -> { addFn(song) } }
                            )
                        }
                    }
                }
            }

            if (state.selectedFilter == LibraryFilter.DOWNLOADS) {
                item {
                    DownloadsSummaryCard(
                        downloadedCount = state.downloadedCount,
                        downloadingCount = state.downloadingCount,
                        downloadedBytes = state.downloadedBytes,
                        onClick = onOpenOffline
                    )
                }
                item {
                    LibrarySectionHeader(
                        title = stringResource(R.string.offline_source_title),
                        trailingAction = stringResource(R.string.library_manage_downloads_action),
                        onTrailingClick = onOpenOffline
                    )
                }
                if (filteredDownloaded.isEmpty()) {
                    item {
                        EmptyFilterMessage(stringResource(R.string.offline_empty_downloads_title))
                    }
                } else {
                    items(filteredDownloaded, key = { "dl_${it.id}" }) { song ->
                        val handleMore: () -> Unit = {
                            onSongMoreClick?.invoke(song) ?: onToggleFavoriteSong(song)
                        }
                        SongSwipeOptionsRow(
                            song = song,
                            onPlayClick = { onPlaySong(song, filteredDownloaded) },
                            onAddToQueue = onAddToQueue?.let { addFn -> { addFn(song) } },
                            onMoreClick = handleMore
                        ) {
                            SongListItem(
                                song = song,
                                isPlaying = song.id == currentPlayingSongId,
                                isDownloaded = true,
                                onClick = { onPlaySong(song, filteredDownloaded) },
                                onMoreClick = handleMore,
                                onLongClick = onAddToQueue?.let { addFn -> { addFn(song) } }
                            )
                        }
                    }
                }
            }

            if (state.selectedFilter == LibraryFilter.LOCAL) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = GrandSoniqIcons.FolderOpen,
                                contentDescription = null,
                                tint = GrandSoniqAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.library_local_title, filteredLocal.size),
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Button(
                            onClick = onScanLocal,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GrandSoniqElevated,
                                contentColor = GrandSoniqAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (state.hasLocalAudioPermission) {
                                    stringResource(R.string.library_scan_device)
                                } else {
                                    stringResource(R.string.library_grant_permission)
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (!state.hasLocalAudioPermission) {
                    item {
                        LocalMusicPermissionCard(
                            isPreviouslyDenied = state.isLocalPermissionDenied,
                            onRequestPermission = onRequestLocalPermission,
                            onOpenSettings = onOpenAppSettings
                        )
                    }
                } else if (state.isScanningLocal && filteredLocal.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            repeat(5) {
                                SongSkeleton(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp),
                                    artworkSize = 46.dp
                                )
                            }
                        }
                    }
                } else if (filteredLocal.isEmpty()) {
                    item {
                        EmptyFilterMessage(
                            if (state.hasScannedLocal) {
                                stringResource(R.string.library_local_empty_found)
                            } else {
                                stringResource(R.string.library_local_empty_prompt)
                            }
                        )
                    }
                } else {
                    items(filteredLocal, key = { "loc_${it.localId}" }) { localSong ->
                        val isPlaying = currentPlayingSongId == "local_${localSong.localId}"
                        val mappedSong = remember(localSong) {
                            Song(
                                id = "local_${localSong.localId}",
                                title = localSong.title,
                                artistName = localSong.artistName,
                                audioUrl = localSong.filePath,
                                duration = localSong.durationMs
                            )
                        }
                        val localLongPress = rememberSongLongPressFeedback(
                            onAddToQueue?.let { addFn -> { addFn(mappedSong) } }
                        )
                        SongSwipeOptionsRow(
                            song = mappedSong,
                            onPlayClick = { onPlayLocalSong(localSong) },
                            onAddToQueue = onAddToQueue?.let { addFn -> { addFn(mappedSong) } }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .songRowInteractive(
                                        onClick = { onPlayLocalSong(localSong) },
                                        feedback = localLongPress,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(GrandSoniqArtworkBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = GrandSoniqIcons.MusicNote,
                                        contentDescription = null,
                                        tint = GrandSoniqAccent
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = localSong.title,
                                        color = if (isPlaying) GrandSoniqAccent else GrandSoniqTextPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${localSong.artistName} · ${DateTimeUtils.formatTrackDuration(localSong.durationMs)}",
                                        color = BrowseDesign.Muted,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isPlaying) {
                                    Icon(
                                        imageVector = GrandSoniqIcons.Equalizer,
                                        contentDescription = stringResource(R.string.common_playing),
                                        tint = GrandSoniqAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

private fun String.removeAccents(): String {
    val normalized = Normalizer.normalize(this, Normalizer.Form.NFD)
    val pattern = Pattern.compile("\\p{InCombiningDiacriticalMarks}+")
    return pattern.matcher(normalized)
        .replaceAll("")
        .replace('đ', 'd')
        .replace('Đ', 'D')
        .lowercase()
        .trim()
}

@Composable
internal fun LocalMusicPermissionDialog(
    permanentlyDenied: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GrandSoniqPanel,
        titleContentColor = GrandSoniqTextPrimary,
        title = {
            Text(
                text = stringResource(R.string.library_local_perm_title),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = if (permanentlyDenied) {
                    stringResource(R.string.library_local_perm_permanently_denied)
                } else {
                    stringResource(R.string.library_local_perm_rationale)
                },
                color = Color.White,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GrandSoniqAccent,
                    contentColor = GrandSoniqOnAccent
                )
            ) {
                Text(
                    text = if (permanentlyDenied) {
                        stringResource(R.string.library_open_settings)
                    } else {
                        stringResource(R.string.library_allow)
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.library_later), color = GrandSoniqTextMuted)
            }
        }
    )
}

@Composable
private fun LocalMusicPermissionCard(
    isPreviouslyDenied: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .browseSurface(RoundedCornerShape(16.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(GrandSoniqElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = GrandSoniqIcons.Lock,
                    contentDescription = null,
                    tint = GrandSoniqAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = if (isPreviouslyDenied) {
                    stringResource(R.string.library_local_card_title_denied)
                } else {
                    stringResource(R.string.library_local_card_title_needed)
                },
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Text(
            text = stringResource(R.string.library_local_card_desc),
            color = BrowseDesign.Muted,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )

        Spacer(Modifier.height(2.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onRequestPermission,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GrandSoniqAccent,
                    contentColor = GrandSoniqOnAccent
                ),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    stringResource(R.string.library_grant_permission),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            OutlinedButton(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = GrandSoniqTextPrimary)
            ) {
                Icon(
                    imageVector = GrandSoniqIcons.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.library_settings_btn), fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun LikedSongsCard(
    count: Int,
    onClick: () -> Unit,
    onPlay: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .browseSurface(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .browseSurface(RoundedCornerShape(10.dp), BrowseDesign.Surface2),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = GrandSoniqIcons.FavoriteFilled,
                contentDescription = null,
                tint = GrandSoniqAccent,
                modifier = Modifier.size(26.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.library_liked_songs_title),
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.home_album_tracks_count, count),
                color = BrowseDesign.Muted,
                fontSize = 13.sp
            )
        }
        if (count > 0) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(GrandSoniqAccent)
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = GrandSoniqIcons.Play,
                    contentDescription = stringResource(R.string.library_play_liked_desc),
                    tint = GrandSoniqOnAccent,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun DownloadsSummaryCard(
    downloadedCount: Int,
    downloadingCount: Int,
    downloadedBytes: Long,
    onClick: () -> Unit
) {
    val countText = stringResource(R.string.home_album_tracks_count, downloadedCount)
    val downloadingText = if (downloadingCount > 0) {
        stringResource(R.string.library_downloading_inline, downloadingCount)
    } else {
        ""
    }
    val subtitle = buildString {
        append(countText)
        if (downloadedBytes > 0L) {
            append(" · ")
            append(StorageManager.formatSize(downloadedBytes))
        }
        append(downloadingText)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .browseSurface(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .browseSurface(RoundedCornerShape(10.dp), BrowseDesign.Surface2),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = GrandSoniqIcons.CloudDownload,
                contentDescription = null,
                tint = GrandSoniqAccent,
                modifier = Modifier.size(26.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.library_downloaded_music_title),
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = BrowseDesign.Muted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = GrandSoniqIcons.ChevronRight,
            contentDescription = stringResource(R.string.library_open_downloads_desc),
            tint = GrandSoniqTextMuted,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun LibrarySectionHeader(
    title: String,
    trailingAction: String? = null,
    onTrailingClick: (() -> Unit)? = null
) {
    BrowseSectionHeader(
        title, Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp),
        action = trailingAction, actionColor = BrowseDesign.Lime, onAction = onTrailingClick
    )
}

@Composable
private fun PlaylistRowItem(
    playlist: Playlist,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GrandSoniqArtwork(
            url = playlist.coverUrl,
            modifier = Modifier.size(56.dp),
            shape = RoundedCornerShape(10.dp),
            fallbackIcon = GrandSoniqIcons.QueueMusic
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = playlist.name,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (playlist.isCollaborative) {
                    Icon(
                        imageVector = GrandSoniqIcons.Group,
                        contentDescription = stringResource(R.string.library_collab_desc),
                        tint = GrandSoniqAccent,
                        modifier = Modifier.size(14.dp)
                    )
                }
                val visibilityLabel = stringResource(
                    if (playlist.isPublic) R.string.playlist_visibility_public else R.string.playlist_visibility_private
                )
                Icon(
                    imageVector = if (playlist.isPublic) GrandSoniqIcons.Public else GrandSoniqIcons.Lock,
                    contentDescription = visibilityLabel,
                    tint = GrandSoniqTextMuted,
                    modifier = Modifier.size(13.dp)
                )
                val countLabel = stringResource(R.string.home_playlist_songs_count, playlist.songIds.size)
                Text(
                    text = "$visibilityLabel · $countLabel",
                    color = BrowseDesign.Muted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = GrandSoniqIcons.ChevronRight,
            contentDescription = null,
            tint = GrandSoniqTextMuted
        )
    }
}

@Composable
private fun AlbumRowItem(
    album: Album,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GrandSoniqArtwork(
            url = album.coverUrl,
            modifier = Modifier.size(56.dp),
            shape = RoundedCornerShape(10.dp),
            fallbackIcon = GrandSoniqIcons.Album
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = album.title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.library_album_subtitle, album.artistName, album.songIds.size),
                color = BrowseDesign.Muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = GrandSoniqIcons.ChevronRight,
            contentDescription = null,
            tint = GrandSoniqTextMuted
        )
    }
}

@Composable
private fun ArtistRowItem(
    artist: Artist,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GrandSoniqArtwork(
            url = artist.avatarUrl,
            modifier = Modifier.size(56.dp),
            shape = CircleShape,
            fallbackIcon = GrandSoniqIcons.Person
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = artist.name,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (artist.isVerified) BrowseVerifiedBadge()
            }
            Text(
                text = stringResource(
                    R.string.library_artist_subtitle,
                    DateTimeUtils.formatFollowerCount(LocalContext.current, artist.followerCount)
                ),
                color = BrowseDesign.Muted,
                fontSize = 12.sp
            )
        }
        Icon(
            imageVector = GrandSoniqIcons.ChevronRight,
            contentDescription = null,
            tint = GrandSoniqTextMuted
        )
    }
}

@Composable
private fun AiPlaylistEntryCard(
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .browseSurface(RoundedCornerShape(14.dp), BrowseDesign.Surface2)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .browseSurface(RoundedCornerShape(10.dp), HomeDesign.Lime.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = GrandSoniqIcons.Sparkle,
                contentDescription = null,
                tint = HomeDesign.Lime,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.ai_playlist_entry_title),
                color = GrandSoniqTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.ai_playlist_entry_subtitle),
                color = BrowseDesign.Muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = GrandSoniqIcons.ChevronRight,
            contentDescription = null,
            tint = GrandSoniqTextMuted
        )
    }
}

@Composable
private fun EmptyFilterMessage(text: String) {
    BrowseEmptyState(text, GrandSoniqIcons.MusicNote, Modifier.padding(horizontal = 16.dp))
}

@Preview(showBackground = true, backgroundColor = 0xFF0E0D14, widthDp = 390, heightDp = 820, locale = "vi")
@Composable
private fun LibraryScreenPreview() {
    val sampleSongs = listOf(
        Song(id = "s1", title = "Sau cơn mưa", artistName = "An Nhiên", duration = 225_000L),
        Song(id = "s2", title = "Đèn phố", artistName = "Hải Nam", duration = 210_000L)
    )
    val sampleState = LibraryUiState(
        isLoading = false,
        user = User(uid = "u1", displayName = "Minh Anh"),
        playlists = listOf(
            Playlist(
                id = "pl_1",
                name = "Đường về nhà",
                ownerName = "Minh Anh",
                songIds = List(14) { "s$it" },
                isCollaborative = true
            ),
            Playlist(
                id = "pl_2",
                name = "Nhạc chill code đêm",
                ownerName = "GrandSoniq",
                songIds = List(20) { "s$it" }
            )
        ),
        savedAlbums = listOf(
            Album(id = "alb_1", title = "Phố đêm", artistName = "Hải Nam", songIds = List(8) { "s$it" })
        ),
        followingArtists = listOf(
            Artist(id = "art_1", name = "An Nhiên", followerCount = 124_500L, isVerified = true)
        ),
        favoriteSongs = sampleSongs,
        recentSongs = sampleSongs
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Box(Modifier.fillMaxSize().browseBackdrop()) {
            PlayerDockLayout(
                overlay = true,
                content = {
                    LibraryContent(
                        state = sampleState,
                        currentPlayingSongId = "s1",
                        onToggleSearch = {},
                        onSearchQueryChange = {},
                        onFilterSelect = {},
                        onOpenCreatePlaylist = {},
                        onRetry = {},
                        onPlayFavorites = {},
                        onPlaySong = { _, _ -> },
                        onPlayLocalSong = {},
                        onToggleFavoriteSong = {},
                        onScanLocal = {},
                        onRequestLocalPermission = {},
                        onOpenAppSettings = {},
                        onPlaylistClick = {},
                        onAlbumClick = {},
                        onArtistClick = {}
                    )
                },
                dock = {
                    Column {
                        MiniPlayerBar(
                            song = sampleSongs.first(),
                            isPlaying = true,
                            progress = 0.32f,
                            onTogglePlayPause = {},
                            onNext = {},
                            onClick = {}
                        )
                        GrandSoniqBottomBar(
                            selectedTab = MainTab.Library,
                            enabledTabs = MainTab.entries.toSet(),
                            onTabSelected = {},
                            selectedColor = BrowseDesign.Lime,
                            unselectedColor = BrowseDesign.Muted
                        )
                    }
                }
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, heightDp = 820)
@Composable
private fun LibraryLocalPermissionDeniedPreview() {
    val sampleState = LibraryUiState(
        isLoading = false,
        selectedFilter = LibraryFilter.LOCAL,
        hasLocalAudioPermission = false,
        isLocalPermissionDenied = true
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(GrandSoniqBackground)
        ) {
            LibraryContent(
                state = sampleState,
                currentPlayingSongId = null,
                onToggleSearch = {},
                onSearchQueryChange = {},
                onFilterSelect = {},
                onOpenCreatePlaylist = {},
                onRetry = {},
                onPlayFavorites = {},
                onPlaySong = { _, _ -> },
                onPlayLocalSong = {},
                onToggleFavoriteSong = {},
                onScanLocal = {},
                onRequestLocalPermission = {},
                onOpenAppSettings = {},
                onPlaylistClick = {},
                onAlbumClick = {},
                onArtistClick = {}
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514)
@Composable
private fun LocalMusicPermissionDialogPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        LocalMusicPermissionDialog(
            permanentlyDenied = false,
            onDismiss = {},
            onConfirm = {}
        )
    }
}
