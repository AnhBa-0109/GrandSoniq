package ntu.ntth.grandsoniq.feature.discover.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.BrowseEmptyState
import ntu.ntth.grandsoniq.core.ui.BrowseSectionHeader
import ntu.ntth.grandsoniq.core.ui.DiscoverGenresSkeleton
import ntu.ntth.grandsoniq.core.ui.DiscoverReleasesSkeleton
import ntu.ntth.grandsoniq.core.ui.DiscoverSongListSkeleton
import ntu.ntth.grandsoniq.core.ui.ErrorStateView
import ntu.ntth.grandsoniq.core.ui.GrandSoniqHeader
import ntu.ntth.grandsoniq.core.ui.GrandSoniqTabLayout
import ntu.ntth.grandsoniq.core.ui.LocalSongPlaybackActions
import ntu.ntth.grandsoniq.core.ui.LocalSongPlaybackEnvironment
import ntu.ntth.grandsoniq.core.ui.OfflineEmptyState
import ntu.ntth.grandsoniq.core.ui.SongPlaybackAvailability
import ntu.ntth.grandsoniq.core.ui.SongPlaybackStatusIcon
import ntu.ntth.grandsoniq.core.ui.SongSwipeOptionsRow
import ntu.ntth.grandsoniq.core.ui.browseSurface
import ntu.ntth.grandsoniq.core.ui.dispatchSongPlaybackAction
import ntu.ntth.grandsoniq.core.ui.homeScrollBlur
import ntu.ntth.grandsoniq.core.ui.rememberCoverColor
import ntu.ntth.grandsoniq.core.ui.rememberSongLongPressFeedback
import ntu.ntth.grandsoniq.core.ui.resolveSongPlaybackAvailability
import ntu.ntth.grandsoniq.core.ui.songPlaybackAvailability
import ntu.ntth.grandsoniq.core.ui.songPlaybackAvailabilityClick
import ntu.ntth.grandsoniq.core.ui.songRowInteractive
import ntu.ntth.grandsoniq.feature.discover.viewmodel.DiscoverGenre
import ntu.ntth.grandsoniq.feature.discover.viewmodel.DiscoverList
import ntu.ntth.grandsoniq.feature.discover.viewmodel.DiscoverViewModel
import ntu.ntth.grandsoniq.feature.discover.viewmodel.SearchViewModel
import ntu.ntth.grandsoniq.ui.theme.BrowseDesign
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import ntu.ntth.grandsoniq.ui.theme.HomeDesign
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons

private val Background = BrowseDesign.Background
private val Border = BrowseDesign.Border
private val Foreground = Color.White
private val Muted = BrowseDesign.Muted
private val Accent = BrowseDesign.Lime
private val SidePadding = 20.dp
private val ChartPreviewSize = 2

@Composable
internal fun DiscoverScreen(
    viewModel: DiscoverViewModel,
    onPlaySong: (Song, List<Song>) -> Unit = { _, _ -> },
    onAlbumClick: (String) -> Unit = {},
    onArtistClick: (String) -> Unit = {},
    onPlaylistClick: (String) -> Unit = {},
    userAvatarUrl: String = "",
    onAvatarClick: (() -> Unit)? = null,
    unreadNotificationCount: Int = 0,
    onNotificationsClick: (() -> Unit)? = null,
    resetTrigger: Int = 0,
    onOpenOffline: () -> Unit = {},
    openRecognitionTrigger: Int = 0,
    onOpenPlayer: () -> Unit = {},
    onAddToQueue: ((Song) -> Unit)? = null,
    onToggleFavorite: ((Song) -> Unit)? = null
) {
    var showChart by rememberSaveable { mutableStateOf(false) }
    var genreId by rememberSaveable { mutableStateOf<String?>(null) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var showRecognitionSheet by remember { mutableStateOf(false) }
    var autoStartRecognition by remember { mutableStateOf(false) }
    val searchViewModel: SearchViewModel = hiltViewModel()
    val overviewScroll = rememberLazyListState()
    val selectedGenre = viewModel.genres.items.firstOrNull { it.id == genreId }
    val showDetail = showChart || selectedGenre != null
    val closeDetail = {
        showChart = false
        genreId = null
    }
    LaunchedEffect(resetTrigger) {
        if (resetTrigger > 0) {
            showSearch = false
            showRecognitionSheet = false
            closeDetail()
            overviewScroll.animateScrollToItem(0)
        }
    }
    LaunchedEffect(openRecognitionTrigger) {
        if (openRecognitionTrigger > 0) {
            showSearch = false
            closeDetail()
            autoStartRecognition = true
            showRecognitionSheet = true
        }
    }
    val playbackEnvironment = LocalSongPlaybackEnvironment.current
    val playbackActions = LocalSongPlaybackActions.current
    val handleToggleFavorite: (Song) -> Unit = { song ->
        onToggleFavorite?.invoke(song) ?: viewModel.toggleFavorite(song)
    }
    val handleSongTap: (Song, List<Song>) -> Unit = { song, queue ->
        dispatchSongPlaybackAction(
            resolveSongPlaybackAvailability(
                isOnline = playbackEnvironment.isOnline,
                isDownloaded = song.id in playbackEnvironment.downloadedSongIds ||
                    song.id in viewModel.downloadedSongIds,
                offlineResult = playbackEnvironment.offlinePlaybackAccess?.result
            ),
            playbackActions
        ) { onPlaySong(song, queue) }
    }

    BackHandler(enabled = showSearch) { showSearch = false }
    BackHandler(enabled = !showSearch && showDetail, onBack = closeDetail)
    LaunchedEffect(selectedGenre?.id) {
        if (selectedGenre != null && viewModel.genreSongsId != selectedGenre.id) {
            viewModel.loadGenre(selectedGenre.id)
        }
    }

    Box(
        Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxSize().then(
                if (showSearch || showDetail) Modifier.padding(bottom = HomeDesign.DockContentPadding)
                else Modifier
            )
        ) {
            if (showSearch) {
                SearchScreen(
                    viewModel = searchViewModel,
                    onBack = { showSearch = false },
                    onSongClick = { song ->
                        handleSongTap(song, listOf(song))
                    },
                    onArtistClick = { artist ->
                        onArtistClick(artist.id)
                    },
                    onAlbumClick = { album ->
                        onAlbumClick(album.id)
                    },
                    onPlaylistClick = { playlist ->
                        onPlaylistClick(playlist.id)
                    },
                    onLocalSongClick = { localSong ->
                        val mappedSong = Song(
                            id = "local_${localSong.localId.ifBlank { localSong.title.hashCode().toString() }}",
                            title = localSong.title,
                            artistName = localSong.artistName,
                            audioUrl = localSong.filePath,
                            duration = localSong.durationMs
                        )
                        onPlaySong(mappedSong, listOf(mappedSong))
                    },
                    onAddToQueue = onAddToQueue

                )
            } else if (showDetail) {
                val state = when {
                    selectedGenre == null -> viewModel.chart
                    viewModel.genreSongsId == selectedGenre.id -> viewModel.genreSongs
                    else -> DiscoverList<Song>()
                }
                val sortedItems = remember(state.items, selectedGenre?.id) {
                    if (selectedGenre != null) {
                        state.items
                            .sortedWith(compareByDescending<Song> { it.playCount }.thenByDescending { it.createdAt })
                            .take(50)
                    } else {
                        state.items
                    }
                }
                SongListDetail(
                    title = if (selectedGenre != null) {
                        stringResource(R.string.discover_top_50_genre, selectedGenre.name)
                    } else {
                        stringResource(R.string.discover_chart)
                    },
                    subtitle = if (selectedGenre != null) {
                        stringResource(R.string.discover_featured_songs_count, sortedItems.size)
                    } else {
                        null
                    },
                    state = state.copy(items = sortedItems),
                    ranked = showChart || selectedGenre != null,
                    isOfflineMode = viewModel.isOfflineMode,
                    downloadedSongIds = viewModel.downloadedSongIds,
                    favoriteSongIds = viewModel.favoriteSongIds,
                    onBack = closeDetail,
                    onRetry = {
                        if (selectedGenre == null) viewModel.loadChart()
                        else viewModel.loadGenre(selectedGenre.id)
                    },
                    onOpenOffline = onOpenOffline,
                    onSongClick = { song -> handleSongTap(song, listOf(song)) },
                    onAddToQueue = onAddToQueue,
                    onToggleFavorite = handleToggleFavorite,
                    modifier = Modifier.weight(1f)
                )
            } else {
                GrandSoniqTabLayout(
                    header = {
                        GrandSoniqHeader(
                            title = stringResource(R.string.nav_discover),
                            avatarUrl = userAvatarUrl,
                            onAvatarClick = onAvatarClick,
                            browseStyle = true,
                            unreadNotificationCount = unreadNotificationCount,
                            onNotificationsClick = onNotificationsClick
                        )
                    }
                ) { headerHeight ->
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().homeScrollBlur(),
                        state = overviewScroll,
                        contentPadding = PaddingValues(
                            start = 16.dp, end = 16.dp, top = headerHeight + 16.dp,
                            bottom = HomeDesign.DockContentPadding
                        ),
                    ) {
                        item { DiscoverSearchEntry(
                            onSearchClick = { showSearch = true },
                            onVoiceClick = {
                                autoStartRecognition = true
                                showRecognitionSheet = true
                            }
                        ) }
                        item {
                            DiscoverFavoritesSection(
                                favoriteCount = viewModel.favoriteSongIds.size,
                                favoriteSongs = viewModel.favoriteSongs,
                                downloadedSongIds = viewModel.downloadedSongIds,
                                onSongClick = { song ->
                                    handleSongTap(song, viewModel.favoriteSongs.ifEmpty { listOf(song) })
                                },
                                onToggleFavorite = handleToggleFavorite,
                                onAddToQueue = onAddToQueue
                            )
                        }
                        if (viewModel.isOfflineOverviewEmpty) {
                            item {
                                OfflineEmptyState(
                                    onOpenDownloads = onOpenOffline,
                                    onRetry = viewModel::retryAll,
                                    title = stringResource(R.string.discover_offline_title),
                                    subtitle = stringResource(R.string.discover_offline_subtitle),
                                    modifier = Modifier.padding(horizontal = 0.dp)
                                )
                            }
                        } else {
                            item {
                                ChartPreview(
                                    state = viewModel.chart,
                                    downloadedSongIds = viewModel.downloadedSongIds,
                                    favoriteSongIds = viewModel.favoriteSongIds,
                                    onSeeMore = { showChart = true },
                                    onRetry = viewModel::loadChart,
                                    onSongClick = { song -> handleSongTap(song, listOf(song)) },
                                    onAddToQueue = onAddToQueue,
                                    onToggleFavorite = handleToggleFavorite
                                )
                            }
                            item {
                                NewReleases(
                                    state = viewModel.releases,
                                    downloadedSongIds = viewModel.downloadedSongIds,
                                    onRetry = viewModel::loadReleases,
                                    onSongClick = { song -> handleSongTap(song, listOf(song)) }
                                )
                            }
                            item {
                                DiscoverGenreGrid(
                                    state = viewModel.genres,
                                    onRetry = viewModel::loadGenres,
                                    onSelect = { genre ->
                                        viewModel.loadGenre(genre.id)
                                        genreId = genre.id
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    if (showRecognitionSheet) {
        AmbientRecognitionSheet(
            autoStartListening = autoStartRecognition,
            onDismiss = {
                showRecognitionSheet = false
                autoStartRecognition = false
            },
            onOpenPlayer = onOpenPlayer
        )
    }
}

@Composable
private fun DiscoverSearchEntry(
    onSearchClick: () -> Unit,
    onVoiceClick: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 52.dp)
                .browseSurface(CircleShape, BrowseDesign.Surface2)
                .clickable(role = Role.Button, onClick = onSearchClick)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(GrandSoniqIcons.Search, null, tint = Muted, modifier = Modifier.size(24.dp))
            Text(
                stringResource(R.string.discover_search_hint), color = Muted,
                fontSize = 15.sp, lineHeight = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            Modifier.size(52.dp).browseSurface(CircleShape, BrowseDesign.Surface2)
                .clickable(role = Role.Button, onClick = onVoiceClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(GrandSoniqIcons.Mic, stringResource(R.string.discover_recognize), tint = Accent, modifier = Modifier.size(24.dp))
        }
    }
}

private val GenreCardColors = listOf(
    Color(0xFF7D7262),
    Color(0xFF148380),
    Color(0xFFC48B11),
    Color(0xFF183B66),
    Color(0xFF2F363D),
    Color(0xFF7E9A92),
    Color(0xFFC9338F),
    Color(0xFFD13B34),
    Color(0xFF9E3C1A),
    Color(0xFF47203E)
)

@Composable
internal fun DiscoverGenreGrid(
    state: DiscoverList<DiscoverGenre>,
    onRetry: () -> Unit,
    onSelect: (DiscoverGenre) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BrowseSectionHeader(stringResource(R.string.discover_genres), Modifier.padding(start = 4.dp, end = 4.dp, top = 24.dp))
        DiscoverListStatus(
            state = state,
            onRetry = onRetry,
            emptyMessage = R.string.discover_genres_empty,
            errorMessage = R.string.discover_genres_load_failed,
            loadingSkeleton = { DiscoverGenresSkeleton() }
        )
        state.items.chunked(2).forEachIndexed { rowIndex, row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEachIndexed { colIndex, genre ->
                    val paletteIndex = rowIndex * 2 + colIndex
                    val cardColor = GenreCardColors[paletteIndex % GenreCardColors.size]
                    GenreShowcaseCard(
                        genre = genre,
                        backgroundColor = cardColor,
                        onClick = { onSelect(genre) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun GenreShowcaseCard(
    genre: DiscoverGenre,
    backgroundColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val artworkColor = key(genre.coverUrl) { rememberCoverColor(genre.coverUrl, backgroundColor) }
    val accent = remember(artworkColor) {
        var color = artworkColor
        while (color.luminance() > 0.1833f) color = lerp(color, Color.Black, 0.12f)
        color
    }
    Box(
        modifier = modifier.height(104.dp).clip(RoundedCornerShape(18.dp))
            .drawWithCache {
                val brush = Brush.linearGradient(
                    listOf(accent, lerp(accent, Color.Black, 0.45f)),
                    end = Offset(size.width, size.height)
                )
                onDrawBehind { drawRect(brush) }
            }
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        // Ảnh thể loại bo tròn đặt bên phải
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 3.dp)
                .size(72.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            if (genre.coverUrl.isNotBlank()) {
                Artwork(
                    url = genre.coverUrl,
                    modifier = Modifier.fillMaxSize(),
                    shape = CircleShape
                )
            } else {
                Icon(
                    imageVector = GrandSoniqIcons.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        // Tên thể loại màu trắng nổi bật ở góc trên bên trái
        Text(
            text = genre.name,
            color = Color.White,
            fontSize = 15.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 12.dp, top = 12.dp, end = 86.dp)
        )
    }
}

@Composable
private fun DiscoverFavoritesSection(
    favoriteCount: Int,
    favoriteSongs: List<Song>,
    downloadedSongIds: Set<String>,
    onSongClick: (Song) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onAddToQueue: ((Song) -> Unit)? = null
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val previewLimit = 3
    val displayedSongs = if (expanded) favoriteSongs else favoriteSongs.take(previewLimit)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = GrandSoniqIcons.FavoriteFilled,
                    contentDescription = null,
                    tint = Accent,
                    modifier = Modifier.size(18.dp)
                )
                DiscoverHeading(stringResource(R.string.discover_favorites_title))
                Text(
                    text = stringResource(R.string.discover_favorites_count, favoriteCount),
                    color = Background,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Accent)
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
            if (favoriteSongs.size > previewLimit) {
                Text(
                    text = stringResource(
                        if (expanded) R.string.discover_favorites_collapse
                        else R.string.discover_favorites_expand
                    ),
                    color = Accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { expanded = !expanded }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        if (favoriteSongs.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .browseSurface(RoundedCornerShape(18.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = if (favoriteCount > 0) GrandSoniqIcons.FavoriteFilled else GrandSoniqIcons.FavoriteOutline,
                    contentDescription = null,
                    tint = if (favoriteCount > 0) Accent else Muted,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (favoriteCount > 0) {
                        stringResource(R.string.discover_favorites_count, favoriteCount)
                    } else {
                        stringResource(R.string.discover_favorites_empty_hint)
                    },
                    color = if (favoriteCount > 0) Foreground else Muted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .browseSurface(RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                displayedSongs.forEachIndexed { index, song ->
                    if (index > 0) HorizontalDivider(color = Border.copy(alpha = 0.4f))
                    SongSwipeOptionsRow(
                        song = song,
                        onPlayClick = { onSongClick(song) },
                        onAddToQueue = onAddToQueue?.let { addFn -> { addFn(song) } }
                    ) {
                        DiscoverSongRow(
                            song = song,
                            rank = null,
                            isDownloaded = song.id in downloadedSongIds,
                            isFavorite = true,
                            onToggleFavorite = { onToggleFavorite(song) },
                            onClick = { onSongClick(song) },
                            onLongClick = onAddToQueue?.let { addFn -> { addFn(song) } }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartPreview(
    state: DiscoverList<Song>,
    downloadedSongIds: Set<String>,
    favoriteSongIds: Set<String> = emptySet(),
    onSeeMore: () -> Unit,
    onRetry: () -> Unit,
    onSongClick: (Song) -> Unit,
    onAddToQueue: ((Song) -> Unit)? = null,
    onToggleFavorite: ((Song) -> Unit)? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BrowseSectionHeader(
            stringResource(R.string.discover_chart),
            Modifier.padding(start = 4.dp, end = 4.dp, top = 24.dp),
            action = stringResource(R.string.discover_more),
            onAction = onSeeMore
        )
        DiscoverListStatus(
            state = state,
            onRetry = onRetry,
            loadingSkeleton = { DiscoverSongListSkeleton(count = ChartPreviewSize, ranked = true) }
        )
        if (state.items.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().browseSurface(RoundedCornerShape(20.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp)) {
                state.items.take(ChartPreviewSize).forEachIndexed { index, song ->
                    if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 8.dp), color = Border)
                    val row: @Composable () -> Unit = {
                        DiscoverSongRow(
                            song = song,
                            rank = index + 1,
                            isDownloaded = song.id in downloadedSongIds,
                            isFavorite = song.id in favoriteSongIds,
                            onToggleFavorite = onToggleFavorite?.let { favFn -> { favFn(song) } },
                            onClick = { onSongClick(song) },
                            onLongClick = onAddToQueue?.let { addFn -> { addFn(song) } },
                            chartPreview = true
                        )
                    }
                    SongSwipeOptionsRow(
                        song = song,
                        onPlayClick = { onSongClick(song) },
                        onAddToQueue = onAddToQueue?.let { addFn -> { addFn(song) } },
                        content = row
                    )
                }
            }
        }
    }
}

@Composable
private fun NewReleases(
    state: DiscoverList<Song>,
    downloadedSongIds: Set<String>,
    onRetry: () -> Unit,
    onSongClick: (Song) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BrowseSectionHeader(
            stringResource(R.string.discover_releases), Modifier.padding(start = 4.dp, end = 4.dp, top = 24.dp)
        )
        DiscoverListStatus(
            state = state,
            onRetry = onRetry,
            loadingSkeleton = { DiscoverReleasesSkeleton() }
        )
        state.items.chunked(2).forEach { songs ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                songs.forEach { song ->
                    val downloaded = song.id in downloadedSongIds
                    val availability = songPlaybackAvailability(song, downloaded)
                    val playClick = songPlaybackAvailabilityClick(song, downloaded) { onSongClick(song) }
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable(onClick = playClick)
                            .alpha(if (availability == SongPlaybackAvailability.AVAILABLE) 1f else 0.45f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Artwork(song.coverUrl, Modifier.fillMaxWidth().aspectRatio(1f), RoundedCornerShape(18.dp))
                        Text(
                            song.title.ifBlank { song.id }, color = Foreground,
                            fontSize = 15.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (songs.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SongListDetail(
    title: String,
    subtitle: String? = null,
    state: DiscoverList<Song>,
    ranked: Boolean,
    isOfflineMode: Boolean,
    downloadedSongIds: Set<String>,
    favoriteSongIds: Set<String> = emptySet(),
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpenOffline: () -> Unit,
    onSongClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
    onAddToQueue: ((Song) -> Unit)? = null,
    onToggleFavorite: ((Song) -> Unit)? = null
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = SidePadding, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    GrandSoniqIcons.Back,
                    contentDescription = stringResource(R.string.discover_back), tint = Foreground
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                DiscoverHeading(title)
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = Muted,
                        fontSize = 12.sp
                    )
                }
            }
            if (ranked && state.items.isNotEmpty()) {
                Button(
                    onClick = {
                        val firstPlayable = state.items.firstOrNull { !isOfflineMode || it.id in downloadedSongIds }
                            ?: state.items.first()
                        onSongClick(firstPlayable)
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent,
                        contentColor = Background
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(GrandSoniqIcons.Play, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Nghe", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        LazyColumn(contentPadding = PaddingValues(horizontal = SidePadding)) {
            if (state.items.isEmpty()) {
                item {
                    if (state.hasError && (isOfflineMode || state.isOfflineError)) {
                        OfflineEmptyState(
                            onOpenDownloads = onOpenOffline,
                            onRetry = onRetry,
                            modifier = Modifier.padding(horizontal = 0.dp)
                        )
                    } else {
                        DiscoverListStatus(
                            state = state,
                            onRetry = onRetry,
                            loadingSkeleton = {
                                DiscoverSongListSkeleton(count = 8, ranked = ranked)
                            }
                        )
                    }
                }
            }
            itemsIndexed(state.items) { index, song ->
                if (index > 0) SongDivider()
                val downloaded = song.id in downloadedSongIds
                SongSwipeOptionsRow(
                    song = song,
                    onPlayClick = { onSongClick(song) },
                    onAddToQueue = onAddToQueue?.let { addFn -> { addFn(song) } }
                ) {
                    DiscoverSongRow(
                        song = song,
                        rank = if (ranked) index + 1 else null,
                        isDownloaded = downloaded,
                        isFavorite = song.id in favoriteSongIds,
                        onToggleFavorite = onToggleFavorite?.let { favFn -> { favFn(song) } },
                        onClick = { onSongClick(song) },
                        onLongClick = onAddToQueue?.let { addFn -> { addFn(song) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoverSongRow(
    song: Song,
    rank: Int?,
    isDownloaded: Boolean = false,
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    chartPreview: Boolean = false
) {
    val availability = songPlaybackAvailability(song, isDownloaded)
    val playClick = songPlaybackAvailabilityClick(song, isDownloaded) { onClick?.invoke() }
    val longPressFeedback = rememberSongLongPressFeedback(onLongClick)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = if (chartPreview) 76.dp else 72.dp)
            .then(
                if (onClick != null || longPressFeedback != null) {
                    Modifier.songRowInteractive(
                        onClick = playClick,
                        feedback = longPressFeedback,
                        shape = RoundedCornerShape(10.dp)
                    )
                } else {
                    Modifier
                }
            )
            .alpha(if (availability == SongPlaybackAvailability.AVAILABLE) 1f else 0.45f)
            .padding(horizontal = if (chartPreview) 8.dp else 0.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(if (chartPreview) 14.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (rank != null) {
            Text(
                rank.toString(), Modifier.width(if (chartPreview) 22.dp else 24.dp), color = if (rank == 1) Accent else Muted,
                fontSize = 18.sp, lineHeight = 26.sp, fontWeight = if (chartPreview) FontWeight.ExtraBold else FontWeight.Medium,
                textAlign = TextAlign.Center
            )
        }
        Artwork(
            song.coverUrl, Modifier.size(if (chartPreview) 56.dp else 52.dp),
            RoundedCornerShape(if (chartPreview) 12.dp else 8.dp)
        )
        if (chartPreview) {
            Text(
                song.title.ifBlank { song.id }, Modifier.weight(1f), color = Foreground,
                fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            onToggleFavorite?.let { toggle ->
                DiscoverFavoriteHeartButton(
                    isFavorite = isFavorite,
                    onToggle = toggle
                )
            }
            Icon(GrandSoniqIcons.ChevronRight, null, tint = Muted, modifier = Modifier.size(22.dp))
        } else {
            DiscoverSongText(
                song = song, modifier = Modifier.weight(1f),
                emphasized = rank == null || rank == 1, isDownloaded = isDownloaded
            )
            onToggleFavorite?.let { toggle ->
                DiscoverFavoriteHeartButton(
                    isFavorite = isFavorite,
                    onToggle = toggle
                )
            }
            SongPlaybackStatusIcon(availability)
        }
    }
}

@Composable
private fun DiscoverFavoriteHeartButton(
    isFavorite: Boolean,
    onToggle: () -> Unit
) {
    IconButton(
        onClick = onToggle,
        modifier = Modifier.size(36.dp)
    ) {
        Icon(
            imageVector = if (isFavorite) {
                GrandSoniqIcons.FavoriteFilled
            } else {
                GrandSoniqIcons.FavoriteOutline
            },
            contentDescription = stringResource(
                if (isFavorite) R.string.player_action_unfavorite
                else R.string.player_action_favorite
            ),
            tint = if (isFavorite) Accent else Muted,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun DiscoverSongText(
    song: Song,
    modifier: Modifier = Modifier,
    emphasized: Boolean = true,
    isDownloaded: Boolean = false
) {
    Column(modifier) {
        Text(
            song.title.ifBlank { song.id }, color = Foreground, fontSize = 16.sp, lineHeight = 24.sp,
            fontWeight = if (emphasized) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        if (song.artistName.isNotBlank() || isDownloaded) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isDownloaded) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(Accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = GrandSoniqIcons.ArrowDownward,
                            contentDescription = stringResource(R.string.common_downloaded),
                            tint = Background,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
                if (song.artistName.isNotBlank()) {
                    Text(
                        song.artistName, color = Muted, fontSize = 14.sp, lineHeight = 20.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoverListStatus(
    state: DiscoverList<*>,
    onRetry: () -> Unit,
    @StringRes emptyMessage: Int = R.string.discover_empty,
    @StringRes errorMessage: Int = R.string.discover_load_failed,
    loadingSkeleton: @Composable () -> Unit
) {
    when {
        state.isLoading && state.items.isEmpty() -> loadingSkeleton()
        state.hasError && state.items.isEmpty() -> ErrorStateView(
            message = state.errorMessage ?: stringResource(errorMessage),
            onRetry = onRetry,
            modifier = Modifier.fillMaxWidth()
        )
        !state.isLoading && !state.hasError && state.items.isEmpty() ->
            BrowseEmptyState(stringResource(emptyMessage), GrandSoniqIcons.MusicNote)
    }
}

@Composable
private fun DiscoverHeading(title: String, modifier: Modifier = Modifier) {
    Text(
        title, modifier.semantics { heading() }, color = Foreground,
        fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun SongDivider() {
    HorizontalDivider(color = Border.copy(alpha = 0.4f))
}

@Preview(name = "Bài hát yêu thích Khám phá", showBackground = true, backgroundColor = 0xFF0E0D14, widthDp = 390, locale = "vi")
@Composable
private fun DiscoverFavoritesSectionPreview() {
    val sampleFavorites = listOf(
        Song(id = "s1", title = "Sau cơn mưa", artistName = "An Nhiên"),
        Song(id = "s2", title = "Đèn phố đêm", artistName = "Hải Nam")
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Box(
            modifier = Modifier
                .background(Background)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            DiscoverFavoritesSection(
                favoriteCount = sampleFavorites.size,
                favoriteSongs = sampleFavorites,
                downloadedSongIds = setOf("s1"),
                onSongClick = {},
                onToggleFavorite = {}
            )
        }
    }
}

@Preview(name = "Khám phá thể loại", showBackground = true, backgroundColor = 0xFF0E0D14, widthDp = 390, locale = "vi")
@Composable
private fun DiscoverGenreGridPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Box(
            modifier = Modifier
                .background(Background)
                .padding(16.dp)
        ) {
            DiscoverGenreGrid(
                state = DiscoverList(
                    items = listOf(
                        DiscoverGenre("gen_z", "Gen Z Hits"),
                        DiscoverGenre("tiktok", "TikTok Thịnh Hành"),
                        DiscoverGenre("kpop", "K-Pop"),
                        DiscoverGenre("cpop", "Nhạc Trung"),
                        DiscoverGenre("hiphop_vn", "Hip-Hop Việt"),
                        DiscoverGenre("vpop", "V-Pop Thịnh Hành"),
                        DiscoverGenre("remix", "Remix Việt"),
                        DiscoverGenre("us_uk", "Nhạc Âu Mỹ")
                    ),
                    isLoading = false
                ),
                onRetry = {},
                onSelect = {}
            )
        }
    }
}
