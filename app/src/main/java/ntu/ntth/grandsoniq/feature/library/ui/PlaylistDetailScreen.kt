package ntu.ntth.grandsoniq.feature.library.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowCircleDown
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ntu.ntth.grandsoniq.core.common.DateTimeUtils
import ntu.ntth.grandsoniq.core.common.GrandSoniqShareLinks
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.PlaylistMember
import ntu.ntth.grandsoniq.core.model.PlaylistRole
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.DetailScreenSkeleton
import ntu.ntth.grandsoniq.core.ui.ErrorStateView
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.GrandSoniqConfirmDialog
import ntu.ntth.grandsoniq.core.ui.GrandSoniqSnackbarHost
import ntu.ntth.grandsoniq.core.ui.showFeedback
import ntu.ntth.grandsoniq.core.ui.GrandSoniqBottomNavBar
import ntu.ntth.grandsoniq.core.ui.MainNavTab
import ntu.ntth.grandsoniq.core.ui.MiniPlayerBar
import ntu.ntth.grandsoniq.core.ui.PrimaryPlayPillButton
import ntu.ntth.grandsoniq.core.ui.RoundActionIconButton
import ntu.ntth.grandsoniq.core.ui.SongListItem
import ntu.ntth.grandsoniq.core.ui.SwipeToQueueRow
import ntu.ntth.grandsoniq.core.ui.showQueueAddedSnackbar
import ntu.ntth.grandsoniq.core.ui.stepVerticalDragSwap
import ntu.ntth.grandsoniq.feature.library.viewmodel.PlaylistDetailUiState
import ntu.ntth.grandsoniq.feature.library.viewmodel.PlaylistDetailViewModel
import ntu.ntth.grandsoniq.feature.player.service.PlaybackUiSnapshot
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackgroundGlow
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqElevated
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playbackSnapshot: PlaybackUiSnapshot,
    onBack: () -> Unit,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (String) -> Unit,
    onPremiumRequired: () -> Unit,
    viewModel: PlaylistDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var selectedSongForSheet by remember { mutableStateOf<Song?>(null) }

    LaunchedEffect(state.isDeleted) {
        if (state.isDeleted) onBack()
    }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showFeedback(msg)
            viewModel.clearFeedback()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GrandSoniqBackground)
    ) {
        PlaylistDetailContent(
            state = state,
            playbackSnapshot = playbackSnapshot,
            onBack = onBack,
            onRetry = { viewModel.load() },
            onOpenInvite = viewModel::openInviteCollaboratorSheet,
            onOpenMembers = { viewModel.setMembersSheetVisible(true) },
            onToggleReorder = viewModel::toggleReorderingMode,
            onBeginSongReorder = viewModel::beginSongReorder,
            onMoveSong = viewModel::moveSongPreview,
            onCommitSongReorder = viewModel::commitSongReorder,
            onCancelSongReorder = viewModel::cancelSongReorder,
            onToggleSave = viewModel::toggleSavePlaylist,
            onToggleDownload = { viewModel.toggleDownloadPlaylist(onPremiumRequired) },
            onShare = { viewModel.setShareSheetVisible(true) },
            onOpenMoreMenu = { viewModel.setMenuSheetVisible(true) },
            onTogglePublic = viewModel::togglePlaylistPublic,
            onToggleShuffle = viewModel::toggleShuffle,
            onPlayAll = { viewModel.playAll(shuffle = playbackSnapshot.isShuffle) },
            onOpenAddSongs = { viewModel.setAddSongsSheetVisible(true) },
            onQuickAddSong = viewModel::addSongToPlaylist,
            onOpenEdit = { viewModel.setEditDialogVisible(true) },
            onDeletePlaylist = { viewModel.setDeleteConfirmVisible(true) },
            onSongClick = viewModel::playSong,
            onSongMoreClick = { selectedSongForSheet = it },
            onAddSongToQueue = { song ->
                val result = viewModel.enqueueSong(song)
                coroutineScope.launch {
                    showQueueAddedSnackbar(snackbarHostState, song, result) {
                        viewModel.undoEnqueueSong(song.id)
                    }
                }
            }
        )

        GrandSoniqSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        )
    }

    if (state.showMenuSheet) {
        PlaylistMenuBottomSheet(
            state = state,
            onDismiss = { viewModel.setMenuSheetVisible(false) },
            onShare = {
                viewModel.setMenuSheetVisible(false)
                viewModel.setShareSheetVisible(true)
            },
            onEditDetails = {
                viewModel.setMenuSheetVisible(false)
                viewModel.setEditDialogVisible(true)
            },
            onDelete = {
                viewModel.setMenuSheetVisible(false)
                viewModel.setDeleteConfirmVisible(true)
            },
            onInvite = {
                viewModel.setMenuSheetVisible(false)
                viewModel.openInviteCollaboratorSheet()
            },
            onOpenMembers = {
                viewModel.setMenuSheetVisible(false)
                viewModel.setMembersSheetVisible(true)
            },
            onAddSongs = {
                viewModel.setMenuSheetVisible(false)
                viewModel.setAddSongsSheetVisible(true)
            },
            onToggleReorder = {
                viewModel.setMenuSheetVisible(false)
                viewModel.toggleReorderingMode()
            },
            onToggleSave = {
                viewModel.setMenuSheetVisible(false)
                viewModel.toggleSavePlaylist()
            },
            onTogglePublic = {
                viewModel.setMenuSheetVisible(false)
                viewModel.togglePlaylistPublic()
            }
        )
    }

    if (state.showShareSheet && state.canShare) {
        PlaylistShareBottomSheet(
            state = state,
            onDismiss = { viewModel.setShareSheetVisible(false) },
            onToggleCollaborative = viewModel::setCollaborativeEnabled,
            onCopyLink = { url ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("GrandSoniq Playlist Link", url))
                viewModel.setShareSheetVisible(false)
                viewModel.notifyMessage("Đã sao chép liên kết: $url")
            },
            onShareSms = { shareText ->
                viewModel.setShareSheetVisible(false)
                val smsIntent = Intent(Intent.ACTION_SENDTO, "smsto:".toUri()).apply {
                    putExtra("sms_body", shareText)
                }
                runCatching {
                    context.startActivity(smsIntent)
                }.onFailure {
                    val fallback = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(Intent.createChooser(fallback, "Gửi liên kết qua tin nhắn"))
                }
            },
            onShareSystem = { shareText ->
                viewModel.setShareSheetVisible(false)
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, state.playlist.name)
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                context.startActivity(Intent.createChooser(sendIntent, "Chia sẻ liên kết playlist"))
            }
        )
    }

    if (state.showMembersSheet) {
        CollaborativeMembersSheet(
            members = state.members,
            currentUserUid = state.currentUserUid,
            currentUserRole = state.currentUserRole,
            canManageMembers = state.canManageMembers,
            version = state.playlist.version,
            onDismiss = { viewModel.setMembersSheetVisible(false) },
            onInviteClick = {
                viewModel.setMembersSheetVisible(false)
                viewModel.openInviteCollaboratorSheet()
            },
            onChangeRole = viewModel::changeMemberRole,
            onRemoveMember = viewModel::removeMember
        )
    }

    if (state.showEditDialog) {
        PlaylistEditDetailsSheet(
            playlist = state.playlist,
            coverUrl = state.playlist.coverUrl.ifBlank {
                state.songs.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl.orEmpty()
            },
            canDelete = state.canDelete,
            isSaving = state.isUpdatingPlaylist,
            errorMessage = state.editErrorMessage,
            onDismiss = { viewModel.setEditDialogVisible(false) },
            onSave = { name, desc, isPublic, newCoverUri ->
                viewModel.updatePlaylist(
                    name = name,
                    description = desc,
                    isPublic = isPublic,
                    isCollaborative = state.playlist.isCollaborative,
                    newCoverUri = newCoverUri
                )
            },
            onRequestDelete = {
                viewModel.setEditDialogVisible(false)
                viewModel.setDeleteConfirmVisible(true)
            }
        )
    }

    if (state.showDeleteConfirmDialog) {
        GrandSoniqConfirmDialog(
            title = "Xóa danh sách phát?",
            message = "Bạn có chắc muốn xóa playlist \"${state.playlist.name}\"? Thao tác này không thể hoàn tác.",
            confirmText = "Xóa",
            isDestructive = true,
            onConfirm = viewModel::deletePlaylist,
            onDismiss = { viewModel.setDeleteConfirmVisible(false) }
        )
    }

    if (state.showAddSongsSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.setAddSongsSheetVisible(false) },
            containerColor = GrandSoniqPanel,
            contentColor = GrandSoniqTextPrimary
        ) {
            Text(
                text = "Thêm bài hát vào playlist",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            if (state.availableSongsToAdd.isEmpty()) {
                Text(
                    text = "Tất cả bài hát trên Firestore đã nằm trong playlist này.",
                    color = GrandSoniqTextMuted,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(20.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(state.availableSongsToAdd, key = { it.id }) { song ->
                        ListItem(
                            headlineContent = {
                                Text(song.title, color = GrandSoniqTextPrimary, maxLines = 1)
                            },
                            supportingContent = {
                                Text(song.artistName, color = GrandSoniqTextMuted, maxLines = 1)
                            },
                            leadingContent = {
                                GrandSoniqArtwork(
                                    url = song.coverUrl,
                                    modifier = Modifier.size(44.dp),
                                    shape = RoundedCornerShape(7.dp),
                                    fallbackIcon = Icons.Rounded.MusicNote
                                )
                            },
                            trailingContent = {
                                val isAdding = song.id in state.addingSongIds
                                IconButton(
                                    onClick = { viewModel.addSongToPlaylist(song) },
                                    enabled = !isAdding
                                ) {
                                    Icon(
                                        Icons.Filled.Add,
                                        contentDescription = "Thêm",
                                        tint = if (isAdding) GrandSoniqTextMuted else GrandSoniqAccent
                                    )
                                }
                            },
                            colors = ListItemDefaults.colors(containerColor = GrandSoniqPanel)
                        )
                    }
                }
            }
        }
    }

    selectedSongForSheet?.let { song ->
        val isFav = song.id in state.favoriteSongIds
        val isDown = song.id in state.downloadedSongIds
        ModalBottomSheet(
            onDismissRequest = { selectedSongForSheet = null },
            containerColor = GrandSoniqPanel,
            contentColor = GrandSoniqTextPrimary
        ) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                ListItem(
                    headlineContent = { Text(song.title, color = GrandSoniqTextPrimary, fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text(song.artistName, color = GrandSoniqTextMuted) },
                    leadingContent = {
                        GrandSoniqArtwork(
                            url = song.coverUrl,
                            modifier = Modifier.size(48.dp),
                            shape = RoundedCornerShape(8.dp)
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = GrandSoniqPanel)
                )
                SheetActionRow(
                    icon = Icons.Filled.PlayArrow,
                    label = "Phát bài hát này",
                    onClick = {
                        viewModel.playSong(song)
                        selectedSongForSheet = null
                    }
                )
                SheetActionRow(
                    icon = if (isFav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    label = if (isFav) "Bỏ khỏi bài hát đã thích" else "Thêm vào bài hát đã thích",
                    tint = if (isFav) GrandSoniqAccent else GrandSoniqTextPrimary,
                    onClick = {
                        viewModel.toggleFavoriteSong(song)
                        selectedSongForSheet = null
                    }
                )
                SheetActionRow(
                    icon = if (isDown) Icons.Filled.ArrowCircleDown else Icons.Outlined.DownloadForOffline,
                    label = if (isDown) "Xóa bản tải xuống" else "Tải xuống nghe ngoại tuyến",
                    tint = if (isDown) GrandSoniqAccent else GrandSoniqTextPrimary,
                    onClick = {
                        viewModel.toggleDownloadSong(song, onPremiumRequired)
                        selectedSongForSheet = null
                    }
                )
                song.resolvedArtists().forEach { (artistId, artistName) ->
                    SheetActionRow(
                        icon = Icons.Rounded.Person,
                        label = "Xem hồ sơ nghệ sĩ ($artistName)",
                        onClick = {
                            selectedSongForSheet = null
                            onArtistClick(artistId)
                        }
                    )
                }
                if (song.albumId.isNotBlank()) {
                    SheetActionRow(
                        icon = Icons.Rounded.Album,
                        label = "Xem album",
                        onClick = {
                            selectedSongForSheet = null
                            onAlbumClick(song.albumId)
                        }
                    )
                }
                if (state.canEdit) {
                    SheetActionRow(
                        icon = Icons.Outlined.Delete,
                        label = "Xóa khỏi playlist",
                        tint = Color(0xFFFF7A7A),
                        onClick = {
                            viewModel.removeSongFromPlaylist(song)
                            selectedSongForSheet = null
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun PlaylistDetailContent(
    state: PlaylistDetailUiState,
    playbackSnapshot: PlaybackUiSnapshot,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpenInvite: () -> Unit,
    onToggleSave: () -> Unit,
    onToggleDownload: () -> Unit,
    onShare: () -> Unit,
    onToggleShuffle: () -> Unit,
    onPlayAll: () -> Unit,
    onOpenAddSongs: () -> Unit,
    onOpenEdit: () -> Unit,
    onDeletePlaylist: () -> Unit,
    onSongClick: (Song) -> Unit,
    onSongMoreClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
    onOpenMembers: () -> Unit = {},
    onToggleReorder: () -> Unit = {},
    onBeginSongReorder: () -> Unit = {},
    onMoveSong: (Int, Int) -> Unit = { _, _ -> },
    onCommitSongReorder: () -> Unit = {},
    onCancelSongReorder: () -> Unit = {},
    onQuickAddSong: (Song) -> Unit = {},
    onOpenMoreMenu: () -> Unit = {},
    onTogglePublic: () -> Unit = {},
    onAddSongToQueue: (Song) -> Unit = {}
) {
    if (state.isLoading && state.playlist.id.isBlank() && state.songs.isEmpty()) {
        DetailScreenSkeleton(isRoundHero = false, modifier = modifier)
        return
    }
    if (state.errorMessage != null) {
        Column(modifier.fillMaxSize()) {
            PlaylistTopBar(
                onBack = onBack,
                showMore = false,
                onMoreClick = {}
            )
            ErrorStateView(
                message = state.errorMessage,
                onRetry = onRetry,
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    val playlist = state.playlist
    val coverUrl = playlist.coverUrl.ifBlank {
        state.songs.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl.orEmpty()
    }
    val totalMinutes = DateTimeUtils.formatTotalMinutes(state.songs.sumOf { it.duration })
    val allDownloaded = state.songs.isNotEmpty() &&
        state.songs.all { it.id in state.downloadedSongIds }
    val canDragReorder = state.canEdit && state.songs.size > 1
    var draggedSongId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableFloatStateOf(168f) }
    val latestSongs by rememberUpdatedState(state.songs)

    val handleDragDelta: (Float) -> Unit = { deltaY ->
        val activeId = draggedSongId
        val currentIdx = if (activeId != null) latestSongs.indexOfFirst { it.id == activeId } else -1
        val step = stepVerticalDragSwap(
            currentIndex = currentIdx,
            itemCount = latestSongs.size,
            dragOffsetY = dragOffsetY + deltaY,
            rowHeightPx = rowHeightPx,
            onSwap = onMoveSong
        )
        dragOffsetY = step.remainingOffsetY
    }

    val finishDrag: (commit: Boolean) -> Unit = { commit ->
        draggedSongId = null
        dragOffsetY = 0f
        if (commit) onCommitSongReorder() else onCancelSongReorder()
    }

    val showEmptyBuilder = state.canEdit && state.songs.isEmpty()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        if (showEmptyBuilder) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(GrandSoniqBackgroundGlow, GrandSoniqBackground)
                            )
                        )
                ) {
                    PlaylistTopBar(
                        onBack = onBack,
                        showMore = true,
                        onMoreClick = onOpenMoreMenu
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(GrandSoniqElevated)
                                .clickable(enabled = state.canEditMetadata, onClick = onOpenEdit),
                            contentAlignment = Alignment.Center
                        ) {
                            if (coverUrl.isNotBlank()) {
                                GrandSoniqArtwork(
                                    url = coverUrl,
                                    modifier = Modifier.fillMaxSize(),
                                    shape = RoundedCornerShape(10.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Chỉnh sửa playlist",
                                    tint = GrandSoniqTextMuted,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = playlist.name,
                                    color = GrandSoniqTextPrimary,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (state.canEditMetadata) {
                                    Text(
                                        text = "Thay đổi",
                                        color = GrandSoniqTextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(GrandSoniqElevated)
                                            .clickable(onClick = onOpenEdit)
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            if (playlist.description.isNotBlank()) {
                                Text(
                                    text = playlist.description,
                                    color = GrandSoniqTextMuted,
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (state.canManageMembers) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .border(1.dp, GrandSoniqTextMuted, CircleShape)
                                            .clickable(onClick = onOpenInvite),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = "Mời bạn cộng tác",
                                            tint = GrandSoniqTextPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable(onClick = onOpenMembers)
                                        .padding(end = 6.dp)
                                ) {
                                    GrandSoniqArtwork(
                                        url = state.ownerAvatarUrl,
                                        modifier = Modifier.size(26.dp),
                                        shape = CircleShape,
                                        fallbackIcon = Icons.Rounded.Person,
                                        iconSizeFraction = 0.58f
                                    )
                                    Text(
                                        text = playlist.ownerName.ifBlank { "GrandSoniq" },
                                        color = GrandSoniqTextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (state.members.size > 1) {
                                        Text(
                                            text = "· ${state.members.size} thành viên",
                                            color = GrandSoniqAccent,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (state.canEditMetadata) {
                            IconButton(onClick = onTogglePublic) {
                                Icon(
                                    imageVector = if (playlist.isPublic) Icons.Outlined.Public else Icons.Outlined.Lock,
                                    contentDescription = if (playlist.isPublic) "Công khai" else "Riêng tư",
                                    tint = GrandSoniqTextMuted,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        if (state.canShare || state.canEditMetadata) {
                            IconButton(onClick = onShare) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = if (state.canShare) {
                                        "Chia sẻ liên kết"
                                    } else {
                                        "Không thể chia sẻ playlist riêng tư"
                                    },
                                    tint = if (state.canShare) {
                                        GrandSoniqTextMuted
                                    } else {
                                        GrandSoniqTextMuted.copy(alpha = 0.35f)
                                    },
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Text(
                            text = if (playlist.isPublic) "Công khai · Có thể chia sẻ" else "Riêng tư · Không thể chia sẻ",
                            color = GrandSoniqTextMuted,
                            fontSize = 12.sp
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Button(
                            onClick = onOpenAddSongs,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GrandSoniqTextPrimary,
                                contentColor = GrandSoniqBackground
                            ),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 13.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Thêm vào danh sách phát này",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (state.availableSongsToAdd.isNotEmpty()) {
                item {
                    Text(
                        text = "Bài hát Gợi ý",
                        color = GrandSoniqTextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp)
                    )
                }
                items(state.availableSongsToAdd.take(15), key = { "suggest_${it.id}" }) { song ->
                    val isAdding = song.id in state.addingSongIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isAdding) { onQuickAddSong(song) }
                            .padding(horizontal = 20.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GrandSoniqArtwork(
                            url = song.coverUrl,
                            modifier = Modifier.size(48.dp),
                            shape = RoundedCornerShape(6.dp),
                            fallbackIcon = Icons.Rounded.MusicNote
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = song.title,
                                color = GrandSoniqTextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = song.artistName,
                                color = GrandSoniqTextMuted,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onQuickAddSong(song) },
                            enabled = !isAdding
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddCircleOutline,
                                contentDescription = "Thêm bài hát",
                                tint = if (isAdding) GrandSoniqTextMuted.copy(alpha = 0.45f) else GrandSoniqTextMuted,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        } else {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(GrandSoniqBackgroundGlow, GrandSoniqBackground)
                        )
                    )
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PlaylistTopBar(
                        onBack = onBack,
                        showMore = true,
                        onMoreClick = onOpenMoreMenu
                    )

                    Spacer(Modifier.height(6.dp))

                    GrandSoniqArtwork(
                        url = coverUrl,
                        modifier = Modifier.size(210.dp),
                        shape = RoundedCornerShape(14.dp),
                        fallbackIcon = Icons.AutoMirrored.Rounded.QueueMusic,
                        iconSizeFraction = 0.36f
                    )

                    Spacer(Modifier.height(18.dp))

                    Text(
                        text = playlist.name,
                        color = GrandSoniqTextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = buildString {
                            append("Tạo bởi ${playlist.ownerName.ifBlank { "GrandSoniq" }}")
                            append(" · ${state.songs.size} bài hát")
                            if (totalMinutes > 0L) append(" · $totalMinutes phút")
                        },
                        color = GrandSoniqTextMuted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )

                    if (playlist.description.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = playlist.description,
                            color = GrandSoniqTextMuted,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 28.dp)
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    if (state.currentUserRole != PlaylistRole.NONE) {
                        PlaylistRoleBadge(role = state.currentUserRole)
                        Spacer(Modifier.height(10.dp))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.canEditMetadata) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(GrandSoniqElevated)
                                    .clickable(onClick = onTogglePublic)
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (playlist.isPublic) Icons.Outlined.Public else Icons.Outlined.Lock,
                                    contentDescription = if (playlist.isPublic) "Công khai" else "Riêng tư",
                                    tint = if (playlist.isPublic) GrandSoniqAccent else GrandSoniqTextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (playlist.isPublic) "Công khai" else "Riêng tư",
                                    color = GrandSoniqTextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        if (state.canManageMembers) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(GrandSoniqElevated)
                                    .clickable(onClick = onOpenInvite)
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PersonAdd,
                                    contentDescription = "Mời bạn",
                                    tint = GrandSoniqTextPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Mời bạn",
                                    color = GrandSoniqTextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        if (state.members.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(GrandSoniqElevated)
                                    .clickable(onClick = onOpenMembers)
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Group,
                                    contentDescription = "Thành viên",
                                    tint = GrandSoniqAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Thành viên (${state.members.size})",
                                    color = GrandSoniqTextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        if (state.canEdit && state.songs.size > 1) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (state.isReorderingSongs) GrandSoniqAccent.copy(alpha = 0.22f)
                                        else GrandSoniqElevated
                                    )
                                    .clickable(onClick = onToggleReorder)
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (state.isReorderingSongs) Icons.Filled.Check else Icons.Outlined.SwapVert,
                                    contentDescription = "Sắp xếp bài hát",
                                    tint = if (state.isReorderingSongs) GrandSoniqAccent else GrandSoniqTextPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (state.isReorderingSongs) "Xong" else "Sắp xếp",
                                    color = if (state.isReorderingSongs) GrandSoniqAccent else GrandSoniqTextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(onClick = onToggleSave) {
                                Icon(
                                    imageVector = if (state.isSaved) {
                                        Icons.Filled.BookmarkAdded
                                    } else {
                                        Icons.Outlined.BookmarkAdd
                                    },
                                    contentDescription = "Lưu playlist",
                                    tint = if (state.isSaved) GrandSoniqAccent else GrandSoniqTextPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            IconButton(onClick = onToggleDownload) {
                                Icon(
                                    imageVector = if (allDownloaded) {
                                        Icons.Filled.ArrowCircleDown
                                    } else {
                                        Icons.Outlined.DownloadForOffline
                                    },
                                    contentDescription = "Tải playlist",
                                    tint = if (allDownloaded) GrandSoniqAccent else GrandSoniqTextPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            if (state.canShare || state.canEditMetadata) {
                                IconButton(onClick = onShare) {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = if (state.canShare) {
                                            "Chia sẻ"
                                        } else {
                                            "Không thể chia sẻ playlist riêng tư"
                                        },
                                        tint = if (state.canShare) {
                                            GrandSoniqTextPrimary
                                        } else {
                                            GrandSoniqTextMuted.copy(alpha = 0.38f)
                                        },
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RoundActionIconButton(
                                icon = Icons.Filled.Shuffle,
                                contentDescription = "Phát ngẫu nhiên",
                                onClick = onToggleShuffle,
                                iconTint = if (playbackSnapshot.isShuffle) {
                                    GrandSoniqAccent
                                } else {
                                    GrandSoniqTextPrimary
                                }
                            )
                            PrimaryPlayPillButton(
                                text = "Phát",
                                onClick = onPlayAll
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                }
            }
        }

        if (state.songs.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Playlist chưa có bài hát nào.",
                        color = GrandSoniqTextMuted,
                        fontSize = 14.sp
                    )
                    if (state.canEdit) {
                        Button(
                            onClick = onOpenAddSongs,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GrandSoniqElevated,
                                contentColor = GrandSoniqAccent
                            )
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Thêm bài hát")
                        }
                    }
                }
            }
        } else {
            itemsIndexed(state.songs, key = { _, song -> song.id }) { index, song ->
                val isDragging = song.id == draggedSongId
                val dragRowModifier = Modifier
                    .zIndex(if (isDragging) 1f else 0f)
                    .then(if (isDragging) Modifier else Modifier.animateItem())
                    .graphicsLayer {
                        if (isDragging) {
                            translationY = dragOffsetY
                            scaleX = 1.02f
                            scaleY = 1.02f
                            shadowElevation = 12f
                        }
                    }
                    .onSizeChanged { size ->
                        if (size.height > 0) rowHeightPx = size.height.toFloat()
                    }
                    .then(
                        if (canDragReorder) {
                            Modifier.pointerInput(song.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        draggedSongId = song.id
                                        dragOffsetY = 0f
                                        onBeginSongReorder()
                                    },
                                    onDragEnd = { finishDrag(true) },
                                    onDragCancel = { finishDrag(false) },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        handleDragDelta(dragAmount.y)
                                    }
                                )
                            }
                        } else {
                            Modifier
                        }
                    )

                if (state.isReorderingSongs && state.canEdit) {
                    ReorderableSongRow(
                        song = song,
                        index = index,
                        isDragging = isDragging,
                        modifier = dragRowModifier,
                        onDragHandleModifier = Modifier.pointerInput(song.id) {
                            detectDragGestures(
                                onDragStart = {
                                    draggedSongId = song.id
                                    dragOffsetY = 0f
                                    onBeginSongReorder()
                                },
                                onDragEnd = { finishDrag(true) },
                                onDragCancel = { finishDrag(false) },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    handleDragDelta(dragAmount.y)
                                }
                            )
                        }
                    )
                } else {
                    SwipeToQueueRow(
                        enabled = draggedSongId == null,
                        onSwipeToQueue = { onAddSongToQueue(song) },
                        modifier = dragRowModifier
                    ) {
                        SongListItem(
                            song = song,
                            isPlaying = playbackSnapshot.currentSong?.id == song.id,
                            isPlaybackActive = playbackSnapshot.currentSong?.id == song.id && playbackSnapshot.isPlaying,
                            isDownloaded = song.id in state.downloadedSongIds,
                            onClick = { onSongClick(song) },
                            onMoreClick = { onSongMoreClick(song) },
                            modifier = if (isDragging) {
                                Modifier
                                    .padding(horizontal = 8.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(GrandSoniqElevated)
                                    .border(1.dp, GrandSoniqAccent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            } else {
                                Modifier
                            }
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun PlaylistTopBar(
    onBack: () -> Unit,
    showMore: Boolean,
    onMoreClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(GrandSoniqElevated.copy(alpha = 0.72f))
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Quay lại",
                tint = GrandSoniqTextPrimary
            )
        }
        if (showMore) {
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(GrandSoniqElevated.copy(alpha = 0.72f))
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "Tùy chọn playlist",
                    tint = GrandSoniqTextPrimary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistEditDetailsSheet(
    playlist: Playlist,
    coverUrl: String,
    canDelete: Boolean,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (name: String, description: String, isPublic: Boolean, newCoverUri: Uri?) -> Unit,
    onRequestDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(playlist.id, playlist.name) { mutableStateOf(playlist.name) }
    var description by remember(playlist.id, playlist.description) { mutableStateOf(playlist.description) }
    var isPublic by remember(playlist.id, playlist.isPublic) { mutableStateOf(playlist.isPublic) }
    var selectedCoverUri by remember(playlist.id) { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri ->
        if (pickedUri != null) {
            selectedCoverUri = pickedUri
        }
    }

    val openPhotoPicker = {
        if (!isSaving) {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = GrandSoniqElevated,
        unfocusedContainerColor = GrandSoniqElevated,
        focusedBorderColor = GrandSoniqDivider,
        unfocusedBorderColor = Color.Transparent,
        focusedTextColor = GrandSoniqTextPrimary,
        unfocusedTextColor = GrandSoniqTextPrimary,
        cursorColor = GrandSoniqAccent
    )
    val previewCover = selectedCoverUri?.toString() ?: coverUrl
    val canSave = name.isNotBlank() && !isSaving

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = sheetState,
        containerColor = GrandSoniqPanel,
        contentColor = GrandSoniqTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isSaving
                ) {
                    Text(
                        text = "Hủy",
                        color = if (isSaving) GrandSoniqTextMuted else GrandSoniqTextPrimary,
                        fontSize = 15.sp
                    )
                }
                Text(
                    text = "Tên và thông tin chi tiết",
                    color = GrandSoniqTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = { onSave(name, description, isPublic, selectedCoverUri) },
                    enabled = canSave
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = GrandSoniqAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = "Lưu",
                            color = if (canSave) GrandSoniqAccent else GrandSoniqTextMuted,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0x28FF6B6B),
                    border = BorderStroke(1.dp, Color(0x66FF6B6B)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Text(
                        text = errorMessage,
                        color = Color(0xFFFF8F8F),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(GrandSoniqElevated)
                            .border(
                                width = 1.dp,
                                color = if (selectedCoverUri != null) GrandSoniqAccent else GrandSoniqDivider,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable(enabled = !isSaving, onClick = openPhotoPicker),
                        contentAlignment = Alignment.Center
                    ) {
                        if (previewCover.isNotBlank()) {
                            GrandSoniqArtwork(
                                url = previewCover,
                                modifier = Modifier.fillMaxSize(),
                                shape = RoundedCornerShape(12.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = "Chọn ảnh bìa",
                                tint = GrandSoniqTextMuted,
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        if (isSaving) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.56f)),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = GrandSoniqAccent,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PhotoCamera,
                                    contentDescription = "Đổi ảnh bìa playlist",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    if (selectedCoverUri != null && !isSaving) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Đổi ảnh",
                                color = GrandSoniqAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable(onClick = openPhotoPicker)
                            )
                            Text(text = "·", color = GrandSoniqTextMuted, fontSize = 11.sp)
                            Text(
                                text = "Hoàn tác",
                                color = GrandSoniqTextMuted,
                                fontSize = 11.sp,
                                modifier = Modifier.clickable { selectedCoverUri = null }
                            )
                        }
                    } else {
                        Text(
                            text = if (isSaving && selectedCoverUri != null) "Đang tải ảnh..." else "Chạm để đổi ảnh",
                            color = GrandSoniqTextMuted,
                            fontSize = 11.sp
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        enabled = !isSaving,
                        placeholder = { Text("Tên danh sách phát", color = GrandSoniqTextMuted) },
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        enabled = !isSaving,
                        placeholder = { Text("Thêm phần mô tả", color = GrandSoniqTextMuted) },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(8.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            HorizontalDivider(color = GrandSoniqDivider)

            SheetActionRow(
                icon = if (isPublic) Icons.Outlined.Lock else Icons.Outlined.Public,
                label = if (isPublic) "Đặt thành riêng tư" else "Đặt thành công khai",
                onClick = { if (!isSaving) isPublic = !isPublic }
            )

            if (canDelete) {
                SheetActionRow(
                    icon = Icons.Outlined.Delete,
                    label = "Xóa danh sách phát",
                    onClick = { if (!isSaving) onRequestDelete() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistMenuBottomSheet(
    state: PlaylistDetailUiState,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onEditDetails: () -> Unit,
    onDelete: () -> Unit,
    onInvite: () -> Unit,
    onOpenMembers: () -> Unit,
    onAddSongs: () -> Unit,
    onToggleReorder: () -> Unit,
    onToggleSave: () -> Unit,
    onTogglePublic: () -> Unit
) {
    val playlist = state.playlist
    val coverUrl = playlist.coverUrl.ifBlank {
        state.songs.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl.orEmpty()
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GrandSoniqPanel,
        contentColor = GrandSoniqTextPrimary
    ) {
        Column(modifier = Modifier.padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GrandSoniqArtwork(
                    url = coverUrl,
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(8.dp),
                    fallbackIcon = Icons.AutoMirrored.Rounded.QueueMusic
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playlist.name,
                        color = GrandSoniqTextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append("của ${playlist.ownerName.ifBlank { "GrandSoniq" }}")
                            append(" · ")
                            append(if (playlist.isPublic) "Danh sách phát công khai" else "Danh sách phát riêng tư")
                        },
                        color = GrandSoniqTextMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(
                color = GrandSoniqDivider,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            if (state.canShare || state.canEditMetadata) {
                SheetActionRow(
                    icon = Icons.Outlined.Share,
                    label = if (state.canShare) "Chia sẻ" else "Chia sẻ (cần bật Công khai)",
                    onClick = onShare
                )
            }
            if (state.canEditMetadata) {
                SheetActionRow(
                    icon = Icons.Outlined.Edit,
                    label = "Tên và thông tin chi tiết",
                    onClick = onEditDetails
                )
            }
            if (state.canDelete) {
                SheetActionRow(
                    icon = Icons.Outlined.Delete,
                    label = "Xóa danh sách phát",
                    onClick = onDelete
                )
            }
            if (state.canManageMembers) {
                SheetActionRow(
                    icon = Icons.Outlined.PersonAdd,
                    label = "Mời cộng sự",
                    onClick = onInvite
                )
            }
            if (state.members.isNotEmpty()) {
                SheetActionRow(
                    icon = Icons.Outlined.Group,
                    label = "Thành viên & vai trò (${state.members.size})",
                    onClick = onOpenMembers
                )
            }
            if (state.canEdit) {
                SheetActionRow(
                    icon = Icons.Filled.Add,
                    label = "Thêm bài hát",
                    onClick = onAddSongs
                )
                if (state.songs.size > 1) {
                    SheetActionRow(
                        icon = if (state.isReorderingSongs) Icons.Filled.Check else Icons.Outlined.SwapVert,
                        label = if (state.isReorderingSongs) "Hoàn tất sắp xếp" else "Sắp xếp bài hát",
                        onClick = onToggleReorder
                    )
                }
            }
            if (!state.isOwner) {
                SheetActionRow(
                    icon = if (state.isSaved) Icons.Filled.BookmarkAdded else Icons.Outlined.BookmarkAdd,
                    label = if (state.isSaved) "Xóa khỏi thư viện" else "Thêm vào thư viện",
                    onClick = onToggleSave
                )
            }
            if (state.canEditMetadata) {
                SheetActionRow(
                    icon = if (playlist.isPublic) Icons.Outlined.Lock else Icons.Outlined.Public,
                    label = if (playlist.isPublic) "Đặt thành riêng tư" else "Đặt thành công khai",
                    onClick = onTogglePublic
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistShareBottomSheet(
    state: PlaylistDetailUiState,
    onDismiss: () -> Unit,
    onToggleCollaborative: (Boolean) -> Unit,
    onCopyLink: (String) -> Unit,
    onShareSms: (String) -> Unit,
    onShareSystem: (String) -> Unit
) {
    val playlist = state.playlist
    val coverUrl = playlist.coverUrl.ifBlank {
        state.songs.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl.orEmpty()
    }
    val shareUrl = remember(playlist.id, playlist.isCollaborative) {
        GrandSoniqShareLinks.playlistUrl(
            playlistId = playlist.id,
            isCollabInvite = playlist.isCollaborative
        )
    }
    val shareText = remember(playlist.id, playlist.name, playlist.ownerName, playlist.isCollaborative) {
        GrandSoniqShareLinks.playlistShareText(
            playlistName = playlist.name,
            playlistId = playlist.id,
            ownerName = playlist.ownerName,
            isCollabInvite = playlist.isCollaborative
        )
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GrandSoniqPanel,
        contentColor = GrandSoniqTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Thẻ xem trước chia sẻ giống mẫu ảnh 3
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF424744), Color(0xFF212422))
                        )
                    )
                    .border(1.dp, GrandSoniqDivider, RoundedCornerShape(18.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GrandSoniqArtwork(
                    url = coverUrl,
                    modifier = Modifier.size(92.dp),
                    shape = RoundedCornerShape(10.dp),
                    fallbackIcon = Icons.Rounded.MusicNote,
                    iconSizeFraction = 0.45f
                )
                Text(
                    text = playlist.name,
                    color = GrandSoniqTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GrandSoniqArtwork(
                        url = state.ownerAvatarUrl,
                        modifier = Modifier.size(20.dp),
                        shape = CircleShape,
                        fallbackIcon = Icons.Rounded.Person,
                        iconSizeFraction = 0.6f
                    )
                    Text(
                        text = "Danh sách phát của ${playlist.ownerName.ifBlank { "GrandSoniq" }}",
                        color = GrandSoniqTextMuted,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = shareUrl,
                        color = GrandSoniqAccent,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "GrandSoniq",
                        color = GrandSoniqTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (state.canEditMetadata || playlist.isCollaborative) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Mời dưới dạng cộng sự",
                            color = GrandSoniqTextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Người cộng tác sẽ có thể thêm bài hát",
                            color = GrandSoniqTextMuted,
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = playlist.isCollaborative,
                        enabled = state.canEditMetadata,
                        onCheckedChange = onToggleCollaborative,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = GrandSoniqOnAccent,
                            checkedTrackColor = GrandSoniqAccent,
                            uncheckedTrackColor = GrandSoniqElevated
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Top
            ) {
                ShareCircleOption(
                    icon = Icons.Outlined.Link,
                    label = "Sao chép\nliên kết",
                    onClick = { onCopyLink(shareUrl) }
                )
                ShareCircleOption(
                    icon = Icons.Outlined.Sms,
                    label = "SMS",
                    onClick = { onShareSms(shareText) }
                )
                ShareCircleOption(
                    icon = Icons.Outlined.Share,
                    label = "Chia sẻ\nliên kết",
                    onClick = { onShareSystem(shareText) }
                )
            }
        }
    }
}

@Composable
private fun ShareCircleOption(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(GrandSoniqElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = GrandSoniqTextPrimary,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = label,
            color = GrandSoniqTextPrimary,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            lineHeight = 15.sp
        )
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    tint: Color = GrandSoniqTextPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Text(text = label, color = tint, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun PlaylistRoleBadge(role: PlaylistRole) {
    val bgColor = when (role) {
        PlaylistRole.OWNER -> GrandSoniqAccent.copy(alpha = 0.18f)
        PlaylistRole.EDITOR -> Color(0xFF4FC3F7).copy(alpha = 0.18f)
        PlaylistRole.VIEWER -> GrandSoniqElevated
        PlaylistRole.NONE -> GrandSoniqElevated
    }
    val textColor = when (role) {
        PlaylistRole.OWNER -> GrandSoniqAccent
        PlaylistRole.EDITOR -> Color(0xFF81D4FA)
        PlaylistRole.VIEWER -> GrandSoniqTextMuted
        PlaylistRole.NONE -> GrandSoniqTextMuted
    }
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, textColor.copy(alpha = 0.35f))
    ) {
        Text(
            text = "Vai trò của bạn: ${role.displayNameVi}",
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ReorderableSongRow(
    song: Song,
    index: Int,
    isDragging: Boolean,
    modifier: Modifier = Modifier,
    onDragHandleModifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isDragging) GrandSoniqElevated
                else GrandSoniqElevated.copy(alpha = 0.65f)
            )
            .then(
                if (isDragging) {
                    Modifier.border(1.dp, GrandSoniqAccent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.DragHandle,
            contentDescription = "Kéo để đổi thứ tự",
            tint = if (isDragging) GrandSoniqAccent else GrandSoniqTextMuted,
            modifier = Modifier
                .size(26.dp)
                .then(onDragHandleModifier)
        )
        Text(
            text = "${index + 1}",
            color = if (isDragging) GrandSoniqAccent else GrandSoniqTextMuted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(22.dp),
            textAlign = TextAlign.Center
        )
        GrandSoniqArtwork(
            url = song.coverUrl,
            modifier = Modifier.size(44.dp),
            shape = RoundedCornerShape(6.dp),
            fallbackIcon = Icons.Rounded.MusicNote
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = if (isDragging) GrandSoniqAccent else GrandSoniqTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artistName,
                color = GrandSoniqTextMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CollaborativeMembersSheet(
    members: List<PlaylistMember>,
    currentUserUid: String,
    currentUserRole: PlaylistRole,
    canManageMembers: Boolean,
    version: Long,
    onDismiss: () -> Unit,
    onInviteClick: () -> Unit,
    onChangeRole: (String, PlaylistRole) -> Unit,
    onRemoveMember: (String) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = GrandSoniqPanel,
        contentColor = GrandSoniqTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Thành viên cộng tác (${members.size})",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = GrandSoniqTextPrimary
                    )
                    Text(
                        text = "Đồng bộ thời gian thực · Phiên bản v${version.coerceAtLeast(1L)}",
                        fontSize = 12.sp,
                        color = GrandSoniqTextMuted
                    )
                }
                if (canManageMembers) {
                    Button(
                        onClick = onInviteClick,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GrandSoniqAccent,
                            contentColor = GrandSoniqOnAccent
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Outlined.PersonAdd, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Mời", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }

            if (currentUserRole == PlaylistRole.VIEWER) {
                Text(
                    text = "Bạn đang ở quyền Chỉ xem (Viewer): có thể xem thành viên, danh sách bài hát và nghe nhạc.",
                    color = GrandSoniqTextMuted,
                    fontSize = 12.sp
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(members, key = { it.uid }) { member ->
                    var roleMenuExpanded by remember(member.uid) { mutableStateOf(false) }
                    val isSelf = member.uid == currentUserUid
                    val canModifyThisMember = canManageMembers && member.role != PlaylistRole.OWNER && !isSelf
                    val roleColor = when (member.role) {
                        PlaylistRole.OWNER -> GrandSoniqAccent
                        PlaylistRole.EDITOR -> Color(0xFF81D4FA)
                        PlaylistRole.VIEWER -> GrandSoniqTextMuted
                        PlaylistRole.NONE -> GrandSoniqTextMuted
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(GrandSoniqElevated)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GrandSoniqArtwork(
                            url = member.avatarUrl,
                            modifier = Modifier.size(40.dp),
                            shape = CircleShape,
                            fallbackIcon = Icons.Rounded.Person,
                            iconSizeFraction = 0.56f
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = member.displayName + if (isSelf) " (Bạn)" else "",
                                color = GrandSoniqTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (member.email.isNotBlank()) {
                                Text(
                                    text = member.email,
                                    color = GrandSoniqTextMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Box {
                            Surface(
                                color = roleColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, roleColor.copy(alpha = 0.4f)),
                                modifier = Modifier.clickable(enabled = canModifyThisMember) {
                                    roleMenuExpanded = true
                                }
                            ) {
                                Text(
                                    text = if (canModifyThisMember) {
                                        "${member.role.displayNameVi} ▾"
                                    } else {
                                        member.role.displayNameVi
                                    },
                                    color = roleColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }

                            if (canModifyThisMember) {
                                DropdownMenu(
                                    expanded = roleMenuExpanded,
                                    onDismissRequest = { roleMenuExpanded = false },
                                    containerColor = GrandSoniqPanel
                                ) {
                                    PlaylistRole.assignableRoles.forEach { assignable ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = assignable.displayNameVi,
                                                    color = if (assignable == member.role) GrandSoniqAccent else GrandSoniqTextPrimary
                                                )
                                            },
                                            onClick = {
                                                roleMenuExpanded = false
                                                if (assignable != member.role) {
                                                    onChangeRole(member.uid, assignable)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (canModifyThisMember) {
                            IconButton(
                                onClick = { onRemoveMember(member.uid) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = "Xóa thành viên",
                                    tint = Color(0xFFFF7A7A),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, heightDp = 820)
@Composable
private fun PlaylistDetailScreenPreview() {
    val sampleSongs = listOf(
        Song(id = "s1", title = "Sau cơn mưa", artistName = "An Nhiên", duration = 225_000L),
        Song(id = "s2", title = "Đèn phố", artistName = "Hải Nam", duration = 215_000L),
        Song(id = "s3", title = "Một ngày nhẹ tênh", artistName = "Mây Xanh", duration = 240_000L),
        Song(id = "s4", title = "Chạm mùa hè", artistName = "Vệt Nắng", duration = 198_000L),
        Song(id = "s5", title = "Đi qua tháng mười", artistName = "An Nhiên", duration = 230_000L)
    )
    val state = PlaylistDetailUiState(
        isLoading = false,
        playlist = Playlist(
            id = "pl_1",
            name = "Đường về nhà",
            ownerName = "Minh Anh",
            songIds = sampleSongs.map { it.id },
            isCollaborative = true
        ),
        songs = sampleSongs,
        downloadedSongIds = setOf("s1", "s3"),
        isSaved = true,
        isOwner = true,
        canEdit = true
    )
    val playback = PlaybackUiSnapshot(
        currentSong = sampleSongs.first(),
        queue = sampleSongs,
        currentIndex = 0,
        isPlaying = true,
        progress = 0.32f
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(GrandSoniqBackground)
        ) {
            PlaylistDetailContent(
                state = state,
                playbackSnapshot = playback,
                onBack = {},
                onRetry = {},
                onOpenInvite = {},
                onToggleSave = {},
                onToggleDownload = {},
                onShare = {},
                onToggleShuffle = {},
                onPlayAll = {},
                onOpenAddSongs = {},
                onOpenEdit = {},
                onDeletePlaylist = {},
                onSongClick = {},
                onSongMoreClick = {},
                modifier = Modifier.weight(1f)
            )
            MiniPlayerBar(
                song = sampleSongs.first(),
                isPlaying = true,
                progress = 0.32f,
                onTogglePlayPause = {},
                onNext = {},
                onClick = {}
            )
            GrandSoniqBottomNavBar(
                selectedTab = MainNavTab.LIBRARY,
                onTabSelected = {}
            )
        }
    }
}
