package ntu.ntth.grandsoniq.feature.offline.ui

import androidx.annotation.StringRes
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.File
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.auth.OfflinePlaybackNotice
import ntu.ntth.grandsoniq.core.auth.OfflinePlaybackResult
import ntu.ntth.grandsoniq.core.auth.offlinePlaybackNotice
import ntu.ntth.grandsoniq.core.model.DownloadedSong
import ntu.ntth.grandsoniq.core.ui.BrowseEmptyState
import ntu.ntth.grandsoniq.core.ui.BrowseSectionHeader
import ntu.ntth.grandsoniq.core.ui.BrowseSwitchIndicator
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.GrandSoniqConfirmDialog
import ntu.ntth.grandsoniq.core.ui.GrandSoniqSnackbarHost
import ntu.ntth.grandsoniq.core.ui.PlayingWaveBadge
import ntu.ntth.grandsoniq.core.ui.SongPlaybackAvailability
import ntu.ntth.grandsoniq.core.ui.SongPlaybackStatusIcon
import ntu.ntth.grandsoniq.core.ui.browseBackdrop
import ntu.ntth.grandsoniq.core.ui.browseSurface
import ntu.ntth.grandsoniq.core.ui.resolveSongPlaybackAvailability
import ntu.ntth.grandsoniq.core.ui.showFeedback
import ntu.ntth.grandsoniq.feature.offline.data.StorageManager
import ntu.ntth.grandsoniq.feature.offline.viewmodel.OfflineUiEvent
import ntu.ntth.grandsoniq.feature.offline.viewmodel.OfflineUiState
import ntu.ntth.grandsoniq.feature.offline.viewmodel.OfflineViewModel
import ntu.ntth.grandsoniq.ui.theme.BrowseDesign
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons

/**
 * Route kết nối [OfflineViewModel] với [OfflineScreen] theo chuẩn UDF.
 */
@Composable
fun OfflineRoute(
    onBack: () -> Unit,
    onOpenPremiumManagement: () -> Unit = {},
    viewModel: OfflineViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is OfflineUiEvent.ShowMessage -> snackbarHostState.showFeedback(event.message)
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        OfflineScreen(
            state = state,
            onBack = onBack,
            onToggleWifiOnly = viewModel::toggleWifiOnly,
            onOpenQualityDialog = { viewModel.setQualityDialogVisible(true) },
            onDismissQualityDialog = { viewModel.setQualityDialogVisible(false) },
            onSelectQuality = viewModel::selectAudioQuality,
            onOpenClearAllDialog = { viewModel.setClearAllDialogVisible(true) },
            onDismissClearAllDialog = { viewModel.setClearAllDialogVisible(false) },
            onConfirmClearAll = viewModel::clearAllDownloads,
            onPlaySong = viewModel::playDownloadedSong,
            onDeleteSong = viewModel::deleteDownloadedSong,
            onOpenPremiumManagement = onOpenPremiumManagement
        )

        GrandSoniqSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        )
    }
}

/**
 * Giao diện Quản lý tải xuống & nghe nhạc Offline thuần UI (stateless).
 */
@Composable
fun OfflineScreen(
    state: OfflineUiState,
    onBack: () -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onOpenQualityDialog: () -> Unit,
    onDismissQualityDialog: () -> Unit,
    onSelectQuality: (AudioQuality) -> Unit,
    onOpenClearAllDialog: () -> Unit,
    onDismissClearAllDialog: () -> Unit,
    onConfirmClearAll: () -> Unit,
    onPlaySong: (DownloadedSong) -> Unit,
    onDeleteSong: (DownloadedSong) -> Unit,
    onOpenPremiumManagement: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showLockedSongDialog by remember { mutableStateOf(false) }
    val access = state.offlinePlaybackAccess
    val accessNotice = access?.let(::offlinePlaybackNotice)
    val shouldShowAccessHint = accessNotice != null &&
        (!state.isOnline || access.result == OfflinePlaybackResult.PremiumExpired)
    Column(
        modifier = modifier
            .fillMaxSize()
            .browseBackdrop()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = GrandSoniqIcons.Back,
                    contentDescription = stringResource(R.string.common_back),
                    tint = GrandSoniqTextPrimary
                )
            }
            Text(
                text = stringResource(R.string.offline_screen_title),
                color = Color.White,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (state.downloadedSongs.isNotEmpty()) {
                TextButton(onClick = onOpenClearAllDialog) {
                    Text(
                        text = stringResource(R.string.offline_clear_all),
                        color = GrandSoniqAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (shouldShowAccessHint) {
                item {
                    OfflinePlaybackBanner(
                        message = stringResource(
                            if (state.isOnline && access?.result == OfflinePlaybackResult.PremiumExpired) {
                                R.string.offline_expired_streaming_hint
                            } else {
                                accessNotice.stringResourceId()
                            }
                        ),
                        showRenew = state.isOnline && accessNotice == OfflinePlaybackNotice.PREMIUM_EXPIRED,
                        onRenew = onOpenPremiumManagement
                    )
                }
            }

            item {
                StorageSummaryCard(
                    usedBytes = state.usedBytes,
                    freeDeviceBytes = state.freeDeviceBytes
                )
            }

            item {
                Column(
                    Modifier.fillMaxWidth().browseSurface(RoundedCornerShape(16.dp)).padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .heightIn(min = 44.dp)
                            .toggleable(
                                value = state.wifiOnlyDownload,
                                role = Role.Switch,
                                onValueChange = onToggleWifiOnly
                            )
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.offline_wifi_only_title),
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = stringResource(R.string.offline_wifi_only_subtitle),
                                color = BrowseDesign.Muted,
                                fontSize = 13.sp
                            )
                        }
                        BrowseSwitchIndicator(state.wifiOnlyDownload)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenQualityDialog)
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.offline_quality_title),
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${stringResource(state.audioQuality.labelRes)} · ${stringResource(state.audioQuality.descriptionRes)}",
                                color = BrowseDesign.Muted,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = GrandSoniqIcons.ChevronRight,
                            contentDescription = null,
                            tint = BrowseDesign.Muted
                        )
                    }
                }
            }

            if (!state.isOnline || (state.wifiOnlyDownload && !state.isWifiConnected)) {
                item {
                    NetworkConstraintBanner(
                        isOnline = state.isOnline,
                        isWifiOnly = state.wifiOnlyDownload
                    )
                }
            }

            if (state.downloadingSongIds.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.offline_downloading_section, state.downloadingSongIds.size),
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(state.downloadingSongIds.toList(), key = { "dl_$it" }) { songId ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .browseSurface(RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = GrandSoniqAccent,
                            strokeWidth = 2.5.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.offline_downloading_song, songId),
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.offline_downloading_saving),
                                color = BrowseDesign.Muted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            item {
                BrowseSectionHeader(
                    stringResource(R.string.offline_downloaded_section, state.downloadedSongs.size),
                    Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp)
                )
            }

            if (state.downloadedSongs.isEmpty()) {
                item {
                    EmptyDownloadsCard()
                }
            } else {
                items(state.downloadedSongs, key = { it.songId }) { song ->
                    val isLocked = resolveSongPlaybackAvailability(
                        isOnline = state.isOnline,
                        isDownloaded = true,
                        offlineResult = access?.result
                    ) == SongPlaybackAvailability.PERMISSION_LOCKED
                    DownloadedSongRow(
                        song = song,
                        isPlaying = song.songId == state.currentPlayingSongId,
                        isPlaybackActive = song.songId == state.currentPlayingSongId && state.isPlaybackActive,
                        isLocked = isLocked,
                        onPlay = { if (isLocked) showLockedSongDialog = true else onPlaySong(song) },
                        onDelete = { onDeleteSong(song) }
                    )
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showLockedSongDialog) {
        val notice = accessNotice ?: OfflinePlaybackNotice.REAUTHENTICATE
        AlertDialog(
            onDismissRequest = { showLockedSongDialog = false },
            containerColor = BrowseDesign.Surface1,
            titleContentColor = GrandSoniqTextPrimary,
            textContentColor = BrowseDesign.Muted,
            title = { Text(stringResource(R.string.offline_locked_dialog_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(notice.stringResourceId())) },
            confirmButton = {
                TextButton(onClick = {
                    showLockedSongDialog = false
                    if (notice == OfflinePlaybackNotice.PREMIUM_EXPIRED) onOpenPremiumManagement()
                }) {
                    Text(
                        text = stringResource(
                            if (notice == OfflinePlaybackNotice.PREMIUM_EXPIRED) R.string.offline_renew_premium
                            else R.string.common_close
                        ),
                        color = GrandSoniqAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }

    if (state.showQualityDialog) {
        AlertDialog(
            onDismissRequest = onDismissQualityDialog,
            containerColor = BrowseDesign.Surface1,
            titleContentColor = GrandSoniqTextPrimary,
            title = {
                Text(
                    stringResource(R.string.offline_quality_dialog_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AudioQuality.entries.forEach { quality ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectQuality(quality) }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RadioButton(
                                selected = quality == state.audioQuality,
                                onClick = { onSelectQuality(quality) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = GrandSoniqAccent,
                                    unselectedColor = BrowseDesign.Muted
                                )
                            )
                            Column {
                                Text(
                                    text = stringResource(quality.labelRes),
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(quality.descriptionRes),
                                    color = BrowseDesign.Muted,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissQualityDialog) {
                    Text(
                        stringResource(R.string.common_close),
                        color = GrandSoniqAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }

    if (state.showClearAllDialog) {
        GrandSoniqConfirmDialog(
            title = stringResource(R.string.offline_clear_all_dialog_title),
            message = stringResource(
                R.string.offline_clear_all_dialog_message,
                state.downloadedSongs.size,
                StorageManager.formatSize(state.usedBytes)
            ),
            confirmText = stringResource(R.string.offline_clear_all),
            isDestructive = true,
            onConfirm = onConfirmClearAll,
            onDismiss = onDismissClearAllDialog
        )
    }
}

@Composable
private fun StorageSummaryCard(
    usedBytes: Long,
    freeDeviceBytes: Long
) {
    val usableTotal = (usedBytes + freeDeviceBytes).coerceAtLeast(1L)
    val ratio = (usedBytes.toFloat() / usableTotal.toFloat()).coerceIn(0f, 1f)
    val usedText = StorageManager.formatSize(usedBytes)
    val freeText = StorageManager.formatSize(freeDeviceBytes)
    val capacityText = StorageManager.formatSize(usedBytes + freeDeviceBytes)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .browseSurface(RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.offline_storage_title),
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "$usedText / $capacityText",
                color = BrowseDesign.Muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }

        LinearProgressIndicator(
            progress = { if (usedBytes > 0L) maxOf(ratio, 0.03f) else 0f },
            color = GrandSoniqAccent,
            trackColor = BrowseDesign.Surface2,
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
        )

        Text(
            text = stringResource(R.string.offline_storage_summary, usedText, freeText),
            color = BrowseDesign.Muted,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
    }
}

@Composable
private fun NetworkConstraintBanner(
    isOnline: Boolean,
    isWifiOnly: Boolean
) {
    val message = if (!isOnline) {
        stringResource(R.string.offline_banner_offline)
    } else if (isWifiOnly) {
        stringResource(R.string.offline_banner_wifi_waiting)
    } else {
        return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .browseSurface(RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = GrandSoniqIcons.CloudOff,
            contentDescription = null,
            tint = GrandSoniqAccent,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = message,
            color = BrowseDesign.Muted,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun DownloadedSongRow(
    song: DownloadedSong,
    isPlaying: Boolean,
    isPlaybackActive: Boolean,
    isLocked: Boolean,
    onPlay: () -> Unit,
    onDelete: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val coverUri = remember(song.localCoverPath) {
        val raw = song.localCoverPath.trim()
        when {
            raw.isEmpty() -> ""
            raw.contains("://") -> raw
            else -> File(raw).toURI().toString()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .browseSurface(RoundedCornerShape(12.dp))
            .clickable(onClick = onPlay)
            .padding(vertical = 8.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GrandSoniqArtwork(
            url = coverUri,
            modifier = Modifier.size(52.dp),
            shape = RoundedCornerShape(10.dp),
            fallbackIcon = GrandSoniqIcons.MusicNote
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = song.title,
                color = if (isPlaying) GrandSoniqAccent else Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${song.artistName.ifBlank { stringResource(R.string.common_artist) }} · ${StorageManager.formatSize(song.fileSizeBytes)}",
                color = BrowseDesign.Muted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isPlaying) {
            val waveDesc = stringResource(
                if (isPlaybackActive) R.string.common_playing else R.string.common_paused
            )
            PlayingWaveBadge(
                isPlaying = isPlaybackActive,
                color = GrandSoniqAccent,
                badgeSize = 28.dp,
                waveSize = 15.dp,
                modifier = Modifier.semantics { contentDescription = waveDesc }
            )
        }

        Box {
            IconButton(onClick = { showMenu = true }, modifier = Modifier.size(44.dp)) {
                Icon(
                    GrandSoniqIcons.MoreVert, stringResource(R.string.common_more_options),
                    tint = BrowseDesign.Muted, modifier = Modifier.size(24.dp)
                )
            }
            DropdownMenu(
                expanded = showMenu, onDismissRequest = { showMenu = false },
                containerColor = BrowseDesign.Surface1
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.offline_delete_downloaded_desc), color = Color.White) },
                    leadingIcon = { Icon(GrandSoniqIcons.Delete, null, tint = BrowseDesign.Muted) },
                    onClick = {
                        showMenu = false
                        onDelete()
                    }
                )
            }
        }
        SongPlaybackStatusIcon(
            if (isLocked) SongPlaybackAvailability.PERMISSION_LOCKED else SongPlaybackAvailability.AVAILABLE,
            Modifier.size(20.dp)
        )
    }
}

@Composable
private fun OfflinePlaybackBanner(message: String, showRenew: Boolean, onRenew: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .browseSurface(RoundedCornerShape(12.dp))
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = message,
            color = BrowseDesign.Muted,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            modifier = Modifier.weight(1f)
        )
        if (showRenew) {
            TextButton(onClick = onRenew) {
                Text(stringResource(R.string.offline_renew_premium), color = GrandSoniqAccent, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@StringRes
private fun OfflinePlaybackNotice.stringResourceId(): Int = when (this) {
    OfflinePlaybackNotice.NOT_SIGNED_IN -> R.string.offline_notice_not_signed_in
    OfflinePlaybackNotice.REAUTHENTICATE -> R.string.offline_notice_reauthenticate
    OfflinePlaybackNotice.PREMIUM_MAY_HAVE_EXPIRED -> R.string.offline_notice_premium_may_expire
    OfflinePlaybackNotice.PREMIUM_EXPIRED -> R.string.offline_notice_premium_expired
    OfflinePlaybackNotice.NETWORK_REQUIRED -> R.string.song_needs_network
    OfflinePlaybackNotice.STREAM_UNAVAILABLE -> R.string.offline_notice_stream_unavailable
}

@Composable
private fun EmptyDownloadsCard() {
    BrowseEmptyState(
        message = stringResource(R.string.offline_empty_downloads_desc),
        icon = GrandSoniqIcons.CloudDownload,
        title = stringResource(R.string.offline_empty_downloads_title)
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF0E0D14, widthDp = 390, heightDp = 820, locale = "vi")
@Composable
private fun OfflineScreenPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        OfflineScreen(
            state = OfflineUiState(
                downloadedSongs = listOf(
                    DownloadedSong(
                        songId = "s1",
                        title = "Sau cơn mưa",
                        artistName = "An Nhiên",
                        fileSizeBytes = 10_700_000L
                    ),
                    DownloadedSong(
                        songId = "s2",
                        title = "Đèn phố",
                        artistName = "Hải Nam",
                        fileSizeBytes = 9_800_000L
                    )
                ),
                usedBytes = 20_500_000L,
                freeDeviceBytes = 44_200_000_000L,
                currentPlayingSongId = "s1"
            ),
            onBack = {},
            onToggleWifiOnly = {},
            onOpenQualityDialog = {},
            onDismissQualityDialog = {},
            onSelectQuality = {},
            onOpenClearAllDialog = {},
            onDismissClearAllDialog = {},
            onConfirmClearAll = {},
            onPlaySong = {},
            onDeleteSong = {}
        )
    }
}
