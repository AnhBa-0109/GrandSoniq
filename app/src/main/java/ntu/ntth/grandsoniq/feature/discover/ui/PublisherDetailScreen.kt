package ntu.ntth.grandsoniq.feature.discover.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.common.DateTimeUtils
import ntu.ntth.grandsoniq.core.model.Album
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Publisher
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.ErrorStateView
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.GrandSoniqSnackbarHost
import ntu.ntth.grandsoniq.core.ui.SongListItem
import ntu.ntth.grandsoniq.core.ui.SongSwipeOptionsRow
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.core.ui.showFeedback
import ntu.ntth.grandsoniq.core.ui.showQueueAddedSnackbar
import ntu.ntth.grandsoniq.feature.discover.viewmodel.PublisherDetailUiState
import ntu.ntth.grandsoniq.feature.discover.viewmodel.PublisherDetailViewModel
import ntu.ntth.grandsoniq.feature.player.service.PlaybackUiSnapshot
import ntu.ntth.grandsoniq.feature.player.ui.SongMenuRequest
import ntu.ntth.grandsoniq.ui.theme.CatalogDetailDesign
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import ntu.ntth.grandsoniq.ui.theme.HomeDesign

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PublisherDetailScreen(
    onOpenSongMenu: (SongMenuRequest) -> Unit,
    playbackSnapshot: PlaybackUiSnapshot,
    onBack: () -> Unit,
    onPremiumRequired: () -> Unit,
    onAlbumClick: (String) -> Unit = {},
    onPlaylistClick: (String) -> Unit = {},
    viewModel: PublisherDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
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
        PublisherDetailContent(
            state = state,
            playbackSnapshot = playbackSnapshot,
            onBack = onBack,
            onRetry = { viewModel.load() },
            onToggleFollow = viewModel::toggleFollow,
            onToggleShuffle = viewModel::toggleShuffle,
            onPlayAll = { viewModel.playAll(shuffle = playbackSnapshot.isShuffle) },
            onAlbumClick = onAlbumClick,
            onPlaylistClick = onPlaylistClick,
            onSongClick = viewModel::playSong,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PublisherDetailContent(
    state: PublisherDetailUiState,
    playbackSnapshot: PlaybackUiSnapshot,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onToggleFollow: () -> Unit,
    onToggleShuffle: () -> Unit,
    onPlayAll: () -> Unit,
    onAlbumClick: (String) -> Unit,
    onPlaylistClick: (String) -> Unit,
    onSongClick: (Song) -> Unit,
    onSongMoreClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
    onAddSongToQueue: (Song) -> Unit = {}
) {
    if (state.isLoading && state.publisher.id.isBlank() && state.topSongs.isEmpty()) {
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

    val publisher = state.publisher
    val fallbackArtworkUrl = state.albums.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl
        ?: state.playlists.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl
        ?: state.topSongs.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl.orEmpty()
    val logoUrl = publisher.logoUrl.ifBlank { fallbackArtworkUrl }
    val accent = rememberCatalogAccent(logoUrl)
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
                title = publisher.name,
                accent = accent,
                titleProgress = headerState.titleProgress,
                playProgress = headerState.playProgress,
                showPlayButton = state.topSongs.isNotEmpty(),
                onBack = onBack,
                onPlayClick = onPlayAll,
                onTrailingClick = {},
                headerState = headerState,
                centerTitleFixed = true,
                trailingIcon = null,
                trailingContentDescription = null,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(2f)
            )
        }
    ) {
        item {
            Box(Modifier.fillMaxWidth().catalogHeroGradient(accent, artist = true)) {
                Box(Modifier.fillMaxWidth().height(ArtistBannerHeight)) {
                    if (logoUrl.isNotBlank()) {
                        AsyncImage(
                            model = logoUrl,
                            contentDescription = publisher.name,
                            contentScale = ContentScale.Crop,
                            alignment = BiasAlignment(0f, -0.4f),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(Modifier.matchParentSize().catalogArtistBannerFade(accent))
                }

                Column(Modifier.fillMaxWidth().padding(top = ArtistBannerHeight - 52.dp)) {
                    PublisherAvatar(
                        name = publisher.name,
                        logoUrl = logoUrl,
                        modifier = Modifier.padding(start = 20.dp).size(104.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                        Text(
                            text = publisher.name,
                            color = Color.White,
                            fontSize = 30.sp,
                            lineHeight = 38.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.then(headerState.trackHeroTitle())
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(
                                R.string.artist_followers_count,
                                DateTimeUtils.formatFollowerCount(context, publisher.followerCount)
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
                        null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(if (state.isFollowing) R.string.now_playing_following else R.string.now_playing_follow),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                CatalogPlaybackButtons(
                    isShuffle = playbackSnapshot.isShuffle,
                    onToggleShuffle = onToggleShuffle,
                    onPlay = onPlayAll,
                    modifier = headerState.trackHeroPlay()
                )
            }
        }

        if (state.playlists.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.publisher_playlists_title),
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
                    items(state.playlists, key = { "pub_pl_${it.id}" }) { playlist ->
                        CatalogHorizontalPlaylistCard(
                            playlist = playlist,
                            onClick = { onPlaylistClick(playlist.id) }
                        )
                    }
                }
            }
        }

        if (state.albums.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.publisher_albums_title),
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
                    items(state.albums, key = { "pub_alb_${it.id}" }) { album ->
                        CatalogHorizontalAlbumCard(
                            album = album,
                            onClick = { onAlbumClick(album.id) }
                        )
                    }
                }
            }
        }

        item {
            Text(
                stringResource(R.string.publisher_songs_title),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp)
            )
        }
        if (state.topSongs.isEmpty()) {
            item {
                Text(
                    text = stringResource(
                        if (state.albums.isEmpty() && state.playlists.isEmpty()) R.string.publisher_empty_catalog
                        else R.string.profile_pub_songs_empty
                    ),
                    color = CatalogDetailDesign.Muted,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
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
internal fun CatalogHorizontalAlbumCard(
    album: Album,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        GrandSoniqArtwork(
            url = album.coverUrl,
            modifier = Modifier.size(136.dp),
            shape = RoundedCornerShape(12.dp),
            fallbackIcon = GrandSoniqIcons.Album
        )
        Text(
            text = album.title,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (album.artistName.isNotBlank()) {
            Text(
                text = album.artistName,
                color = CatalogDetailDesign.Muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun CatalogHorizontalPlaylistCard(
    playlist: Playlist,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        GrandSoniqArtwork(
            url = playlist.coverUrl,
            modifier = Modifier.size(136.dp),
            shape = RoundedCornerShape(12.dp),
            fallbackIcon = GrandSoniqIcons.QueueMusic
        )
        Text(
            text = playlist.name,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = stringResource(R.string.gov_editor_playlist_tracks_count, playlist.songIds.size),
            color = CatalogDetailDesign.Muted,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PublisherAvatar(
    name: String,
    logoUrl: String,
    modifier: Modifier = Modifier
) {
    val initials = remember(name) {
        name.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { "P" }
    }
    var showInitials by remember(logoUrl) { mutableStateOf(logoUrl.isBlank()) }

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
        if (logoUrl.isNotBlank()) {
            AsyncImage(
                model = logoUrl,
                contentDescription = name,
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
private fun PublisherDetailScreenPreview() {
    val sampleSongs = listOf(
        Song(id = "s1", title = "Chúng ta của hiện tại", artistName = "Sơn Tùng M-TP", playCount = 2_400_000L, duration = 290_000L),
        Song(id = "s2", title = "Muộn rồi mà sao còn", artistName = "Sơn Tùng M-TP", playCount = 1_850_000L, duration = 275_000L)
    )
    val state = PublisherDetailUiState(
        isLoading = false,
        publisher = Publisher(
            id = "pub_1",
            name = "M-TP Entertainment",
            followerCount = 520_000L
        ),
        albums = listOf(
            Album(id = "alb_1", title = "m-tp M-TP", artistName = "Sơn Tùng M-TP")
        ),
        playlists = listOf(
            Playlist(id = "pl_1", name = "Tuyển tập Hits M-TP", songIds = listOf("s1", "s2"))
        ),
        topSongs = sampleSongs,
        isFollowing = true
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        PublisherDetailContent(
            state = state,
            playbackSnapshot = PlaybackUiSnapshot(),
            onBack = {},
            onRetry = {},
            onToggleFollow = {},
            onToggleShuffle = {},
            onPlayAll = {},
            onAlbumClick = {},
            onPlaylistClick = {},
            onSongClick = {},
            onSongMoreClick = {}
        )
    }
}
