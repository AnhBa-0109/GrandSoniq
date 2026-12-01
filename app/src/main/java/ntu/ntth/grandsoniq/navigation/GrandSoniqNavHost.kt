package ntu.ntth.grandsoniq.navigation

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.core.common.LocalAudioPermissionHelper
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.GrandSoniqBottomBar
import ntu.ntth.grandsoniq.core.ui.MainTab
import ntu.ntth.grandsoniq.core.ui.MiniPlayerBar
import ntu.ntth.grandsoniq.core.ui.UserSideDrawerSheet
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.feature.auth.ui.AuthRoute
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
import ntu.ntth.grandsoniq.feature.auth.viewmodel.AuthViewModel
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
    playerViewModel: PlayerViewModel = hiltViewModel(),
    authViewModel: AuthViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val playbackSnapshot by playbackController.snapshot.collectAsStateWithLifecycle()
    val playerUiState by playerViewModel.uiState.collectAsStateWithLifecycle()
    val sessionUser by authViewModel.currentUser.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    val openUserDrawer: () -> Unit = {
        coroutineScope.launch { drawerState.open() }
    }

    var selectedHomeSongForSheet by remember { mutableStateOf<Song?>(null) }
    var songForPlaylistDialog by remember { mutableStateOf<Song?>(null) }
    var songForInfoDialog by remember { mutableStateOf<Song?>(null) }
    var pendingAuthMessage by remember { mutableStateOf<String?>(null) }
    var showDrawerAccountDialog by remember { mutableStateOf(false) }
    var showAppSettingsDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = drawerState.isOpen) {
        coroutineScope.launch { drawerState.close() }
    }

    val isFullScreenPlayerRoute =
        currentRoute == AppDestination.Player.route ||
            currentRoute == AppDestination.Lyrics.route ||
            currentRoute == AppDestination.Auth.route

    LaunchedEffect(pendingAuthMessage) {
        val message = pendingAuthMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        pendingAuthMessage = null
    }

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

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !isFullScreenPlayerRoute,
        scrimColor = Color.Black.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxSize().background(Color(0xFF101311)),
        drawerContent = {
            UserSideDrawerSheet(
                user = sessionUser,
                onProfileClick = {
                    coroutineScope.launch { drawerState.close() }
                    if (sessionUser != null) {
                        showDrawerAccountDialog = true
                    } else {
                        navController.navigate(AppDestination.Auth.route) {
                            launchSingleTop = true
                        }
                    }
                },
                onSettingsClick = {
                    coroutineScope.launch { drawerState.close() }
                    showAppSettingsDialog = true
                }
            )
        }
    ) {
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
                        userAvatarUrl = sessionUser?.avatarUrl.orEmpty(),
                        onAvatarClick = openUserDrawer,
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
                        },
                        userAvatarUrl = sessionUser?.avatarUrl.orEmpty(),
                        onAvatarClick = openUserDrawer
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
                        },
                        onOpenAuth = {
                            navController.navigate(AppDestination.Auth.route) {
                                launchSingleTop = true
                            }
                        },
                        onAvatarClick = openUserDrawer
                    )
                }

                composable(AppDestination.Friends.route) {
                    FriendsScreen(
                        userAvatarUrl = sessionUser?.avatarUrl.orEmpty(),
                        onAvatarClick = openUserDrawer
                    )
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

                composable(AppDestination.Auth.route) {
                    AuthRoute(
                        onBack = { navController.popBackStack() },
                        onAuthSuccess = { displayName, _ ->
                            pendingAuthMessage = "Đã đăng nhập với tài khoản $displayName"
                            if (navController.currentDestination?.route == AppDestination.Auth.route) {
                                navController.popBackStack()
                            }
                        }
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

        if (!isFullScreenPlayerRoute) {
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
    }

    if (showDrawerAccountDialog) {
        val currentAccount = sessionUser
        val accountEmail = currentAccount?.email?.trim().orEmpty()
        AlertDialog(
            onDismissRequest = { showDrawerAccountDialog = false },
            containerColor = GrandSoniqPanel,
            titleContentColor = GrandSoniqTextPrimary,
            textContentColor = GrandSoniqTextMuted,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GrandSoniqArtwork(
                        url = currentAccount?.avatarUrl.orEmpty(),
                        modifier = Modifier.size(44.dp),
                        shape = CircleShape,
                        fallbackIcon = Icons.Rounded.Person,
                        iconSizeFraction = 0.55f
                    )
                    Text(
                        text = currentAccount?.displayName?.ifBlank { "Tài khoản GrandSoniq" }
                            ?: "Tài khoản GrandSoniq",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (accountEmail.isNotEmpty()) {
                        Text(
                            text = accountEmail,
                            fontSize = 13.sp
                        )
                    }
                    TextButton(
                        onClick = {
                            showDrawerAccountDialog = false
                            navController.navigate(AppDestination.Auth.route) {
                                launchSingleTop = true
                            }
                        },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Chuyển / Đăng nhập tài khoản khác", color = GrandSoniqAccent)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDrawerAccountDialog = false
                        authViewModel.signOut()
                        pendingAuthMessage = "Đã đăng xuất tài khoản"
                    }
                ) {
                    Text("Đăng xuất", color = GrandSoniqAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDrawerAccountDialog = false }) {
                    Text("Đóng", color = GrandSoniqTextMuted)
                }
            }
        )
    }

    if (showAppSettingsDialog) {
        val settings = sessionUser?.settings
        val audioQualityLabel = when (settings?.audioQuality?.lowercase()) {
            "lossless" -> "Lossless"
            "normal", "medium" -> "Tiêu chuẩn"
            else -> "Cao"
        }
        AlertDialog(
            onDismissRequest = { showAppSettingsDialog = false },
            containerColor = GrandSoniqPanel,
            titleContentColor = GrandSoniqTextPrimary,
            textContentColor = GrandSoniqTextMuted,
            title = {
                Text(text = "Cài đặt", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Chất lượng âm thanh: $audioQualityLabel",
                        color = GrandSoniqTextPrimary,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Chỉ tải qua Wi-Fi: ${if (settings?.wifiOnlyDownload != false) "Bật" else "Tắt"}",
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Tiết kiệm dữ liệu: ${if (settings?.dataSaver == true) "Bật" else "Tắt"}",
                        fontSize = 13.sp
                    )
                    TextButton(
                        onClick = {
                            showAppSettingsDialog = false
                            LocalAudioPermissionHelper.openAppPermissionSettings(context)
                        },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Quyền ứng dụng trên thiết bị", color = GrandSoniqAccent)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppSettingsDialog = false }) {
                    Text("Đóng", color = GrandSoniqAccent, fontWeight = FontWeight.Bold)
                }
            }
        )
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
