package ntu.ntth.grandsoniq.feature.discover.ui

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.common.DateTimeUtils
import ntu.ntth.grandsoniq.core.common.GrandSoniqShareLinks
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.ErrorStateView
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.GrandSoniqBottomBar
import ntu.ntth.grandsoniq.core.ui.GrandSoniqSnackbarHost
import ntu.ntth.grandsoniq.core.ui.MainTab
import ntu.ntth.grandsoniq.core.ui.MiniPlayerBar
import ntu.ntth.grandsoniq.core.ui.PlayerDockLayout
import ntu.ntth.grandsoniq.core.ui.RoundActionIconButton
import ntu.ntth.grandsoniq.core.ui.SongListItem
import ntu.ntth.grandsoniq.core.ui.SongSwipeOptionsRow
import ntu.ntth.grandsoniq.core.ui.showFeedback
import ntu.ntth.grandsoniq.core.ui.showQueueAddedSnackbar
import ntu.ntth.grandsoniq.feature.discover.viewmodel.ArtistDetailUiState
import ntu.ntth.grandsoniq.feature.discover.viewmodel.ArtistDetailViewModel
import ntu.ntth.grandsoniq.feature.player.service.PlaybackUiSnapshot
import ntu.ntth.grandsoniq.ui.theme.CatalogDetailDesign
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import ntu.ntth.grandsoniq.ui.theme.HomeDesign
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistDetailScreen(
    playbackSnapshot: PlaybackUiSnapshot,
    onBack: () -> Unit,
    onAlbumClick: (String) -> Unit,
    onPremiumRequired: () -> Unit,
    viewModel: ArtistDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val shareChooser = stringResource(R.string.artist_share_chooser)
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var selectedSongForSheet by remember { mutableStateOf<Song?>(null) }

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
            .background(CatalogDetailDesign.Background)
    ) {
        ArtistDetailContent(
            state = state,
            playbackSnapshot = playbackSnapshot,
            onBack = onBack,
            onRetry = { viewModel.load() },
            onShare = {
                val shareText = GrandSoniqShareLinks.artistShareText(
                    context = context,
                    artistName = state.artist.name,
                    artistId = state.artist.id
                )
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, state.artist.name)
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                context.startActivity(
                    Intent.createChooser(sendIntent, shareChooser)
                )
            },
            onToggleFollow = viewModel::toggleFollow,
            onToggleShuffle = viewModel::toggleShuffle,
            onPlayAll = { viewModel.playAll(shuffle = playbackSnapshot.isShuffle) },
            onToggleBio = viewModel::toggleBioExpanded,
            onSongClick = viewModel::playSong,
            onSongMoreClick = { selectedSongForSheet = it },
            onAddSongToQueue = { song ->
                val result = viewModel.enqueueSong(song)
                coroutineScope.launch {
                    showQueueAddedSnackbar(context, snackbarHostState, song, result) {
                        viewModel.undoEnqueueSong(song.id)
                    }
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
                ArtistSheetActionRow(
                    icon = GrandSoniqIcons.Play,
                    label = stringResource(R.string.song_action_play),
                    onClick = {
                        viewModel.playSong(song)
                        selectedSongForSheet = null
                    }
                )
                ArtistSheetActionRow(
                    icon = if (isFav) GrandSoniqIcons.FavoriteFilled else GrandSoniqIcons.FavoriteOutline,
                    label = if (isFav) {
                        stringResource(R.string.song_action_unfavorite)
                    } else {
                        stringResource(R.string.song_action_favorite)
                    },
                    tint = if (isFav) GrandSoniqAccent else GrandSoniqTextPrimary,
                    onClick = {
                        viewModel.toggleFavoriteSong(song)
                        selectedSongForSheet = null
                    }
                )
                ArtistSheetActionRow(
                    icon = if (isDown) GrandSoniqIcons.ArrowCircleDownFilled else GrandSoniqIcons.DownloadCircleOutline,
                    label = if (isDown) {
                        stringResource(R.string.song_action_delete_download)
                    } else {
                        stringResource(R.string.song_action_download_offline)
                    },
                    tint = if (isDown) GrandSoniqAccent else GrandSoniqTextPrimary,
                    onClick = {
                        viewModel.toggleDownloadSong(song, onPremiumRequired)
                        selectedSongForSheet = null
                    }
                )
                if (song.albumId.isNotBlank()) {
                    ArtistSheetActionRow(
                        icon = GrandSoniqIcons.Album,
                        label = stringResource(R.string.artist_view_album),
                        onClick = {
                            selectedSongForSheet = null
                            onAlbumClick(song.albumId)
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun ArtistDetailContent(
    state: ArtistDetailUiState,
    playbackSnapshot: PlaybackUiSnapshot,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onShare: () -> Unit,
    onToggleFollow: () -> Unit,
    onToggleShuffle: () -> Unit,
    onPlayAll: () -> Unit,
    onToggleBio: () -> Unit,
    onSongClick: (Song) -> Unit,
    onSongMoreClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
    onAddSongToQueue: (Song) -> Unit = {}
) {
    if (state.isLoading && state.artist.id.isBlank() && state.topSongs.isEmpty()) {
        Box(modifier.fillMaxSize().background(CatalogDetailDesign.Background)) {
            CatalogDetailSkeleton(artist = true)
            ArtistHeaderButton(
                GrandSoniqIcons.Back, stringResource(R.string.common_back), onBack,
                Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 16.dp)
            )
        }
        return
    }
    if (state.errorMessage != null) {
        Column(modifier.fillMaxSize().background(CatalogDetailDesign.Background)) {
            IconButton(onClick = onBack, modifier = Modifier.padding(6.dp)) {
                Icon(GrandSoniqIcons.Back, stringResource(R.string.common_back), tint = Color.White)
            }
            ErrorStateView(
                message = state.errorMessage,
                onRetry = onRetry,
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    val artist = state.artist
    val fallbackArtworkUrl = state.albums.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl
        ?: state.topSongs.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl.orEmpty()
    val avatarUrl = artist.avatarUrl.ifBlank { artist.coverUrl.ifBlank { fallbackArtworkUrl } }
    val coverUrl = artist.coverUrl.ifBlank { artist.avatarUrl.ifBlank { fallbackArtworkUrl } }
    val accent = rememberCatalogAccent(coverUrl)
    val context = LocalContext.current

    CatalogDetailList(modifier) {
        item {
            Box(Modifier.fillMaxWidth().catalogHeroGradient(accent, artist = true)) {
                Box(Modifier.fillMaxWidth().height(ArtistBannerHeight)) {
                    if (coverUrl.isNotBlank()) {
                        AsyncImage(
                            model = coverUrl,
                            contentDescription = stringResource(R.string.artist_cover_desc, artist.name),
                            contentScale = ContentScale.Crop,
                            alignment = BiasAlignment(0f, -0.6f),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(Modifier.matchParentSize().catalogArtistBannerFade(accent))
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ArtistHeaderButton(
                            GrandSoniqIcons.Back, stringResource(R.string.common_back), onBack
                        )
                        ArtistHeaderButton(
                            GrandSoniqIcons.Share, stringResource(R.string.artist_share_desc), onShare
                        )
                    }
                }

                Column(Modifier.fillMaxWidth().padding(top = ArtistBannerHeight - 52.dp)) {
                    ArtistAvatar(
                        name = artist.name,
                        avatarUrl = avatarUrl,
                        modifier = Modifier.padding(start = 20.dp).size(104.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = artist.name, color = Color.White,
                                fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold,
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (artist.isVerified) CatalogVerifiedBadge()
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(
                                R.string.artist_followers_count,
                                DateTimeUtils.formatFollowerCount(context, artist.followerCount)
                            ),
                            color = CatalogDetailDesign.Muted,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }

        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onToggleFollow,
                    modifier = Modifier.heightIn(min = 48.dp).padding(end = 8.dp),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.40f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    contentPadding = PaddingValues(start = 14.dp, end = 18.dp, top = 8.dp, bottom = 8.dp)
                ) {
                    Icon(
                        if (state.isFollowing) GrandSoniqIcons.Check else GrandSoniqIcons.PersonAdd,
                        null, modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(if (state.isFollowing) R.string.now_playing_following else R.string.now_playing_follow),
                        fontSize = 15.sp, fontWeight = FontWeight.SemiBold
                    )
                }
                CatalogPlaybackButtons(playbackSnapshot.isShuffle, onToggleShuffle, onPlayAll)
            }
        }

        if (artist.bio.isNotBlank()) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 20.dp)
                        .clip(RoundedCornerShape(20.dp)).background(CatalogDetailDesign.Surface)
                        .clickable(onClick = onToggleBio).padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Text(
                        stringResource(R.string.artist_about), color = Color.White,
                        fontSize = 17.sp, fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        artist.bio, color = CatalogDetailDesign.Muted, fontSize = 14.sp, lineHeight = 22.sp,
                        maxLines = if (state.isBioExpanded) Int.MAX_VALUE else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(if (state.isBioExpanded) R.string.common_collapse else R.string.common_see_more),
                        color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        item {
            Text(
                stringResource(R.string.artist_top_songs), color = Color.White,
                fontSize = 20.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)
            )
        }
        if (state.topSongs.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.artist_empty_songs), color = CatalogDetailDesign.Muted,
                    fontSize = 14.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }
        } else {
            itemsIndexed(state.topSongs, key = { _, song -> song.id }) { index, song ->
                SongSwipeOptionsRow(
                    song = song,
                    onPlayClick = { onSongClick(song) },
                    onAddToQueue = { onAddSongToQueue(song) },
                    onMoreClick = { onSongMoreClick(song) }
                ) {
                    SongListItem(
                        song = song,
                        isPlaying = playbackSnapshot.currentSong?.id == song.id,
                        isPlaybackActive = playbackSnapshot.currentSong?.id == song.id && playbackSnapshot.isPlaying,
                        isDownloaded = song.id in state.downloadedSongIds,
                        trackNumber = index + 1,
                        subtitleOverride = stringResource(
                            R.string.artist_plays_format,
                            DateTimeUtils.formatFollowerCount(context, song.playCount)
                        ),
                        showArtwork = true,
                        onClick = { onSongClick(song) },
                        onMoreClick = { onSongMoreClick(song) },
                        onLongClick = { onAddSongToQueue(song) },
                        modifier = Modifier.padding(horizontal = 20.dp),
                        catalogDetailStyle = true
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistHeaderButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    RoundActionIconButton(
        icon = icon,
        contentDescription = description,
        onClick = onClick,
        modifier = modifier,
        containerColor = Color(0xFF140504).copy(alpha = 0.55f),
        iconTint = Color.White,
        iconSize = 24.dp
    )
}

@Composable
private fun ArtistAvatar(
    name: String,
    avatarUrl: String,
    modifier: Modifier = Modifier
) {
    val initials = remember(name) {
        name.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { "A" }
    }
    var showInitials by remember(avatarUrl) { mutableStateOf(avatarUrl.isBlank()) }

    Box(
        modifier = modifier
            .dropShadow(
                CircleShape,
                Shadow(radius = 28.dp, color = Color.Black.copy(alpha = 0.40f), offset = DpOffset(0.dp, 12.dp))
            )
            .border(3.dp, CatalogDetailDesign.Gold, CircleShape)
            .padding(3.dp)
            .clip(CircleShape)
            .background(CatalogDetailDesign.Surface),
        contentAlignment = Alignment.Center
    ) {
        if (showInitials) {
            Text(
                text = initials,
                color = CatalogDetailDesign.Gold,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp
            )
        }
        if (avatarUrl.isNotBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = stringResource(R.string.artist_avatar_desc, name),
                contentScale = ContentScale.Crop,
                onLoading = { showInitials = true },
                onSuccess = { showInitials = false },
                onError = { showInitials = true },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun ArtistSheetActionRow(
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

@Preview(showBackground = true, backgroundColor = 0xFF0E0D14, widthDp = 390, heightDp = 820, locale = "vi")
@Composable
private fun ArtistDetailScreenPreview() {
    val sampleSongs = listOf(
        Song(id = "s1", title = "Sau cơn mưa", artistName = "An Nhiên", playCount = 1_240_000L, duration = 225_000L),
        Song(id = "s2", title = "Đi qua tháng mười", artistName = "An Nhiên", playCount = 860_000L, duration = 230_000L),
        Song(id = "s3", title = "Chiều thu", artistName = "An Nhiên", playCount = 412_000L, duration = 205_000L)
    )
    val state = ArtistDetailUiState(
        isLoading = false,
        artist = Artist(
            id = "art_1",
            name = "An Nhiên",
            bio = "Ca sĩ kiêm nhạc sĩ indie theo đuổi màu sắc acoustic nhẹ nhàng và những bản ballad sâu lắng về thành phố lúc mưa về.",
            followerCount = 345_200L,
            isVerified = true
        ),
        topSongs = sampleSongs,
        downloadedSongIds = setOf("s1"),
        isFollowing = true
    )
    val playback = PlaybackUiSnapshot(
        currentSong = sampleSongs.first(),
        queue = sampleSongs,
        currentIndex = 0,
        isPlaying = true,
        progress = 0.28f
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        PlayerDockLayout(
            overlay = true,
            content = {
                ArtistDetailContent(
                    state = state,
                    playbackSnapshot = playback,
                    onBack = {},
                    onRetry = {},
                    onShare = {},
                    onToggleFollow = {},
                    onToggleShuffle = {},
                    onPlayAll = {},
                    onToggleBio = {},
                    onSongClick = {},
                    onSongMoreClick = {}
                )
            },
            dock = {
                Column {
                    MiniPlayerBar(
                        song = sampleSongs.first(),
                        isPlaying = true,
                        progress = 0.28f,
                        onTogglePlayPause = {},
                        onNext = {},
                        onClick = {}
                    )
                    GrandSoniqBottomBar(
                        selectedTab = MainTab.Home,
                        enabledTabs = MainTab.entries.toSet(),
                        onTabSelected = {}
                    )
                }
            }
        )
    }
}
