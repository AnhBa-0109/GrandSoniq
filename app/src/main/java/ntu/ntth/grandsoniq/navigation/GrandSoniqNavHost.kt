package ntu.ntth.grandsoniq.navigation

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.GrandSoniqBottomBar
import ntu.ntth.grandsoniq.core.ui.MainTab
import ntu.ntth.grandsoniq.core.ui.MiniPlayerBar
import ntu.ntth.grandsoniq.feature.discover.ui.AlbumDetailScreen
import ntu.ntth.grandsoniq.feature.discover.ui.ArtistDetailScreen
import ntu.ntth.grandsoniq.feature.discover.ui.DiscoverScreen
import ntu.ntth.grandsoniq.feature.discover.ui.HomeScreen
import ntu.ntth.grandsoniq.feature.discover.viewmodel.DiscoverViewModel
import ntu.ntth.grandsoniq.feature.discover.viewmodel.HomeViewModel
import ntu.ntth.grandsoniq.feature.library.ui.LibraryScreen
import ntu.ntth.grandsoniq.feature.library.ui.PlaylistDetailScreen
import ntu.ntth.grandsoniq.feature.media.ui.KaraokeLyricsRoute
import ntu.ntth.grandsoniq.feature.player.service.PlaybackController
import ntu.ntth.grandsoniq.feature.player.ui.AddToPlaylistDialog
import ntu.ntth.grandsoniq.feature.player.ui.PlayerRoute
import ntu.ntth.grandsoniq.feature.player.ui.SongInfoDialog
import ntu.ntth.grandsoniq.feature.player.ui.SongMenuSheet
import ntu.ntth.grandsoniq.feature.player.viewmodel.PlayerUiEvent
import ntu.ntth.grandsoniq.feature.player.viewmodel.PlayerViewModel
import ntu.ntth.grandsoniq.feature.social.ui.FriendsScreen

private val AvailableTabs = MainTab.entries.toSet()

@Composable
internal fun GrandSoniqNavHost(
    home: HomeViewModel,
    discover: () -> DiscoverViewModel,
    playbackController: PlaybackController,
    openPlayerTrigger: Int = 0,
    playerViewModel: PlayerViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val playbackSnapshot by playbackController.snapshot.collectAsStateWithLifecycle()
    val playerUiState by playerViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var socialConversationVisible by remember { mutableStateOf(false) }

    var selectedHomeSongForSheet by remember { mutableStateOf<Song?>(null) }
    var songForPlaylistDialog by remember { mutableStateOf<Song?>(null) }
    var songForInfoDialog by remember { mutableStateOf<Song?>(null) }

    val isFullScreenPlayerRoute =
        currentRoute == AppDestination.Player.route || currentRoute == AppDestination.Lyrics.route

    LaunchedEffect(openPlayerTrigger) {
        if (openPlayerTrigger > 0 && currentRoute != AppDestination.Player.route) {
            navController.navigate(AppDestination.Player.route) {
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(playerViewModel, isFullScreenPlayerRoute) {
        if (!isFullScreenPlayerRoute) {
            playerViewModel.events.collect { event ->
                when (event) {
                    is PlayerUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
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
    }

    val selectedTab = when {
        currentRoute == AppDestination.Home.route -> MainTab.Home
        currentRoute == AppDestination.Discover.route -> MainTab.Discover
        currentRoute == AppDestination.Friends.route -> MainTab.Friends
        currentRoute == AppDestination.Library.route ||
            currentRoute?.startsWith("playlist/") == true ||
            currentRoute?.startsWith("album/") == true ||
            currentRoute?.startsWith("artist/") == true -> MainTab.Library
        else -> MainTab.Home
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF101311)).safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            NavHost(
                navController = navController,
                startDestination = AppDestination.Home.route,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(AppDestination.Home.route) {
                    HomeScreen(
                        state = home.state,
                        onRetry = home::reload,
                        currentSongId = playbackSnapshot.currentSong?.id,
                        isPlaying = playbackSnapshot.isPlaying,
                        onPlaySong = { song ->
                            playerViewModel.playQueue(
                                songs = home.state.songs,
                                startSong = song,
                                sourceTitle = "Trang chủ"
                            )
                        },
                        onMoreClick = { song ->
                            selectedHomeSongForSheet = song
                        },
                        onAlbumClick = { albumId ->
                            navController.navigate(AppDestination.AlbumDetail.createRoute(albumId))
                        },
                        onArtistClick = { artistId ->
                            navController.navigate(AppDestination.ArtistDetail.createRoute(artistId))
                        },
                        onPlaylistClick = { playlistId ->
                            navController.navigate(AppDestination.PlaylistDetail.createRoute(playlistId))
                        }
                    )
                }

                composable(AppDestination.Discover.route) {
                    DiscoverScreen(
                        viewModel = discover(),
                        onPlaySong = { song, queue ->
                            playbackController.playSong(song, queue)
                        },
                        onAlbumClick = { albumId ->
                            navController.navigate(AppDestination.AlbumDetail.createRoute(albumId))
                        },
                        onArtistClick = { artistId ->
                            navController.navigate(AppDestination.ArtistDetail.createRoute(artistId))
                        },
                        onPlaylistClick = { playlistId ->
                            navController.navigate(AppDestination.PlaylistDetail.createRoute(playlistId))
                        }
                    )
                }

                composable(AppDestination.Library.route) {
                    LibraryScreen(
                        playbackSnapshot = playbackSnapshot,
                        onPlaylistClick = { playlistId ->
                            navController.navigate(AppDestination.PlaylistDetail.createRoute(playlistId))
                        },
                        onAlbumClick = { albumId ->
                            navController.navigate(AppDestination.AlbumDetail.createRoute(albumId))
                        },
                        onArtistClick = { artistId ->
                            navController.navigate(AppDestination.ArtistDetail.createRoute(artistId))
                        }
                    )
                }

                composable(AppDestination.Friends.route) {
                    FriendsScreen(onConversationVisibilityChanged = { socialConversationVisible = it })
                }

                composable(
                    route = AppDestination.PlaylistDetail.route,
                    arguments = listOf(navArgument("playlistId") { type = NavType.StringType })
                ) {
                    PlaylistDetailScreen(
                        playbackSnapshot = playbackSnapshot,
                        onBack = { navController.popBackStack() },
                        onArtistClick = { artistId ->
                            navController.navigate(AppDestination.ArtistDetail.createRoute(artistId))
                        },
                        onAlbumClick = { albumId ->
                            navController.navigate(AppDestination.AlbumDetail.createRoute(albumId))
                        }
                    )
                }

                composable(
                    route = AppDestination.AlbumDetail.route,
                    arguments = listOf(navArgument("albumId") { type = NavType.StringType })
                ) {
                    AlbumDetailScreen(
                        playbackSnapshot = playbackSnapshot,
                        onBack = { navController.popBackStack() },
                        onArtistClick = { artistId ->
                            navController.navigate(AppDestination.ArtistDetail.createRoute(artistId))
                        }
                    )
                }

                composable(
                    route = AppDestination.ArtistDetail.route,
                    arguments = listOf(navArgument("artistId") { type = NavType.StringType })
                ) {
                    ArtistDetailScreen(
                        playbackSnapshot = playbackSnapshot,
                        onBack = { navController.popBackStack() },
                        onAlbumClick = { albumId ->
                            navController.navigate(AppDestination.AlbumDetail.createRoute(albumId))
                        },
                        onPlaylistClick = { playlistId ->
                            navController.navigate(AppDestination.PlaylistDetail.createRoute(playlistId))
                        }
                    )
                }

                composable(AppDestination.Player.route) {
                    PlayerRoute(
                        viewModel = playerViewModel,
                        onCollapse = { navController.popBackStack() },
                        onOpenLyrics = {
                            navController.navigate(AppDestination.Lyrics.route) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateArtist = { artistId ->
                            navController.navigate(AppDestination.ArtistDetail.createRoute(artistId))
                        },
                        onNavigateAlbum = { albumId ->
                            navController.navigate(AppDestination.AlbumDetail.createRoute(albumId))
                        }
                    )
                }

                composable(AppDestination.Lyrics.route) {
                    KaraokeLyricsRoute(
                        viewModel = playerViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }
            }

            if (!isFullScreenPlayerRoute) {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                )
            }
        }

        if (!isFullScreenPlayerRoute && !(currentRoute == AppDestination.Friends.route && socialConversationVisible)) {
            playbackSnapshot.currentSong?.let { activeSong ->
                MiniPlayerBar(
                    song = activeSong,
                    isPlaying = playbackSnapshot.isPlaying,
                    progress = playbackSnapshot.progress,
                    onTogglePlayPause = playbackController::togglePlayPause,
                    onNext = playbackController::skipNext,
                    onClick = {
                        navController.navigate(AppDestination.Player.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }

            GrandSoniqBottomBar(
                selectedTab = selectedTab,
                enabledTabs = AvailableTabs,
                onTabSelected = { tab ->
                    val targetRoute = when (tab) {
                        MainTab.Home -> AppDestination.Home.route
                        MainTab.Discover -> AppDestination.Discover.route
                        MainTab.Library -> AppDestination.Library.route
                        MainTab.Friends -> AppDestination.Friends.route
                    }
                    navController.navigate(targetRoute) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }
    }

    selectedHomeSongForSheet?.let { sheetSong ->
        SongMenuSheet(
            song = sheetSong,
            isFavorite = sheetSong.id in playerUiState.favoriteSongIds,
            onDismiss = { selectedHomeSongForSheet = null },
            onToggleFavorite = {
                playerViewModel.toggleFavorite(sheetSong)
                selectedHomeSongForSheet = null
            },
            onAddToPlaylist = {
                selectedHomeSongForSheet = null
                playerViewModel.loadUserPlaylists()
                songForPlaylistDialog = sheetSong
            },
            onPlayNext = {
                playerViewModel.playNextInQueue(sheetSong)
                selectedHomeSongForSheet = null
            },
            onAddToQueue = {
                playerViewModel.addToQueue(sheetSong)
                selectedHomeSongForSheet = null
            },
            onOpenArtistById = if (sheetSong.resolvedArtistIds().isNotEmpty()) {
                { artistId ->
                    selectedHomeSongForSheet = null
                    navController.navigate(AppDestination.ArtistDetail.createRoute(artistId))
                }
            } else {
                null
            },
            onOpenAlbum = if (sheetSong.albumId.isNotBlank()) {
                {
                    selectedHomeSongForSheet = null
                    navController.navigate(AppDestination.AlbumDetail.createRoute(sheetSong.albumId))
                }
            } else {
                null
            },
            onShare = {
                selectedHomeSongForSheet = null
                playerViewModel.shareSong(sheetSong)
            },
            onShowSongInfo = {
                selectedHomeSongForSheet = null
                songForInfoDialog = sheetSong
            }
        )
    }

    songForPlaylistDialog?.let { dialogSong ->
        AddToPlaylistDialog(
            song = dialogSong,
            playlists = playerUiState.userPlaylists,
            isLoading = playerUiState.isLoadingPlaylists,
            onSelectPlaylist = { playlist ->
                playerViewModel.addSongToPlaylist(playlist, dialogSong)
                songForPlaylistDialog = null
            },
            onDismiss = { songForPlaylistDialog = null }
        )
    }

    songForInfoDialog?.let { infoSong ->
        SongInfoDialog(
            song = infoSong,
            currentQuality = playerUiState.audioQuality,
            onDismiss = { songForInfoDialog = null }
        )
    }
}
