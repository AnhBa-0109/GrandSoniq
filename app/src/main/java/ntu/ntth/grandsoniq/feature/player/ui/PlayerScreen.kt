package ntu.ntth.grandsoniq.feature.player.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ntu.ntth.grandsoniq.core.common.DateTimeUtils
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.auth.OfflinePlaybackNotice
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.GrandSoniqSnackbarHost
import ntu.ntth.grandsoniq.core.ui.showFeedback
import ntu.ntth.grandsoniq.core.ui.PlayerSharedTransition.sharedPlayerArtist
import ntu.ntth.grandsoniq.core.ui.PlayerSharedTransition.sharedPlayerArtwork
import ntu.ntth.grandsoniq.core.ui.PlayerSharedTransition.sharedPlayerSurface
import ntu.ntth.grandsoniq.core.ui.PlayerSharedTransition.sharedPlayerTitle
import ntu.ntth.grandsoniq.feature.media.data.LyricLine
import ntu.ntth.grandsoniq.feature.player.service.RepeatMode
import ntu.ntth.grandsoniq.feature.player.viewmodel.PlayerUiEvent
import ntu.ntth.grandsoniq.feature.player.viewmodel.PlayerUiState
import ntu.ntth.grandsoniq.feature.player.viewmodel.PlayerViewModel
import ntu.ntth.grandsoniq.feature.social.ui.LyricCardCreatorSheet
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackgroundGlow
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqElevated
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PlayerRoute(
    viewModel: PlayerViewModel,
    onCollapse: () -> Unit,
    onOpenLyrics: () -> Unit,
    onNavigateArtist: (String) -> Unit,
    onNavigateAlbum: (String) -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showMenuSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSaveQueueDialog by remember { mutableStateOf(false) }
    var showAddToPlaylistDialog by remember { mutableStateOf(false) }
    var showSongInfoDialog by remember { mutableStateOf(false) }
    var showArtistsSheet by remember { mutableStateOf(false) }
    var showLyricCardSheet by remember { mutableStateOf(false) }

    var notificationPermissionRequested by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        viewModel.refreshAudioOutputDevice()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationPermissionRequested) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionRequested = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(state.currentSong?.id) {
        val song = state.currentSong ?: return@LaunchedEffect
        if (song.lyrics.isBlank()) {
            viewModel.refreshCurrentSongDetails(song.id)
        }
    }

    LaunchedEffect(showArtistsSheet, state.currentSong?.id) {
        val activeSong = state.currentSong
        if (showArtistsSheet && activeSong != null) {
            viewModel.loadArtistsForSong(activeSong)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is PlayerUiEvent.ShowMessage -> snackbarHostState.showFeedback(event.message)
                is PlayerUiEvent.ShareSong -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, event.shareText)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Chia sẻ bài hát"))
                }
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { GrandSoniqSnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        PlayerScreen(
            state = state,
            onCollapse = onCollapse,
            onOpenMenu = { showMenuSheet = true },
            onTogglePlayPause = viewModel::togglePlayPause,
            onSeekTo = viewModel::seekTo,
            onSkipNext = viewModel::skipNext,
            onSkipPrevious = viewModel::skipPrevious,
            onToggleShuffle = viewModel::toggleShuffle,
            onCycleRepeatMode = viewModel::cycleRepeatMode,
            onToggleFavorite = { viewModel.toggleFavorite(state.currentSong) },
            onOpenLyrics = onOpenLyrics,
            onOpenSleepTimer = { showSleepTimerSheet = true },
            onOpenEqualizer = { showEqualizerSheet = true },
            onOpenQueue = { showQueueSheet = true },
            onOpenOutputDevice = { viewModel.openAudioOutputPicker(context) },
            onArtistClick = onNavigateArtist,
            onOpenArtists = { showArtistsSheet = true },
            onDismissError = viewModel::clearError,
            onOpenLyricCard = { showLyricCardSheet = true },
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope,
            modifier = Modifier.padding(innerPadding)
        )
    }

    val currentSong = state.currentSong
    if (showMenuSheet && currentSong != null) {
        val isCurrentDownloaded = currentSong.id in state.downloadedSongIds
        val isCurrentDownloading = currentSong.id in state.downloadingSongIds
        SongMenuSheet(
            song = currentSong,
            isFavorite = state.isFavorite,
            isDownloaded = isCurrentDownloaded,
            isDownloading = isCurrentDownloading,
            onDismiss = { showMenuSheet = false },
            onToggleFavorite = {
                viewModel.toggleFavorite(currentSong)
                showMenuSheet = false
            },
            onAddToPlaylist = {
                showMenuSheet = false
                viewModel.loadUserPlaylists()
                showAddToPlaylistDialog = true
            },
            onPlayNext = {
                viewModel.playNextInQueue(currentSong)
                showMenuSheet = false
            },
            onAddToQueue = {
                viewModel.addToQueue(currentSong)
                showMenuSheet = false
            },
            onDownloadClick = {
                showMenuSheet = false
                if (isCurrentDownloaded) {
                    viewModel.deleteDownloadedSong(currentSong)
                } else {
                    viewModel.downloadSong(currentSong)
                }
            },
            onOpenLyrics = {
                showMenuSheet = false
                onOpenLyrics()
            },
            onOpenSleepTimer = {
                showMenuSheet = false
                showSleepTimerSheet = true
            },
            onOpenArtistById = if (currentSong.resolvedArtistIds().isNotEmpty()) {
                { artistId ->
                    showMenuSheet = false
                    onNavigateArtist(artistId)
                }
            } else {
                null
            },
            onOpenAlbum = if (currentSong.albumId.isNotBlank()) {
                {
                    showMenuSheet = false
                    onNavigateAlbum(currentSong.albumId)
                }
            } else {
                null
            },
            onShare = {
                showMenuSheet = false
                viewModel.shareSong(currentSong)
            },
            onShowSongInfo = {
                showMenuSheet = false
                showSongInfoDialog = true
            }
        )
    }

    if (showSleepTimerSheet) {
        SleepTimerSheet(
            sleepTimer = state.sleepTimer,
            currentQuality = state.audioQuality,
            currentSong = state.currentSong,
            onSelectPreset = viewModel::selectSleepTimerPreset,
            onSelectQuality = viewModel::setAudioQuality,
            onDismiss = { showSleepTimerSheet = false },
            effectiveQuality = state.effectiveQuality,
            dataSaverEnabled = state.dataSaverEnabled
        )
    }

    if (showEqualizerSheet) {
        EqualizerSheet(
            eqState = state.equalizerState,
            crossfadeSeconds = state.crossfadeSeconds,
            gaplessEnabled = state.gaplessEnabled,
            replayGainState = state.replayGainState,
            onToggleEqEnabled = viewModel::setEqualizerEnabled,
            onSelectPreset = viewModel::selectEqualizerPreset,
            onChangeBandLevel = viewModel::setEqualizerBandLevel,
            onResetFlat = viewModel::resetEqualizerFlat,
            onCrossfadeChange = viewModel::setCrossfadeSeconds,
            onToggleGapless = viewModel::setGaplessEnabled,
            onToggleReplayGain = viewModel::setReplayGainEnabled,
            onDismiss = { showEqualizerSheet = false }
        )
    }

    if (showQueueSheet) {
        QueueSheet(
            queue = state.queue,
            currentIndex = state.currentIndex,
            isPlaying = state.isPlaying,
            autoplayEnabled = state.autoplayEnabled,
            onPlayAt = { index ->
                viewModel.playQueueAt(index)
            },
            onRemoveAt = viewModel::removeFromQueue,
            onMoveAt = viewModel::moveQueueItem,
            onToggleAutoplay = viewModel::setAutoplayEnabled,
            onSaveQueueAsPlaylist = {
                showQueueSheet = false
                showSaveQueueDialog = true
            },
            onDismiss = { showQueueSheet = false }
        )
    }

    if (showSaveQueueDialog) {
        val defaultName = state.sourceTitle.takeIf { it.isNotBlank() }
            ?.let { "Hàng đợi · $it" }
            ?: "Playlist từ hàng đợi"
        SaveQueueAsPlaylistDialog(
            songCount = state.queue.size,
            defaultName = defaultName,
            onDismiss = { showSaveQueueDialog = false },
            onConfirm = { name, desc, isPublic ->
                showSaveQueueDialog = false
                viewModel.saveQueueAsPlaylist(name, desc, isPublic)
            }
        )
    }

    if (showAddToPlaylistDialog && currentSong != null) {
        AddToPlaylistDialog(
            song = currentSong,
            playlists = state.userPlaylists,
            isLoading = state.isLoadingPlaylists,
            onSelectPlaylist = { playlist ->
                viewModel.addSongToPlaylist(playlist, currentSong)
                showAddToPlaylistDialog = false
            },
            onDismiss = { showAddToPlaylistDialog = false }
        )
    }

    if (showSongInfoDialog && currentSong != null) {
        SongInfoDialog(
            song = currentSong,
            currentQuality = state.effectiveQuality,
            onDismiss = { showSongInfoDialog = false }
        )
    }

    if (showArtistsSheet && currentSong != null) {
        SongArtistsBottomSheet(
            song = currentSong,
            artists = state.songArtists,
            isLoading = state.isLoadingSongArtists,
            followingArtistIds = state.followingArtistIds,
            onSelectArtist = { artistId ->
                showArtistsSheet = false
                onNavigateArtist(artistId)
            },
            onToggleFollow = viewModel::toggleFollowArtist,
            onDismiss = { showArtistsSheet = false }
        )
    }
    if (showLyricCardSheet && currentSong != null) {
        LyricCardCreatorSheet(
            songId = currentSong.id,
            songTitle = currentSong.title,
            artistName = currentSong.artistName.ifBlank { "Nghệ sĩ" },
            allLyricLines = state.lyrics.map { it.text }.ifEmpty {
                currentSong.lyrics.lines().filter { it.isNotBlank() }
            },
            onDismiss = { showLyricCardSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun PlayerScreen(
    state: PlayerUiState,
    onCollapse: () -> Unit,
    onOpenMenu: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeatMode: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenQueue: () -> Unit,
    onArtistClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenArtists: () -> Unit = {},
    onOpenEqualizer: () -> Unit = {},
    onOpenOutputDevice: () -> Unit = {},
    onDismissError: () -> Unit = {},
    onOpenLyricCard: () -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val song = state.currentSong
    val backgroundBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                GrandSoniqBackgroundGlow,
                GrandSoniqBackground,
                GrandSoniqBackground
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .sharedPlayerSurface(sharedTransitionScope, animatedVisibilityScope)
            .background(backgroundBrush)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PlayerTopBar(
            sourceTitle = state.sourceTitle,
            hasSong = song != null,
            onCollapse = onCollapse,
            onOpenMenu = onOpenMenu
        )

        val offlineMessage = state.offlinePlaybackNotice?.let { notice ->
            stringResource(
                when (notice) {
                    OfflinePlaybackNotice.NOT_SIGNED_IN -> R.string.offline_notice_not_signed_in
                    OfflinePlaybackNotice.REAUTHENTICATE -> R.string.offline_notice_reauthenticate
                    OfflinePlaybackNotice.PREMIUM_MAY_HAVE_EXPIRED -> R.string.offline_notice_premium_may_expire
                    OfflinePlaybackNotice.PREMIUM_EXPIRED -> R.string.offline_notice_premium_expired
                    OfflinePlaybackNotice.NETWORK_REQUIRED -> R.string.song_needs_network
                    OfflinePlaybackNotice.STREAM_UNAVAILABLE -> R.string.offline_notice_stream_unavailable
                }
            )
        }
        val visibleError = state.errorMessage ?: offlineMessage
        if (!visibleError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = GrandSoniqError.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onDismissError)
            ) {
                Text(
                    text = visibleError,
                    color = GrandSoniqError,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        if (song == null) {
            EmptyPlayerContent(
                onCollapse = onCollapse,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 80.dp)
            )
            return
        }

        Spacer(modifier = Modifier.height(14.dp))

        GrandSoniqArtwork(
            url = song.coverUrl,
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .aspectRatio(1f)
                .sharedPlayerArtwork(
                    songId = song.id,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope
                ),
            shape = RoundedCornerShape(20.dp),
            fallbackIcon = Icons.Rounded.MusicNote,
            iconSizeFraction = 0.34f
        )

        Spacer(modifier = Modifier.height(22.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    color = GrandSoniqTextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.sharedPlayerTitle(
                        songId = song.id,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                val displayArtistName = song.artistName
                    .ifBlank { song.resolvedArtistNames().joinToString(", ") }
                    .ifBlank { "Nghệ sĩ" }
                val hasClickableArtists = song.resolvedArtistIds().isNotEmpty() ||
                    song.resolvedArtistNames().isNotEmpty() ||
                    song.artistName.isNotBlank()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = if (hasClickableArtists) {
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenArtists)
                            .padding(vertical = 2.dp)
                            .testTag("player_artist_line")
                    } else {
                        Modifier.testTag("player_artist_line")
                    }
                ) {
                    Text(
                        text = displayArtistName,
                        color = GrandSoniqTextMuted,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .sharedPlayerArtist(
                                songId = song.id,
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                    )
                    if (hasClickableArtists) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Xem nghệ sĩ tham gia",
                            tint = GrandSoniqTextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("player_favorite_button")
            ) {
                Icon(
                    imageVector = if (state.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (state.isFavorite) "Bỏ yêu thích" else "Yêu thích",
                    tint = if (state.isFavorite) GrandSoniqAccent else GrandSoniqTextMuted,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val effectiveDurationMs = if (state.durationMs > 0L) state.durationMs else song.duration
        var isDragging by remember(song.id) { mutableStateOf(false) }
        var dragFraction by remember(song.id) { mutableFloatStateOf(0f) }

        val playbackFraction = if (effectiveDurationMs > 0L) {
            (state.currentPositionMs.toFloat() / effectiveDurationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val sliderFraction = if (isDragging) dragFraction else playbackFraction
        val displayedPositionMs = if (isDragging) {
            (dragFraction * effectiveDurationMs).toLong()
        } else {
            state.currentPositionMs
        }

        Slider(
            value = sliderFraction,
            onValueChange = { fraction ->
                if (effectiveDurationMs > 0L) {
                    isDragging = true
                    dragFraction = fraction.coerceIn(0f, 1f)
                }
            },
            onValueChangeFinished = {
                if (effectiveDurationMs > 0L) {
                    val targetMs = (dragFraction * effectiveDurationMs)
                        .toLong()
                        .coerceIn(0L, effectiveDurationMs)
                    onSeekTo(targetMs)
                }
                isDragging = false
            },
            enabled = effectiveDurationMs > 0L,
            colors = SliderDefaults.colors(
                thumbColor = GrandSoniqAccent,
                activeTrackColor = GrandSoniqAccent,
                inactiveTrackColor = GrandSoniqDivider
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("player_seek_slider"),
            thumb = {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(
                            if (effectiveDurationMs > 0L) GrandSoniqAccent else GrandSoniqTextMuted,
                            CircleShape
                        )
                )
            },
            track = { sliderState ->
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                ) {
                    val y = size.height / 2

                    drawLine(
                        color = GrandSoniqDivider,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = size.height,
                        cap = StrokeCap.Round
                    )

                    drawLine(
                        color = GrandSoniqAccent,
                        start = Offset(0f, y),
                        end = Offset(size.width * sliderState.value.coerceIn(0f, 1f), y),
                        strokeWidth = size.height,
                        cap = StrokeCap.Round
                    )
                }
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = DateTimeUtils.formatTrackDuration(displayedPositionMs),
                color = GrandSoniqTextMuted,
                fontSize = 12.sp
            )
            Text(
                text = DateTimeUtils.formatTrackDuration(effectiveDurationMs),
                color = GrandSoniqTextMuted,
                fontSize = 12.sp
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        PlayerTransportControls(
            isPlaying = state.isPlaying,
            isBuffering = state.isBuffering,
            isShuffle = state.isShuffle,
            repeatMode = state.repeatMode,
            onToggleShuffle = onToggleShuffle,
            onSkipPrevious = onSkipPrevious,
            onTogglePlayPause = onTogglePlayPause,
            onSkipNext = onSkipNext,
            onCycleRepeatMode = onCycleRepeatMode
        )

        Spacer(modifier = Modifier.height(18.dp))

        val qualityText = if (state.dataSaverEnabled) {
            "${state.effectiveQuality.label} (Tiết kiệm)"
        } else {
            state.effectiveQuality.label
        }
        PlayerUtilityRow(
            qualityLabel = qualityText,
            outputDeviceLabel = state.outputDeviceLabel,
            isExternalOutputDevice = state.isExternalOutputDevice,
            isBluetoothOutputDevice = state.isBluetoothOutputDevice,
            equalizerActive = state.equalizerState.enabled || state.crossfadeSeconds > 0,
            sleepTimerActive = state.sleepTimer.isActive,
            sleepTimerRemainingMs = state.sleepTimer.remainingMs,
            sleepTimerStopAfterSong = state.sleepTimer.stopAfterCurrentSong,
            onOpenOutputDevice = onOpenOutputDevice,
            onOpenSleepTimer = onOpenSleepTimer,
            onOpenEqualizer = onOpenEqualizer,
            onOpenQueue = onOpenQueue
        )

        Spacer(modifier = Modifier.height(18.dp))

        LyricsPreviewCard(
            lyrics = state.lyrics,
            activeIndex = state.activeLyricIndex,
            onOpenLyrics = onOpenLyrics,
            onOpenLyricCard = onOpenLyricCard
        )

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun PlayerTopBar(
    sourceTitle: String,
    hasSong: Boolean,
    onCollapse: () -> Unit,
    onOpenMenu: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onCollapse,
            modifier = Modifier.testTag("player_collapse_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Thu gọn trình phát",
                tint = GrandSoniqTextPrimary,
                modifier = Modifier.size(30.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "ĐANG PHÁT TỪ",
                color = GrandSoniqTextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp
            )
            Text(
                text = sourceTitle.ifBlank { "GrandSoniq" },
                color = GrandSoniqTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = onOpenMenu,
            enabled = hasSong,
            modifier = Modifier.testTag("player_menu_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Tùy chọn bài hát",
                tint = GrandSoniqTextPrimary
            )
        }
    }
}

@Composable
private fun PlayerTransportControls(
    isPlaying: Boolean,
    isBuffering: Boolean,
    isShuffle: Boolean,
    repeatMode: RepeatMode,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeatMode: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onToggleShuffle,
            modifier = Modifier.testTag("player_shuffle_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = if (isShuffle) "Tắt phát ngẫu nhiên" else "Bật phát ngẫu nhiên",
                tint = if (isShuffle) GrandSoniqAccent else GrandSoniqTextMuted
            )
        }

        IconButton(
            onClick = onSkipPrevious,
            modifier = Modifier
                .size(48.dp)
                .testTag("player_prev_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Bài trước",
                tint = GrandSoniqTextPrimary,
                modifier = Modifier.size(36.dp)
            )
        }

        Surface(
            onClick = onTogglePlayPause,
            shape = CircleShape,
            color = GrandSoniqAccent,
            contentColor = GrandSoniqOnAccent,
            modifier = Modifier
                .size(68.dp)
                .testTag("player_play_pause_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        color = GrandSoniqOnAccent,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(28.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Tạm dừng" else "Phát",
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        }

        IconButton(
            onClick = onSkipNext,
            modifier = Modifier
                .size(48.dp)
                .testTag("player_next_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Bài tiếp theo",
                tint = GrandSoniqTextPrimary,
                modifier = Modifier.size(36.dp)
            )
        }

        val repeatIcon = if (repeatMode == RepeatMode.ONE) {
            Icons.Rounded.RepeatOne
        } else {
            Icons.Rounded.Repeat
        }
        val repeatLabel = when (repeatMode) {
            RepeatMode.OFF -> "Lặp lại: Tắt"
            RepeatMode.ALL -> "Lặp lại: Tất cả"
            RepeatMode.ONE -> "Lặp lại: Một bài"
        }
        IconButton(
            onClick = onCycleRepeatMode,
            modifier = Modifier.testTag("player_repeat_button")
        ) {
            Icon(
                imageVector = repeatIcon,
                contentDescription = repeatLabel,
                tint = if (repeatMode == RepeatMode.OFF) GrandSoniqTextMuted else GrandSoniqAccent
            )
        }
    }
}

@Composable
private fun PlayerUtilityRow(
    qualityLabel: String,
    outputDeviceLabel: String,
    isExternalOutputDevice: Boolean,
    isBluetoothOutputDevice: Boolean,
    equalizerActive: Boolean,
    sleepTimerActive: Boolean,
    sleepTimerRemainingMs: Long?,
    sleepTimerStopAfterSong: Boolean,
    onOpenOutputDevice: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenQueue: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = onOpenOutputDevice,
            shape = RoundedCornerShape(50),
            color = if (isExternalOutputDevice) GrandSoniqAccent.copy(alpha = 0.14f) else GrandSoniqPanel,
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(end = 6.dp)
                .testTag("player_output_device_button")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                val deviceIcon = when {
                    isBluetoothOutputDevice -> Icons.Rounded.BluetoothAudio
                    isExternalOutputDevice -> Icons.Rounded.Headphones
                    else -> Icons.Rounded.SpeakerGroup
                }
                Icon(
                    imageVector = deviceIcon,
                    contentDescription = "Chọn thiết bị phát Bluetooth hoặc tai nghe",
                    tint = GrandSoniqAccent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = outputDeviceLabel,
                    color = if (isExternalOutputDevice) GrandSoniqAccent else GrandSoniqTextMuted,
                    fontSize = 12.sp,
                    fontWeight = if (isExternalOutputDevice) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                onClick = onOpenSleepTimer,
                shape = RoundedCornerShape(50),
                color = GrandSoniqPanel,
                modifier = Modifier
                    .padding(end = 4.dp)
                    .testTag("player_quality_button")
            ) {
                Text(
                    text = qualityLabel,
                    color = GrandSoniqTextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
            if (sleepTimerActive) {
                val badgeText = when {
                    sleepTimerStopAfterSong -> "Hết bài"
                    sleepTimerRemainingMs != null -> DateTimeUtils.formatCountdown(sleepTimerRemainingMs)
                    else -> ""
                }
                if (badgeText.isNotEmpty()) {
                    Surface(
                        onClick = onOpenSleepTimer,
                        shape = RoundedCornerShape(50),
                        color = GrandSoniqAccent.copy(alpha = 0.16f),
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        Text(
                            text = badgeText,
                            color = GrandSoniqAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = onOpenEqualizer,
                modifier = Modifier.testTag("player_equalizer_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Equalizer,
                    contentDescription = "Equalizer và hiệu ứng âm thanh",
                    tint = if (equalizerActive) GrandSoniqAccent else GrandSoniqTextMuted
                )
            }

            IconButton(
                onClick = onOpenSleepTimer,
                modifier = Modifier.testTag("player_sleep_timer_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Bedtime,
                    contentDescription = "Hẹn giờ tắt nhạc",
                    tint = if (sleepTimerActive) GrandSoniqAccent else GrandSoniqTextMuted
                )
            }

            IconButton(
                onClick = onOpenQueue,
                modifier = Modifier.testTag("player_queue_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = "Danh sách chờ phát",
                    tint = GrandSoniqTextPrimary
                )
            }
        }
    }
}

@Composable
private fun LyricsPreviewCard(
    lyrics: List<LyricLine>,
    activeIndex: Int,
    onOpenLyrics: () -> Unit,
    onOpenLyricCard: () -> Unit = {}
) {
    Surface(
        onClick = onOpenLyrics,
        shape = RoundedCornerShape(18.dp),
        color = GrandSoniqPanel,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("player_lyrics_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Lời bài hát",
                    color = GrandSoniqTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(GrandSoniqElevated)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "Mở rộng",
                        color = GrandSoniqTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = null,
                        tint = GrandSoniqAccent,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (lyrics.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(GrandSoniqAccent.copy(alpha = 0.16f))
                                .clickable(onClick = onOpenLyricCard)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "Lyric Card",
                                color = GrandSoniqAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (lyrics.isEmpty()) {
                Text(
                    text = "Chưa có lời bài hát cho ca khúc này. Chạm để xem trình hiển thị lời.",
                    color = GrandSoniqTextMuted,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            } else {
                val startIdx = if (activeIndex >= 0) activeIndex else 0
                val previewLines = lyrics.subList(startIdx, minOf(startIdx + 3, lyrics.size))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    previewLines.forEachIndexed { offset, line ->
                        val isCurrent = activeIndex >= 0 && offset == 0
                        Text(
                            text = line.text,
                            color = if (isCurrent) GrandSoniqAccent else GrandSoniqTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyPlayerContent(
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = GrandSoniqAccent,
            modifier = Modifier.size(56.dp)
        )
        Text(
            text = "Chưa có bài hát nào đang phát",
            color = GrandSoniqTextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Hãy chọn một bài hát từ Trang chủ, Khám phá hoặc Thư viện để bắt đầu nghe.",
            color = GrandSoniqTextMuted,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        Surface(
            onClick = onCollapse,
            shape = RoundedCornerShape(50),
            color = GrandSoniqAccent
        ) {
            Text(
                text = "Quay lại",
                color = GrandSoniqOnAccent,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514, heightDp = 840)
@Composable
private fun PlayerScreenPreview() {
    val sampleSong = Song(
        id = "s_preview_1",
        title = "Sống Cho Hết Đời Thanh Xuân",
        artistId = "art_1",
        artistName = "Bùi Công Nam",
        duration = 245_000L
    )
    val state = PlayerUiState(
        currentSong = sampleSong,
        queue = listOf(sampleSong),
        currentIndex = 0,
        isPlaying = true,
        isShuffle = true,
        repeatMode = RepeatMode.ALL,
        currentPositionMs = 74_000L,
        durationMs = 245_000L,
        progress = 74_000f / 245_000f,
        sourceTitle = "Đường về nhà",
        isFavorite = true,
        lyrics = listOf(
            LyricLine(0L, "Thanh xuân như cơn mưa rào"),
            LyricLine(5_000L, "Đi qua chẳng kịp ngoái lại"),
            LyricLine(10_000L, "Chỉ mong giữ mãi những ngày bình yên")
        ),
        hasSyncedLyrics = true,
        activeLyricIndex = 1
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        PlayerScreen(
            state = state,
            onCollapse = {},
            onOpenMenu = {},
            onTogglePlayPause = {},
            onSeekTo = {},
            onSkipNext = {},
            onSkipPrevious = {},
            onToggleShuffle = {},
            onCycleRepeatMode = {},
            onToggleFavorite = {},
            onOpenLyrics = {},
            onOpenSleepTimer = {},
            onOpenQueue = {},
            onArtistClick = {}
        )
    }
}
