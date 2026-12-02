package ntu.ntth.grandsoniq.feature.offline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SnackbarHost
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.model.DownloadedSong
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.feature.offline.data.StorageManager
import ntu.ntth.grandsoniq.feature.offline.viewmodel.OfflineUiEvent
import ntu.ntth.grandsoniq.feature.offline.viewmodel.OfflineUiState
import ntu.ntth.grandsoniq.feature.offline.viewmodel.OfflineViewModel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqElevated
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import java.io.File

/**
 * Route kết nối [OfflineViewModel] với [OfflineScreen] theo chuẩn UDF.
 */
@Composable
fun OfflineRoute(
    onBack: () -> Unit,
    viewModel: OfflineViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is OfflineUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GrandSoniqBackground)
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
            onDeleteSong = viewModel::deleteDownloadedSong
        )

        SnackbarHost(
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
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(GrandSoniqBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Quay lại",
                    tint = GrandSoniqTextPrimary
                )
            }
            Text(
                text = "Quản lý tải xuống",
                color = GrandSoniqTextPrimary,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (state.downloadedSongs.isNotEmpty()) {
                TextButton(onClick = onOpenClearAllDialog) {
                    Text(
                        text = "Xóa hết",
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
            item {
                StorageSummaryCard(
                    usedBytes = state.usedBytes,
                    freeDeviceBytes = state.freeDeviceBytes
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleWifiOnly(!state.wifiOnlyDownload) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Chỉ tải qua Wi-Fi",
                                color = GrandSoniqTextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Tiết kiệm dữ liệu di động",
                                color = GrandSoniqTextMuted,
                                fontSize = 13.sp
                            )
                        }
                        Switch(
                            checked = state.wifiOnlyDownload,
                            onCheckedChange = onToggleWifiOnly,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = GrandSoniqOnAccent,
                                checkedTrackColor = GrandSoniqAccent,
                                uncheckedThumbColor = GrandSoniqTextMuted,
                                uncheckedTrackColor = GrandSoniqElevated,
                                uncheckedBorderColor = Color.Transparent
                            )
                        )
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
                                text = "Chất lượng tải",
                                color = GrandSoniqTextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${state.audioQuality.label} · ${state.audioQuality.description}",
                                color = GrandSoniqTextMuted,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = GrandSoniqTextMuted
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
                        text = "Đang tải (${state.downloadingSongIds.size})",
                        color = GrandSoniqTextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(state.downloadingSongIds.toList(), key = { "dl_$it" }) { songId ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(GrandSoniqPanel)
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
                                text = "Đang tải bài hát ($songId)...",
                                color = GrandSoniqTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Đang lưu tệp âm thanh vào bộ nhớ thiết bị",
                                color = GrandSoniqTextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Đã tải (${state.downloadedSongs.size})",
                    color = GrandSoniqTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (state.downloadedSongs.isEmpty()) {
                item {
                    EmptyDownloadsCard()
                }
            } else {
                items(state.downloadedSongs, key = { it.songId }) { song ->
                    DownloadedSongRow(
                        song = song,
                        isPlaying = song.songId == state.currentPlayingSongId,
                        onPlay = { onPlaySong(song) },
                        onDelete = { onDeleteSong(song) }
                    )
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (state.showQualityDialog) {
        AlertDialog(
            onDismissRequest = onDismissQualityDialog,
            containerColor = GrandSoniqPanel,
            titleContentColor = GrandSoniqTextPrimary,
            title = { Text("Chất lượng tải xuống", fontWeight = FontWeight.Bold) },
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
                                    unselectedColor = GrandSoniqTextMuted
                                )
                            )
                            Column {
                                Text(
                                    text = quality.label,
                                    color = GrandSoniqTextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = quality.description,
                                    color = GrandSoniqTextMuted,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissQualityDialog) {
                    Text("Đóng", color = GrandSoniqAccent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (state.showClearAllDialog) {
        AlertDialog(
            onDismissRequest = onDismissClearAllDialog,
            containerColor = GrandSoniqPanel,
            titleContentColor = GrandSoniqTextPrimary,
            textContentColor = GrandSoniqTextMuted,
            title = { Text("Xóa toàn bộ nhạc đã tải?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Toàn bộ ${state.downloadedSongs.size} bài hát đã lưu trên máy (${StorageManager.formatSize(state.usedBytes)}) sẽ bị xóa khỏi bộ nhớ."
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmClearAll) {
                    Text("Xóa hết", color = GrandSoniqAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissClearAllDialog) {
                    Text("Hủy", color = GrandSoniqTextMuted)
                }
            }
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
            .clip(RoundedCornerShape(16.dp))
            .background(GrandSoniqPanel)
            .border(1.dp, GrandSoniqDivider, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Dung lượng lưu trữ",
                color = GrandSoniqTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "$usedText / $capacityText",
                color = GrandSoniqTextMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }

        LinearProgressIndicator(
            progress = { if (usedBytes > 0L) maxOf(ratio, 0.03f) else 0f },
            color = GrandSoniqAccent,
            trackColor = GrandSoniqElevated,
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
        )

        Text(
            text = "Nhạc GrandSoniq đang dùng $usedText · Còn trống $freeText trên thiết bị",
            color = GrandSoniqTextMuted,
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
        "Thiết bị đang ngoại tuyến — bạn vẫn có thể phát các bài hát đã tải ở bên dưới."
    } else if (isWifiOnly) {
        "Đang dùng dữ liệu di động và chế độ \"Chỉ tải qua Wi-Fi\" đang bật."
    } else {
        return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(GrandSoniqPanel)
            .border(1.dp, GrandSoniqDivider, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.CloudOff,
            contentDescription = null,
            tint = GrandSoniqAccent,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = message,
            color = GrandSoniqTextMuted,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun DownloadedSongRow(
    song: DownloadedSong,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onDelete: () -> Unit
) {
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
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onPlay)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GrandSoniqArtwork(
            url = coverUri,
            modifier = Modifier.size(50.dp),
            shape = RoundedCornerShape(10.dp),
            fallbackIcon = Icons.Rounded.MusicNote
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = song.title,
                color = if (isPlaying) GrandSoniqAccent else GrandSoniqTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(GrandSoniqAccent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowDownward,
                        contentDescription = "Đã tải",
                        tint = GrandSoniqOnAccent,
                        modifier = Modifier.size(11.dp)
                    )
                }
                Text(
                    text = "${song.artistName.ifBlank { "Nghệ sĩ" }} · ${StorageManager.formatSize(song.fileSizeBytes)}",
                    color = GrandSoniqTextMuted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Xóa bài hát đã tải",
                tint = GrandSoniqTextMuted
            )
        }
    }
}

@Composable
private fun EmptyDownloadsCard() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(GrandSoniqPanel)
            .border(1.dp, GrandSoniqDivider, RoundedCornerShape(16.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Chưa có bài hát nào được tải xuống",
            color = GrandSoniqTextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "Mở menu ⋮ ở bất kỳ bài hát nào và chọn \"Tải xuống nghe offline\" để lưu vào bộ nhớ thiết bị.",
            color = GrandSoniqTextMuted,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, heightDp = 820)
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
