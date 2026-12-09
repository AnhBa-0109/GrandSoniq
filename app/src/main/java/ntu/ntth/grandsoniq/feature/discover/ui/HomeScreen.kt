package ntu.ntth.grandsoniq.feature.discover.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.common.DateTimeUtils
import ntu.ntth.grandsoniq.core.model.Album
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.SongPlaybackAvailability
import ntu.ntth.grandsoniq.core.ui.SongPlaybackStatusIcon
import ntu.ntth.grandsoniq.core.ui.LocalSongPlaybackActions
import ntu.ntth.grandsoniq.core.ui.LocalSongPlaybackEnvironment
import ntu.ntth.grandsoniq.core.ui.dispatchSongPlaybackAction
import ntu.ntth.grandsoniq.core.ui.resolveSongPlaybackAvailability
import ntu.ntth.grandsoniq.core.ui.songPlaybackAvailability
import ntu.ntth.grandsoniq.core.ui.songPlaybackAvailabilityClick
import ntu.ntth.grandsoniq.core.ui.EqualizerWaveBars
import ntu.ntth.grandsoniq.core.ui.ErrorStateView
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.GrandSoniqBottomNavBar
import ntu.ntth.grandsoniq.core.ui.GrandSoniqHeader
import ntu.ntth.grandsoniq.core.ui.HomeLoadingSkeleton
import ntu.ntth.grandsoniq.core.ui.MainNavTab
import ntu.ntth.grandsoniq.core.ui.MiniPlayerBar
import ntu.ntth.grandsoniq.core.ui.OfflineEmptyState
import ntu.ntth.grandsoniq.core.ui.SwipeToQueueRow
import ntu.ntth.grandsoniq.feature.discover.data.WeeklyMusicDna
import ntu.ntth.grandsoniq.feature.discover.domain.HomePersonalization
import ntu.ntth.grandsoniq.feature.discover.domain.HomePersonalizationSignals
import ntu.ntth.grandsoniq.feature.discover.domain.PersonalizedPlaylistItem
import ntu.ntth.grandsoniq.feature.discover.viewmodel.HomeUiState
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme

private val Background = Color(0xFF101311)
private val Panel = Color(0xFF191E1B)
private val ArtworkBackground = Color(0xFF191919)
private val Foreground = Color(0xFFF3F5EF)
private val Muted = Color(0xFFB2BBB4)
private val Accent = Color(0xFFD5F47A)
private val Divider = Color(0xFF282E2A)
private val SidePadding = 20.dp
private const val MAX_LATEST_SONGS = 9
private const val MAX_FEATURED_ITEMS = 5
private const val MAX_FEATURED_ALBUMS = 10

@Composable
internal fun HomeScreen(
    state: HomeUiState,
    onRetry: () -> Unit,
    currentSongId: String? = null,
    isPlaying: Boolean = false,
    onPlaySong: ((Song) -> Unit)? = null,
    onMoreClick: ((Song) -> Unit)? = null,
    onAlbumClick: (String) -> Unit = {},
    onArtistClick: (String) -> Unit = {},
    onPlaylistClick: (String) -> Unit = {},
    userAvatarUrl: String = "",
    onAvatarClick: (() -> Unit)? = null,
    resetTrigger: Int = 0,
    onOpenOffline: () -> Unit = {},
    onOpenMusicDna: () -> Unit = {},
    onAddToQueue: ((Song) -> Unit)? = null
) {
    val listState = rememberLazyListState()
    val playbackEnvironment = LocalSongPlaybackEnvironment.current
    val playbackActions = LocalSongPlaybackActions.current
    LaunchedEffect(resetTrigger) {
        if (resetTrigger > 0) {
            listState.animateScrollToItem(0)
        }
    }
    val recommendedSongs = remember(state.songs, state.personalizationSignals) {
        HomePersonalization.selectPersonalizedSongs(
            songs = state.songs,
            signals = state.personalizationSignals,
            limit = MAX_LATEST_SONGS
        )
    }
    val featuredPlaylists = remember(
        state.playlists,
        state.songs,
        state.artists,
        state.personalizationSignals
    ) {
        HomePersonalization.selectPersonalizedPlaylists(
            playlists = state.playlists,
            songs = state.songs,
            artists = state.artists,
            signals = state.personalizationSignals,
            limit = MAX_FEATURED_ITEMS
        )
    }
    val featuredAlbums = remember(state.albums, state.songs, state.personalizationSignals) {
        HomePersonalization.selectPersonalizedAlbums(
            albums = state.albums,
            songs = state.songs,
            signals = state.personalizationSignals,
            limit = MAX_FEATURED_ALBUMS
        )
    }
    val allAlbumsSorted = remember(state.albums, state.songs, state.personalizationSignals) {
        HomePersonalization.selectPersonalizedAlbums(
            albums = state.albums,
            songs = state.songs,
            signals = state.personalizationSignals,
            limit = state.albums.size.coerceAtLeast(1)
        )
    }
    val featuredArtists = remember(state.artists, state.songs, state.personalizationSignals) {
        HomePersonalization.selectPersonalizedArtists(
            artists = state.artists,
            songs = state.songs,
            signals = state.personalizationSignals,
            limit = MAX_FEATURED_ITEMS
        )
    }
    var showAllAlbumsSheet by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Background)) {
        GrandSoniqHeader(
            title = stringResource(R.string.home_title),
            modifier = Modifier.align(Alignment.CenterHorizontally),
            avatar = {
                GrandSoniqArtwork(
                    url = userAvatarUrl,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (onAvatarClick != null) Modifier.clickable(onClick = onAvatarClick) else Modifier),
                    shape = CircleShape,
                    fallbackIcon = Icons.Rounded.Person,
                    iconSizeFraction = 0.55f
                )
            }
        )
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            if (state.isLoading && !state.hasAnyContent) {
                item {
                    HomeLoadingSkeleton(sidePadding = SidePadding)
                }
            } else if (state.isOfflineEmpty) {
                item {
                    OfflineEmptyState(
                        onOpenDownloads = onOpenOffline,
                        onRetry = onRetry,
                        title = "Bạn đang ngoại tuyến",
                        subtitle = "Kết nối mạng để tải Trang chủ, hoặc mở ngay các bài hát bạn đã tải về máy."
                    )
                }
            } else if (state.errorMessage != null && !state.hasAnyContent) {
                item {
                    ErrorStateView(
                        message = state.errorMessage,
                        onRetry = onRetry,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else if (!state.isLoading && !state.isOfflineEmpty &&
                state.errorMessage == null && !state.hasAnyContent
            ) {
                item {
                    Text(
                        "Chưa có bài hát, album hoặc nghệ sĩ.",
                        Modifier.padding(horizontal = SidePadding),
                        color = Muted
                    )
                }
            }
            if (state.hasAnyContent && !state.isOfflineEmpty) {
                item {
                    WeeklyMusicDnaBanner(
                        dna = state.musicDnaSummary,
                        onClick = onOpenMusicDna
                    )
                }
            }
            if (recommendedSongs.isNotEmpty()) {
                val songSectionTitle = if (state.personalizationSignals.hasSignals) {
                    "Gợi ý cho bạn"
                } else {
                    "Bắt đầu nghe"
                }
                item {
                    HomeSection(songSectionTitle) {
                        items(recommendedSongs.chunked(3)) { songs ->
                            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                songs.forEach { song ->
                                    val downloaded = song.id in state.downloadedSongIds
                                    if (onAddToQueue != null) {
                                        SwipeToQueueRow(
                                            onSwipeToQueue = { onAddToQueue(song) },
                                            modifier = Modifier.width(310.dp)
                                        ) {
                                            SongTile(
                                                song = song,
                                                current = currentSongId == song.id,
                                                isPlaying = isPlaying,
                                                isDownloaded = downloaded,
                                                onPlaySong = onPlaySong,
                                                onMoreClick = onMoreClick
                                            )
                                        }
                                    } else {
                                        SongTile(
                                            song = song,
                                            current = currentSongId == song.id,
                                            isPlaying = isPlaying,
                                            isDownloaded = downloaded,
                                            onPlaySong = onPlaySong,
                                            onMoreClick = onMoreClick
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (featuredPlaylists.isNotEmpty()) {
                val playlistSectionTitle = if (featuredPlaylists.any { it.matchScore > 0 }) {
                    "Playlist dành cho bạn"
                } else {
                    "Playlist gợi ý"
                }
                item {
                    HomeSection(playlistSectionTitle) {
                        items(featuredPlaylists, key = { it.playlist.id }) { item ->
                            PersonalizedPlaylistCard(
                                item = item,
                                onClick = { onPlaylistClick(item.playlist.id) }
                            )
                        }
                    }
                }
            }
            if (featuredArtists.isNotEmpty()) {
                val artistSectionTitle = if (state.personalizationSignals.preferredArtistIds.isNotEmpty()) {
                    "Nghệ sĩ dành cho bạn"
                } else {
                    "Nghệ sĩ"
                }
                item {
                    HomeSection(artistSectionTitle) {
                        items(featuredArtists, key = { it.id }) { artist ->
                            val isPreferred = artist.id in state.personalizationSignals.preferredArtistIds
                            ArtworkCard(
                                title = artist.name,
                                subtitle = if (isPreferred) "Bạn yêu thích" else "Nghệ sĩ",
                                url = artist.avatarUrl.ifBlank { artist.coverUrl },
                                round = true,
                                fallbackIcon = Icons.Rounded.Person,
                                onClick = { onArtistClick(artist.id) }
                            )
                        }
                    }
                }
            }
            if (featuredAlbums.isNotEmpty()) {
                item {
                    HomeSection(
                        title = "Album nổi bật",
                        actionLabel = if (state.albums.size > 3) "Xem tất cả" else null,
                        onActionClick = { showAllAlbumsSheet = true }
                    ) {
                        items(featuredAlbums, key = { it.id }) { album ->
                            HomeAlbumCard(
                                album = album,
                                onClick = { onAlbumClick(album.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAllAlbumsSheet && allAlbumsSorted.isNotEmpty()) {
        AllAlbumsBottomSheet(
            albums = allAlbumsSorted,
            onDismiss = { showAllAlbumsSheet = false },
            onAlbumClick = { albumId ->
                showAllAlbumsSheet = false
                onAlbumClick(albumId)
            }
        )
    }
}

@Composable
private fun WeeklyMusicDnaBanner(
    dna: WeeklyMusicDna?,
    onClick: () -> Unit
) {
    val topArtistName = dna?.topArtist?.artistName?.takeIf { it.isNotBlank() }
    val minutes = dna?.totalMinutes ?: 0L
    val subtitle = when {
        dna == null || !dna.hasData -> "Khám phá top nghệ sĩ, bài hát và thời lượng nghe trong tuần"
        topArtistName != null && minutes > 0L ->
            "$minutes phút tuần này · Nghe nhiều: $topArtistName"
        topArtistName != null ->
            "Tuần này: ${dna.totalPlays} lượt nghe · Nổi bật: $topArtistName"
        else ->
            "${dna.totalPlays} lượt nghe tuần này · Chạm để xem Story"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SidePadding)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(Color(0xFF23301A), Panel)
                )
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = Accent,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "Music DNA Tuần",
                color = Accent,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                color = Foreground,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = "Xem Music DNA",
            tint = Accent
        )
    }
}

@Composable
private fun PersonalizedPlaylistCard(
    item: PersonalizedPlaylistItem,
    onClick: () -> Unit
) {
    val playlist = item.playlist
    val owner = playlist.ownerName.ifBlank { "GrandSoniq" }
    val countLabel = if (item.songCount > 0) "${item.songCount} bài" else "Playlist"
    val subtitle = item.matchReason ?: "$owner · $countLabel"

    Column(
        modifier = Modifier
            .width(152.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(152.dp)
                .clip(RoundedCornerShape(10.dp))
        ) {
            Artwork(
                url = item.displayCoverUrl,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(10.dp),
                fallbackIcon = Icons.AutoMirrored.Rounded.QueueMusic
            )
            if (item.matchScore > 0) {
                Surface(
                    color = Background.copy(alpha = 0.82f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "Hợp gu bạn",
                        color = Accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
        Column(modifier = Modifier.padding(top = 7.dp)) {
            MediaText(
                title = playlist.name,
                subtitle = subtitle
            )
        }
    }
}

internal fun selectFeaturedPlaylists(
    playlists: List<Playlist>,
    limit: Int = MAX_FEATURED_ITEMS
): List<Playlist> = HomePersonalization.selectPersonalizedPlaylists(
    playlists = playlists,
    songs = emptyList(),
    artists = emptyList(),
    signals = HomePersonalizationSignals(),
    limit = limit
).map { it.playlist }

@Composable
private fun HomeSection(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    content: LazyListScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SidePadding),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title,
                Modifier.semantics { heading() },
                color = Foreground,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (!actionLabel.isNullOrBlank() && onActionClick != null) {
                TextButton(
                    onClick = onActionClick,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = actionLabel,
                        color = Accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = SidePadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
private fun HomeAlbumCard(
    album: Album,
    onClick: () -> Unit
) {
    val year = remember(album.releaseDate) { DateTimeUtils.formatYear(album.releaseDate) }
    val trackCountText = if (album.songIds.isNotEmpty()) "${album.songIds.size} bài hát" else "Album"
    val subtitle = listOf(album.artistName, trackCountText, year)
        .filter { it.isNotBlank() }
        .joinToString(" · ")

    Column(
        modifier = Modifier
            .width(156.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(156.dp)
                .clip(RoundedCornerShape(10.dp))
        ) {
            Artwork(
                url = album.coverUrl,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(10.dp),
                fallbackIcon = Icons.Rounded.Album
            )
            if (year.isNotBlank()) {
                Surface(
                    color = Background.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                ) {
                    Text(
                        text = year,
                        color = Accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Column(modifier = Modifier.padding(top = 7.dp)) {
            MediaText(
                title = album.title,
                subtitle = subtitle
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AllAlbumsBottomSheet(
    albums: List<Album>,
    onDismiss: () -> Unit,
    onAlbumClick: (String) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        contentColor = Foreground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp)
        ) {
            Text(
                text = "Tất cả Album (${albums.size})",
                color = Foreground,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )
            HorizontalDivider(
                color = Divider,
                modifier = Modifier.padding(vertical = 6.dp)
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(albums, key = { it.id }) { album ->
                    val year = DateTimeUtils.formatYear(album.releaseDate)
                    val trackLabel = if (album.songIds.isNotEmpty()) "${album.songIds.size} bài hát" else "Album"
                    val meta = listOf(album.artistName, trackLabel, year)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAlbumClick(album.id) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Artwork(
                            url = album.coverUrl,
                            modifier = Modifier.size(54.dp),
                            shape = RoundedCornerShape(8.dp),
                            fallbackIcon = Icons.Rounded.Album
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = album.title,
                                color = Foreground,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = meta,
                                color = Muted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = Muted
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun SongTile(
    song: Song,
    current: Boolean,
    isPlaying: Boolean,
    isDownloaded: Boolean = false,
    onPlaySong: ((Song) -> Unit)?,
    onMoreClick: ((Song) -> Unit)? = null
) {
    val playing = current && isPlaying
    val titleColor by animateColorAsState(if (current) Accent else Color.White, label = "Song title")
    val playbackDescription = stringResource(if (playing) R.string.home_now_playing else R.string.home_paused)
    val availability = songPlaybackAvailability(song, isDownloaded)
    val effectiveAvailability = availability
    val playClick = songPlaybackAvailabilityClick(song, isDownloaded) { onPlaySong?.invoke(song) }
    val clickModifier = if (onPlaySong != null || effectiveAvailability != SongPlaybackAvailability.AVAILABLE) {
        Modifier.clickable(onClick = playClick)
    } else Modifier
    val moreModifier = if (onMoreClick != null) {
        Modifier
            .clip(CircleShape)
            .clickable { onMoreClick(song) }
            .padding(4.dp)
    } else {
        Modifier
    }

    Row(
        Modifier.width(310.dp).clip(RoundedCornerShape(10.dp)).background(Panel)
            .then(clickModifier)
            .semantics { if (current) stateDescription = playbackDescription }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Artwork(
            url = song.coverUrl,
            modifier = Modifier.size(48.dp).alpha(if (effectiveAvailability == SongPlaybackAvailability.AVAILABLE) 1f else 0.45f),
            shape = RoundedCornerShape(7.dp),
            fallbackIcon = Icons.Rounded.MusicNote
        )
        Box(Modifier.weight(1f).alpha(if (effectiveAvailability == SongPlaybackAvailability.AVAILABLE) 1f else 0.45f)) {
            MediaText(song.title, song.artistName, titleColor, isDownloaded = isDownloaded)
        }
        SongPlaybackStatusIcon(effectiveAvailability)
        Box(modifier = moreModifier) {
            PlaybackIndicator(playing)
        }
    }
}

@Composable
private fun PlaybackIndicator(playing: Boolean) {
    val transition = updateTransition(playing, label = "Playback icon")
    val equalizerAlpha by transition.animateFloat(
        transitionSpec = { tween(durationMillis = 220) },
        label = "Equalizer alpha"
    ) { if (it) 1f else 0f }

    Box(
        modifier = Modifier
            .size(24.dp)
            .clipToBounds(),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Filled.MoreHoriz,
            contentDescription = null,
            tint = Muted,
            modifier = Modifier.graphicsLayer { alpha = 1f - equalizerAlpha }
        )
        if (transition.currentState || transition.targetState) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        alpha = equalizerAlpha
                        scaleY = 0.65f + 0.35f * equalizerAlpha
                    },
                contentAlignment = Alignment.Center
            ) {
                EqualizerWaveBars(
                    isAnimating = playing,
                    color = Accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ArtworkCard(
    title: String,
    subtitle: String,
    url: String,
    round: Boolean = false,
    fallbackIcon: ImageVector = Icons.Rounded.MusicNote,
    isPlayable: Boolean = true,
    onClick: () -> Unit = {}
) {
    val size = if (round) 128.dp else 148.dp
    Column(
        Modifier
            .width(size)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .alpha(if (isPlayable) 1f else 0.45f),
        horizontalAlignment = if (round) Alignment.CenterHorizontally else Alignment.Start
    ) {
        Artwork(
            url = url,
            modifier = Modifier.size(size),
            shape = if (round) CircleShape else RoundedCornerShape(8.dp),
            fallbackIcon = fallbackIcon
        )
        Column(
            Modifier.padding(top = 6.dp),
            horizontalAlignment = if (round) Alignment.CenterHorizontally else Alignment.Start
        ) {
            MediaText(
                title,
                subtitle,
                horizontalAlignment = if (round) Alignment.CenterHorizontally else Alignment.Start
            )
        }
    }
}

@Composable
internal fun Artwork(
    url: String,
    modifier: Modifier,
    shape: Shape,
    fallbackIcon: ImageVector = Icons.Rounded.MusicNote
) {
    Box(modifier.clip(shape).background(ArtworkBackground), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = fallbackIcon,
            contentDescription = null,
            tint = Muted,
            modifier = Modifier.size(28.dp)
        )
        if (url.isNotBlank()) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

@Composable
private fun MediaText(
    title: String,
    subtitle: String,
    titleColor: Color = Foreground,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    isDownloaded: Boolean = false
) {
    Column(horizontalAlignment = horizontalAlignment) {
        Text(
            title,
            color = titleColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle.isNotBlank() || isDownloaded) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (isDownloaded) {
                    Box(
                        modifier = Modifier
                            .size(13.dp)
                            .clip(CircleShape)
                            .background(Accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ArrowDownward,
                            contentDescription = "Đã tải",
                            tint = Background,
                            modifier = Modifier.size(9.dp)
                        )
                    }
                }
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        color = Muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF101311, heightDp = 820)
@Composable
private fun HomeScreenPreview() {
    val sampleSongs = listOf(
        Song(id = "s1", title = "Sau cơn mưa", artistName = "An Nhiên", genre = "Indie"),
        Song(id = "s2", title = "Đèn phố", artistName = "Hải Nam", genre = "Ballad"),
        Song(id = "s3", title = "Một ngày nhẹ tênh", artistName = "Mây Xanh", genre = "Lofi")
    )
    val sampleState = HomeUiState(
        isLoading = false,
        songs = sampleSongs,
        playlists = listOf(
            Playlist(
                id = "pl_1",
                name = "Đường về nhà",
                ownerName = "GrandSoniq",
                category = "mood",
                isPublic = true,
                songIds = List(14) { "s$it" }
            )
        ),
        albums = listOf(
            Album(
                id = "alb_1",
                title = "Sau Cơn Mưa",
                artistName = "An Nhiên",
                songIds = listOf("s1", "s2", "s3"),
                releaseDate = 1_715_000_000_000L
            ),
            Album(
                id = "alb_2",
                title = "Sky Tour",
                artistName = "Sơn Tùng M-TP",
                songIds = listOf("s1", "s2", "s3", "s4", "s5"),
                releaseDate = 1_685_000_000_000L
            )
        ),
        artists = listOf(
            Artist(id = "art_1", name = "An Nhiên", isVerified = true)
        )
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(modifier = Modifier.fillMaxSize().background(Background)) {
            Box(modifier = Modifier.weight(1f)) {
                HomeScreen(
                    state = sampleState,
                    onRetry = {},
                    currentSongId = "s1",
                    isPlaying = true
                )
            }
            MiniPlayerBar(
                song = sampleSongs.first(),
                isPlaying = true,
                progress = 0.3f,
                onTogglePlayPause = {},
                onNext = {},
                onClick = {}
            )
            GrandSoniqBottomNavBar(selectedTab = MainNavTab.HOME, onTabSelected = {})
        }
    }
}
