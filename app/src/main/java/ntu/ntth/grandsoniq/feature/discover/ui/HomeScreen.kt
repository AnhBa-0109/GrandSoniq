package ntu.ntth.grandsoniq.feature.discover.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.text.style.TextAlign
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
import ntu.ntth.grandsoniq.core.ui.EqualizerWaveBars
import ntu.ntth.grandsoniq.core.ui.ErrorStateView
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.GrandSoniqBottomNavBar
import ntu.ntth.grandsoniq.core.ui.GrandSoniqHeader
import ntu.ntth.grandsoniq.core.ui.GrandSoniqSnackbarHost
import ntu.ntth.grandsoniq.core.ui.HomeLoadingSkeleton
import ntu.ntth.grandsoniq.core.ui.MainNavTab
import ntu.ntth.grandsoniq.core.ui.MiniPlayerBar
import ntu.ntth.grandsoniq.core.ui.OfflineEmptyState
import ntu.ntth.grandsoniq.core.ui.SongSkeleton
import ntu.ntth.grandsoniq.core.ui.SwipeToQueueRow
import ntu.ntth.grandsoniq.core.ui.showQueueAddedSnackbar
import ntu.ntth.grandsoniq.feature.discover.viewmodel.HomeUiState
import ntu.ntth.grandsoniq.feature.player.service.QueueAddResult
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
    onOfflineSongBlocked: ((Song) -> Unit)? = null,
    onOpenGenreTop50: (genreId: String, genreName: String) -> Unit = { _, _ -> },
    onDismissGenreTop50: () -> Unit = {},
    onPlayGenreQueue: ((Song, List<Song>) -> Unit)? = null,
    onAddToQueue: ((Song) -> Unit)? = null,
    onEnqueueSong: ((Song) -> QueueAddResult)? = null,
    onUndoEnqueue: ((String) -> Unit)? = null
) {
    val listState = rememberLazyListState()
    LaunchedEffect(resetTrigger) {
        if (resetTrigger > 0) {
            listState.animateScrollToItem(0)
        }
    }
    val latestSongs = remember(state.songs) { selectLatestSongs(state.songs) }
    val featuredPlaylists = remember(state.playlists) { selectFeaturedPlaylists(state.playlists) }
    val featuredAlbums = remember(state.albums) { selectFeaturedAlbums(state.albums, limit = MAX_FEATURED_ALBUMS) }
    val allAlbumsSorted = remember(state.albums) { selectFeaturedAlbums(state.albums, limit = state.albums.size.coerceAtLeast(1)) }
    val featuredArtists = remember(state.artists, state.songs) {
        selectFeaturedArtists(state.artists, state.songs)
    }
    val featuredGenres = remember(state.songs) { selectFeaturedGenreSongs(state.songs) }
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
            contentPadding = PaddingValues(top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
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
            if (latestSongs.isNotEmpty()) {
                item {
                    HomeSection("Bắt đầu nghe") {
                        items(latestSongs.chunked(3)) { songs ->
                            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                songs.forEach { song ->
                                    val downloaded = song.id in state.downloadedSongIds
                                    val playable = !state.isOfflineMode || downloaded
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
                                                isPlayable = playable,
                                                onPlaySong = onPlaySong,
                                                onOfflineSongBlocked = onOfflineSongBlocked,
                                                onMoreClick = onMoreClick
                                            )
                                        }
                                    } else {
                                        SongTile(
                                            song = song,
                                            current = currentSongId == song.id,
                                            isPlaying = isPlaying,
                                            isDownloaded = downloaded,
                                            isPlayable = playable,
                                            onPlaySong = onPlaySong,
                                            onOfflineSongBlocked = onOfflineSongBlocked,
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
                item {
                    HomeSection("Playlist gợi ý") {
                        items(featuredPlaylists, key = { it.id }) { playlist ->
                            ArtworkCard(
                                title = playlist.name,
                                subtitle = listOf(playlist.ownerName, "${playlist.songIds.size} bài")
                                    .filter(String::isNotBlank).joinToString(" · "),
                                url = playlist.coverUrl,
                                fallbackIcon = Icons.AutoMirrored.Rounded.QueueMusic,
                                onClick = { onPlaylistClick(playlist.id) }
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
            if (featuredArtists.isNotEmpty()) {
                item {
                    HomeSection("Nghệ sĩ") {
                        items(featuredArtists, key = { it.id }) { artist ->
                            ArtworkCard(
                                title = artist.name,
                                subtitle = "Nghệ sĩ",
                                url = artist.avatarUrl,
                                round = true,
                                fallbackIcon = Icons.Rounded.Person,
                                onClick = { onArtistClick(artist.id) }
                            )
                        }
                    }
                }
            }
            if (featuredGenres.isNotEmpty()) {
                item {
                    HomeSection("Khám phá các thể loại") {
                        items(featuredGenres, key = { it.genre.trim() }) { song ->
                            ArtworkCard(
                                title = song.genre.trim(),
                                subtitle = "Top 50 tiêu biểu",
                                url = song.coverUrl,
                                fallbackIcon = Icons.Rounded.MusicNote,
                                onClick = {
                                    onOpenGenreTop50(song.genreID, song.genre.trim())
                                }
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

    state.selectedGenreTitle?.let { genreTitle ->
        TopGenreSongsBottomSheet(
            genreTitle = genreTitle,
            songs = state.selectedGenreSongs,
            isLoading = state.isLoadingGenreSongs,
            currentSongId = currentSongId,
            isPlaying = isPlaying,
            isOfflineMode = state.isOfflineMode,
            downloadedSongIds = state.downloadedSongIds,
            onDismiss = onDismissGenreTop50,
            onSongClick = { song ->
                val playable = !state.isOfflineMode || song.id in state.downloadedSongIds
                if (!playable && onOfflineSongBlocked != null) {
                    onOfflineSongBlocked(song)
                } else {
                    if (onPlayGenreQueue != null) {
                        onPlayGenreQueue(song, state.selectedGenreSongs)
                    } else {
                        onPlaySong?.invoke(song)
                    }
                }
            },
            onPlayAll = { shuffle ->
                val songs = state.selectedGenreSongs
                if (songs.isNotEmpty()) {
                    val queue = if (shuffle) songs.shuffled() else songs
                    val playableFirst = queue.firstOrNull { !state.isOfflineMode || it.id in state.downloadedSongIds }
                    if (playableFirst == null) {
                        onOfflineSongBlocked?.invoke(queue.first())
                    } else if (onPlayGenreQueue != null) {
                        onPlayGenreQueue(playableFirst, queue)
                    } else {
                        onPlaySong?.invoke(playableFirst)
                    }
                }
            },
            onMoreClick = onMoreClick,
            onEnqueueSong = onEnqueueSong,
            onUndoEnqueue = onUndoEnqueue
        )
    }
}

internal fun selectLatestSongs(songs: List<Song>, limit: Int = MAX_LATEST_SONGS): List<Song> =
    songs.sortedByDescending { it.createdAt }.take(limit)

internal fun selectFeaturedPlaylists(
    playlists: List<Playlist>,
    limit: Int = MAX_FEATURED_ITEMS
): List<Playlist> =
    playlists
        .filter { it.isCuratedForHome }
        .sortedWith(
            compareByDescending<Playlist> { it.songIds.isNotEmpty() }
                .thenByDescending { it.coverUrl.isNotBlank() }
                .thenByDescending { it.songIds.size }
                .thenByDescending { it.createdAt }
        )
        .take(limit)

internal fun selectFeaturedAlbums(
    albums: List<Album>,
    limit: Int = MAX_FEATURED_ITEMS
): List<Album> =
    albums
        .sortedWith(
            compareByDescending<Album> { it.songIds.isNotEmpty() }
                .thenByDescending { it.coverUrl.isNotBlank() }
                .thenByDescending { it.songIds.size }
                .thenByDescending { it.releaseDate }
        )
        .take(limit)

internal fun selectFeaturedArtists(
    artists: List<Artist>,
    songs: List<Song>,
    limit: Int = MAX_FEATURED_ITEMS
): List<Artist> {
    val songCountByArtistId = buildMap<String, Int> {
        songs.forEach { song ->
            song.resolvedArtistIds().forEach { artistId ->
                put(artistId, (get(artistId) ?: 0) + 1)
            }
        }
    }
    return artists
        .sortedWith(
            compareByDescending<Artist> { it.isVerified }
                .thenByDescending { it.followerCount }
                .thenByDescending { songCountByArtistId[it.id] ?: 0 }
                .thenByDescending { it.avatarUrl.isNotBlank() }
        )
        .take(limit)
}

internal fun selectFeaturedGenreSongs(
    songs: List<Song>,
    limit: Int = MAX_FEATURED_ITEMS
): List<Song> =
    songs
        .filter { it.genre.isNotBlank() }
        .groupBy { it.genre.trim() }
        .values
        .sortedByDescending { it.size }
        .take(limit)
        .mapNotNull { songsInGenre ->
            songsInGenre.sortedWith(
                compareByDescending<Song> { it.coverUrl.isNotBlank() }
                    .thenByDescending { it.playCount }
                    .thenByDescending { it.createdAt }
            ).firstOrNull()
        }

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopGenreSongsBottomSheet(
    genreTitle: String,
    songs: List<Song>,
    isLoading: Boolean,
    currentSongId: String?,
    isPlaying: Boolean,
    isOfflineMode: Boolean,
    downloadedSongIds: Set<String>,
    onDismiss: () -> Unit,
    onSongClick: (Song) -> Unit,
    onPlayAll: (shuffle: Boolean) -> Unit,
    onMoreClick: ((Song) -> Unit)? = null,
    onEnqueueSong: ((Song) -> QueueAddResult)? = null,
    onUndoEnqueue: ((String) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetSnackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Panel,
        contentColor = Foreground
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Top 50 $genreTitle",
                    color = Foreground,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${songs.size} bài hát tiêu biểu",
                    color = Muted,
                    fontSize = 13.sp
                )
            }

            if (songs.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onPlayAll(false) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Accent,
                            contentColor = Background
                        )
                    ) {
                        Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Nghe tất cả", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = { onPlayAll(true) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Divider),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Foreground)
                    ) {
                        Icon(Icons.Filled.Shuffle, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ngẫu nhiên", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }

            if (isLoading && songs.isNotEmpty()) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    color = Accent,
                    trackColor = Divider
                )
            }

            HorizontalDivider(
                color = Divider,
                modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
            )

            if (isLoading && songs.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    repeat(5) {
                        SongSkeleton(
                            modifier = Modifier.fillMaxWidth(),
                            artworkSize = 46.dp,
                            showTrailing = true
                        )
                    }
                }
            } else if (songs.isEmpty() && !isLoading) {
                Text(
                    text = "Chưa có bài hát nào thuộc thể loại $genreTitle.",
                    color = Muted,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                        val downloaded = song.id in downloadedSongIds
                        val playable = !isOfflineMode || downloaded
                        val current = currentSongId == song.id
                        val rowContent: @Composable () -> Unit = {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSongClick(song) }
                                    .alpha(if (playable) 1f else 0.45f)
                                    .padding(horizontal = 20.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    color = if (index < 3) Accent else Muted,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(24.dp)
                                )
                                Artwork(
                                    url = song.coverUrl,
                                    modifier = Modifier.size(48.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    fallbackIcon = Icons.Rounded.MusicNote
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    MediaText(
                                        title = song.title,
                                        subtitle = listOf(
                                            song.artistName,
                                            if (song.playCount > 0) "${DateTimeUtils.formatFollowerCount(song.playCount)} lượt nghe" else ""
                                        ).filter { it.isNotBlank() }.joinToString(" · "),
                                        titleColor = if (current) Accent else Foreground,
                                        isDownloaded = downloaded
                                    )
                                }
                                if (current && isPlaying) {
                                    PlaybackIndicator(playing = true)
                                } else if (onMoreClick != null) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { onMoreClick(song) }
                                            .padding(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.MoreHoriz,
                                            contentDescription = "Tùy chọn bài hát",
                                            tint = Muted,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (onEnqueueSong != null) {
                            SwipeToQueueRow(
                                onSwipeToQueue = {
                                    val result = onEnqueueSong(song)
                                    coroutineScope.launch {
                                        showQueueAddedSnackbar(sheetSnackbarHostState, song, result) {
                                            onUndoEnqueue?.invoke(song.id)
                                        }
                                    }
                                }
                            ) {
                                rowContent()
                            }
                        } else {
                            rowContent()
                        }
                    }
                }
            }
        }
        GrandSoniqSnackbarHost(
            hostState = sheetSnackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        )
        }
    }
}

@Composable
private fun SongTile(
    song: Song,
    current: Boolean,
    isPlaying: Boolean,
    isDownloaded: Boolean = false,
    isPlayable: Boolean = true,
    onPlaySong: ((Song) -> Unit)?,
    onOfflineSongBlocked: ((Song) -> Unit)? = null,
    onMoreClick: ((Song) -> Unit)? = null
) {
    val playing = current && isPlaying
    val titleColor by animateColorAsState(if (current) Accent else Color.White, label = "Song title")
    val playbackDescription = stringResource(if (playing) R.string.home_now_playing else R.string.home_paused)
    val effectivePlayHandler = if (!isPlayable && onOfflineSongBlocked != null) {
        onOfflineSongBlocked
    } else {
        onPlaySong
    }
    val clickModifier = if (effectivePlayHandler != null) Modifier.clickable { effectivePlayHandler(song) } else Modifier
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
            modifier = Modifier.size(48.dp).alpha(if (isPlayable) 1f else 0.45f),
            shape = RoundedCornerShape(7.dp),
            fallbackIcon = Icons.Rounded.MusicNote
        )
        Box(Modifier.weight(1f).alpha(if (isPlayable) 1f else 0.45f)) {
            MediaText(song.title, song.artistName, titleColor, isDownloaded = isDownloaded)
        }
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
