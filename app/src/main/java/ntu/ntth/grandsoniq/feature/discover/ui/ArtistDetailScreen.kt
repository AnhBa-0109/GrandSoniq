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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.zIndex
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
import ntu.ntth.grandsoniq.feature.player.ui.SongMenuRequest
import ntu.ntth.grandsoniq.core.common.DateTimeUtils
import ntu.ntth.grandsoniq.core.common.GrandSoniqShareLinks
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.ErrorStateView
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
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import ntu.ntth.grandsoniq.ui.theme.HomeDesign
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ArtistDetailScreen(
    onOpenSongMenu: (SongMenuRequest) -> Unit,
    playbackSnapshot: PlaybackUiSnapshot,
    onBack: () -> Unit,
    onPremiumRequired: () -> Unit,
    onAlbumClick: (String) -> Unit = {},
    onPlaylistClick: (String) -> Unit = {},
    allowFollow: Boolean = true,
    viewModel: ArtistDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val shareChooser = stringResource(R.string.artist_share_chooser)
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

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
            onAlbumClick = onAlbumClick,
            onPlaylistClick = onPlaylistClick,
            allowFollow = allowFollow,
            onSongMoreClick = { song ->
                onOpenSongMenu(
                    SongMenuRequest(
                        song = song,
                        onPlay = { viewModel.playSong(song) },
                        onToggleFavorite = { viewModel.toggleFavoriteSong(song) },
                        onToggleDownload = { viewModel.toggleDownloadSong(song, onPremiumRequired) }
                    )
                )
            },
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
    onAddSongToQueue: (Song) -> Unit = {},
    onAlbumClick: (String) -> Unit = {},
    onPlaylistClick: (String) -> Unit = {},
    allowFollow: Boolean = true
) {
    if (state.isLoading && state.artist.id.isBlank() && state.topSongs.isEmpty()) {
        Box(modifier.fillMaxSize().background(CatalogDetailDesign.Background)) {
            CatalogDetailSkeleton(artist = true)
            CatalogTopBar(
                onBack = onBack,
                trailingIcon = null,
                modifier = Modifier.align(Alignment.TopStart).statusBarsPadding()
            )
        }
        return
    }
    if (state.errorMessage != null) {
        Column(modifier.fillMaxSize().background(CatalogDetailDesign.Background).statusBarsPadding()) {
            CatalogTopBar(onBack = onBack, trailingIcon = null)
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

    val listState = rememberLazyListState()
    val headerState = rememberCollapsingHeaderState(
        listState = listState,
        heroTitleItemIndex = 0,
        heroPlayItemIndex = 1
    )

    CatalogDetailList(
        modifier = modifier.then(headerState.trackRoot()),
        listState = listState,
        overlayContent = {
            CatalogStickyHeader(
                title = artist.name,
                accent = accent,
                titleProgress = headerState.titleProgress,
                playProgress = headerState.playProgress,
                showPlayButton = state.topSongs.isNotEmpty(),
                onBack = onBack,
                onPlayClick = onPlayAll,
                onTrailingClick = onShare,
                headerState = headerState,
                centerTitleFixed = true,
                trailingIcon = GrandSoniqIcons.Share,
                trailingContentDescription = stringResource(R.string.artist_share_desc),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(2f)
            )
        }
    ) {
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
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .then(headerState.trackHeroTitle())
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
                horizontalArrangement = if (allowFollow) Arrangement.SpaceBetween else Arrangement.Start,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                if (allowFollow) {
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
                }
                CatalogPlaybackButtons(
                    isShuffle = playbackSnapshot.isShuffle,
                    onToggleShuffle = onToggleShuffle,
                    onPlay = onPlayAll,
                    modifier = headerState.trackHeroPlay(),
                    expandedLayout = !allowFollow
                )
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

        if (state.albums.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.artist_albums_title),
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp)
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.albums, key = { "art_alb_${it.id}" }) { album ->
                        CatalogHorizontalAlbumCard(
                            album = album,
                            onClick = { onAlbumClick(album.id) }
                        )
                    }
                }
            }
        }

        if (state.relatedPlaylists.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.artist_playlists_title),
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp)
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.relatedPlaylists, key = { "art_pl_${it.id}" }) { playlist ->
                        CatalogHorizontalPlaylistCard(
                            playlist = playlist,
                            onClick = { onPlaylistClick(playlist.id) }
                        )
                    }
                }
            }
        }
    }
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
