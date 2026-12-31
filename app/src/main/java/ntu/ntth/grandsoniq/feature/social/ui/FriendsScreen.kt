package ntu.ntth.grandsoniq.feature.social.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.google.firebase.auth.FirebaseAuth
import ntu.ntth.grandsoniq.feature.social.data.SocialRepository
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.activity.compose.BackHandler
import ntu.ntth.grandsoniq.feature.social.data.LiveJamRoom
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.geometry.Size
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import ntu.ntth.grandsoniq.core.model.ProfilePrivacy
import ntu.ntth.grandsoniq.core.model.ProfileVisibility
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.PlaylistAccessChange
import ntu.ntth.grandsoniq.feature.auth.ui.profileRecentSection
import ntu.ntth.grandsoniq.feature.auth.viewmodel.ProfileRecentTab
import ntu.ntth.grandsoniq.feature.auth.viewmodel.ProfileUiState
import ntu.ntth.grandsoniq.feature.social.viewmodel.ViewedFriendProfile
import coil.compose.AsyncImage
import java.text.Normalizer
import java.util.Locale
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.ui.BrowseEmptyState
import ntu.ntth.grandsoniq.core.ui.BrowseSearchField
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.GrandSoniqBottomBar
import ntu.ntth.grandsoniq.core.ui.GrandSoniqTabLayout
import ntu.ntth.grandsoniq.core.ui.MainTab
import ntu.ntth.grandsoniq.core.ui.PlayerDockLayout
import ntu.ntth.grandsoniq.core.ui.browseBackdrop
import ntu.ntth.grandsoniq.core.ui.homeScrollBlur
import ntu.ntth.grandsoniq.feature.social.data.FriendConnections
import ntu.ntth.grandsoniq.feature.social.data.FriendPlaylist
import ntu.ntth.grandsoniq.feature.social.data.FriendProfile
import ntu.ntth.grandsoniq.feature.social.data.filterProfilePlaylistsForViewer
import ntu.ntth.grandsoniq.feature.social.data.toFriendPlaylist
import ntu.ntth.grandsoniq.feature.social.viewmodel.SocialViewModel
import ntu.ntth.grandsoniq.ui.theme.BrowseDesign
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import ntu.ntth.grandsoniq.ui.theme.HomeDesign
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons

private val Background = BrowseDesign.Background
private val Panel = BrowseDesign.Surface1
private val Border = BrowseDesign.Border
private val Accent = BrowseDesign.Lime
private val Foreground = Color.White
private val Muted = BrowseDesign.Muted
private val SidePadding = 20.dp
private val Diacritics = Regex("\\p{M}+")

private enum class FriendsPage { Overview, Add, FriendList, CollabPlaylists, Profile, Privacy }

@Composable
internal fun FriendsScreen(
    viewModel: SocialViewModel = hiltViewModel(),
    userAvatarUrl: String = "",
    onAvatarClick: (() -> Unit)? = null,
    resetTrigger: Int = 0,
    onArtistClick: (String) -> Unit = {},
    onPublisherClick: (String) -> Unit = {},
    onAlbumClick: (String) -> Unit = {},
    onPlaylistClick: (String) -> Unit = {},
    onPlayRecentSong: (Song, List<Song>) -> Unit = { _, _ -> },
    profileUid: String? = null,
    onProfileBack: () -> Unit = {},
    onOpenFollowList: (String, String, Boolean) -> Unit = { _, _, _ -> },
    showCollabActions: Boolean = true,
    pendingLiveJamRoomId: String? = null,
    onPendingLiveJamHandled: () -> Unit = {},
    currentPlaybackSong: Song? = null,
    isPlaybackPlaying: Boolean = false,
    playbackPositionMs: Long = 0L,
    playbackDurationMs: Long = 0L,
    playbackQueue: List<Song> = emptyList(),
    unreadNotificationCount: Int = 0,
    myUsername: String = "",
    onPlaySongById: (String, String, Long, Boolean) -> Unit = { _, _, _, _ -> },
    onPlaySongIds: (List<String>, String) -> Unit = { _, _ -> },
    onTogglePlayback: () -> Unit = {},
    onSaveBlendPlaylist: (String, String, List<String>, PlaylistAccessChange) -> Unit = { _, _, _, _ -> },
    onResolveSongsByIds: suspend (List<String>) -> List<Song> = { emptyList() },
    onOpenOwnProfile: (() -> Unit)? = null,
    onOpenNotifications: (() -> Unit)? = null,
    onOpenCollabPlaylists: (() -> Unit)? = null,
    // Truyền đúng hành động mà DiscoverScreen nhận ở onOpenAiPlaylist
    onOpenMusicDna: (() -> Unit)? = null
) {
    val connections by viewModel.connections.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()
    val isPrivateListening by viewModel.isPrivateListening.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf(if (profileUid == null) FriendsPage.Overview else FriendsPage.Profile) }
    var friendId by rememberSaveable { mutableStateOf(profileUid) }
    var peopleQuery by rememberSaveable { mutableStateOf("") }
    var friendQuery by rememberSaveable { mutableStateOf("") }
    // Trang đã mở hồ sơ, để nút quay lại trở về đúng chỗ
    var profileOrigin by rememberSaveable { mutableStateOf(FriendsPage.Overview) }
    val overviewScroll = rememberLazyListState()
    val blendTarget by viewModel.blendTargetFriend.collectAsStateWithLifecycle()
    val blendSession by viewModel.blendSession.collectAsStateWithLifecycle()
    val blendError by viewModel.blendError.collectAsStateWithLifecycle()
    val blendMyListenedCount by viewModel.blendMyListenedCount.collectAsStateWithLifecycle()
    val liveJamRoom by viewModel.activeLiveJamRoom.collectAsStateWithLifecycle()
    var minimizedRoomId by viewModel::minimizedLiveJamId
    var showBlend by rememberSaveable { mutableStateOf(false) }
    var showSampleJam by rememberSaveable { mutableStateOf(false) }
    var sampleJamPlaying by rememberSaveable { mutableStateOf(true) }
    var resolvedBlendSongs by remember(blendSession?.id, blendSession?.blendedSongIds) {
        mutableStateOf<List<Song>>(emptyList())
    }
    var resolvedActiveTrack by remember { mutableStateOf<Song?>(null) }
    var isDraggingJamQueue by remember { mutableStateOf(false) }
    var isAddSongSheetOpen by remember { mutableStateOf(false) }
    var jamQueueCoverCache by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val weeklyDna by viewModel.weeklyDna.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val resources = LocalResources.current

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.listenTogetherEvents.collect { person ->
            val songId = person.currentSongId?.trim().orEmpty()
            val title = person.currentSongTitle?.trim().orEmpty()
            if (songId.isNotEmpty()) {
                onPlaySongById(songId, "Nghe cùng ${person.name}", 0L, true)
                android.widget.Toast.makeText(
                    context,
                    "Đang nghe \"$title\" cùng ${person.name}",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            } else {
                android.widget.Toast.makeText(
                    context,
                    if (title.isNotEmpty()) "Bài \"$title\" hiện chưa sẵn sàng để phát trực tiếp."
                    else "${person.name} hiện chưa phát bài nào.",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    LaunchedEffect(liveJamRoom?.roomId) {
        if (liveJamRoom == null) {
            minimizedRoomId = null
        } else {
            showSampleJam = false
        }
    }

    LaunchedEffect(blendSession?.id, blendSession?.blendedSongIds) {
        val ids = blendSession?.blendedSongIds.orEmpty()
        resolvedBlendSongs = if (ids.isEmpty()) emptyList()
        else viewModel.blendSongCache[ids] ?: onResolveSongsByIds(ids).also {
            if (it.isNotEmpty()) viewModel.blendSongCache[ids] = it
        }
    }

    LaunchedEffect(pendingLiveJamRoomId) {
        val roomId = pendingLiveJamRoomId?.trim().orEmpty()
        if (roomId.isNotEmpty()) {
            minimizedRoomId = null
            viewModel.joinLiveJamByCode(roomId, context)
            onPendingLiveJamHandled()
        }
    }

    LaunchedEffect(resetTrigger) {
        if (resetTrigger > 0) {
            page = FriendsPage.Overview
            overviewScroll.animateScrollToItem(0)
        }
    }

    // Tải lại mỗi khi đổi trang để danh sách luôn mới
    val collab by produceState(CollabPlaylists(), page, viewModel.myUid) {
        val uid = viewModel.myUid
        value = if (uid == null) CollabPlaylists(loading = false) else loadCollabPlaylists(uid)
    }

    val viewedProfile by viewModel.viewedProfile.collectAsStateWithLifecycle()
    val viewedId = friendId.takeIf { page == FriendsPage.Profile }
    LaunchedEffect(viewedId) {
        if (viewedId == null) viewModel.closeViewedProfile()
        else viewModel.loadViewedProfile(viewedId)
    }
    DisposableEffect(viewModel) {
        onDispose { viewModel.closeViewedProfile() }
    }

    val back = {
        if (profileUid != null) onProfileBack()
        else page = if (page == FriendsPage.Profile) profileOrigin else FriendsPage.Overview
    }
    val navigation = updateTransition(page to friendId.takeIf { page == FriendsPage.Profile }, label = "Friends navigation")
    BackHandler(enabled = page != FriendsPage.Overview, onBack = back)

    var songIndex by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var jamSuggestions by remember { mutableStateOf<List<Song>?>(null) }
    val searchJamSongs: suspend (String) -> List<Song> = search@{ query ->
        val key = searchKey(query)
        if (key.isEmpty()) {
            return@search jamSuggestions ?: viewModel.loadSuggestedJamSongs().getOrThrow().also {
                jamSuggestions = it
            }
        }
        val index = songIndex ?: viewModel.loadSongSearchIndex().getOrThrow().also { songIndex = it }
        val ids = index.asSequence().filter { searchKey(it.second).contains(key) }.take(15).map { it.first }.toList()
        if (ids.isEmpty()) emptyList() else onResolveSongsByIds(ids)
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        navigation.AnimatedContent(
            modifier = Modifier.widthIn(max = 480.dp).fillMaxSize().clipToBounds(),
            transitionSpec = {
                if (initialState.first == FriendsPage.Add || targetState.first == FriendsPage.Add) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val direction = if (targetState.first > initialState.first) {
                        AnimatedContentTransitionScope.SlideDirection.Left
                    } else {
                        AnimatedContentTransitionScope.SlideDirection.Right
                    }
                    val slide = tween<IntOffset>(durationMillis = 260)
                    (slideIntoContainer(direction, slide) togetherWith slideOutOfContainer(direction, slide))
                        .using(null)
                }
            }
        ) { (visiblePage, id) ->
            val onBack = { if (visiblePage == page) back() }
            Column(
                Modifier.fillMaxSize().then(
                    if (visiblePage == FriendsPage.Overview) Modifier
                    else Modifier.background(HomeDesign.Background).padding(bottom = HomeDesign.DockContentPadding)
                )
            ) {
                when (visiblePage) {
                    FriendsPage.Overview -> FriendsOverview(
                        people = people,
                        profileAvatar = viewModel.profileAvatar,
                        connections = connections,
                        onSendReaction = viewModel::sendReaction,
                        onListenTogether = viewModel::listenTogether,
                        userAvatarUrl = userAvatarUrl,
                        onAvatarClick = onAvatarClick,
                        onOpenOwnProfile = onOpenOwnProfile,
                        onOpenNotifications = onOpenNotifications,
                        unreadNotificationCount = unreadNotificationCount,
                        weeklyDna = weeklyDna,
                        scrollState = overviewScroll,
                        myName = com.google.firebase.auth.FirebaseAuth.getInstance()
                            .currentUser?.displayName.orEmpty(),
                        myUsername = myUsername,
                        myId = viewModel.myUid.orEmpty(),
                        onAdd = {
                            if (page == FriendsPage.Overview) {
                                peopleQuery = ""
                                page = FriendsPage.Add
                            }
                        },
                        onOpenFriends = {
                            if (page == FriendsPage.Overview) {
                                friendQuery = ""
                                page = FriendsPage.FriendList
                            }
                        },
                        onProfile = { selectedId ->
                            if (page == FriendsPage.Overview) {
                                profileOrigin = FriendsPage.Overview
                                friendId = selectedId
                                page = FriendsPage.Profile
                            }
                        },
                        onToggleFollow = viewModel::toggleFollow,
                        onOpenPrivacy = {
                            if (page == FriendsPage.Overview) page = FriendsPage.Privacy
                        },
                        onCreateLiveJam = { name, isDiscoverable, selectedSongs, invitedFriendIds, onCreated ->
                            minimizedRoomId = null
                            showSampleJam = false
                            val leadSong = selectedSongs.firstOrNull() ?: currentPlaybackSong
                            val sameAsPlaying = leadSong != null && leadSong.id == currentPlaybackSong?.id
                            viewModel.createLiveJam(
                                title = name,
                                discoverable = isDiscoverable,
                                initialTrackId = leadSong?.id.orEmpty(),
                                initialTrackTitle = leadSong?.title.orEmpty(),
                                initialTrackArtist = leadSong?.artistName.orEmpty(),
                                initialIsPlaying = leadSong != null,
                                initialPositionMs = if (sameAsPlaying) playbackPositionMs else 0L,
                                initialQueueSongs = if (selectedSongs.size > 1) selectedSongs.drop(1) else emptyList(),
                                invitedFriendIds = invitedFriendIds,
                                onCreated = onCreated
                            )
                        },
                        suggestedSongs = (listOfNotNull(currentPlaybackSong) + playbackQueue).distinctBy { it.id },
                        onSearchSongs = searchJamSongs,
                        onFindLiveJam = viewModel::findOpenLiveJamResult,
                        onJoinLiveJamByCode = { code ->
                            minimizedRoomId = null
                            showSampleJam = false
                            viewModel.joinLiveJamByCode(code, context)
                        },
                        inLiveJam = liveJamRoom != null,
                        onReturnToLiveJam = { minimizedRoomId = null },
                        onOpenBlend = { showBlend = true },
                        onTrySampleSession = {
                            minimizedRoomId = null
                            sampleJamPlaying = isPlaybackPlaying || currentPlaybackSong != null
                            showSampleJam = true
                        },
                        topOwners = collab.topOwners,
                        onOpenMusicDna = onOpenMusicDna,
                        onOpenCollabPlaylists = {
                            if (page == FriendsPage.Overview) page = FriendsPage.CollabPlaylists
                        }
                    )
                    FriendsPage.CollabPlaylists -> CollabPlaylistsScreen(
                        state = collab,
                        onBack = onBack,
                        onPlaylist = onPlaylistClick,
                        onOwner = { ownerId ->
                            if (ownerId == viewModel.myUid) {
                                (onOpenOwnProfile ?: onAvatarClick)?.invoke()
                            } else {
                                profileOrigin = FriendsPage.CollabPlaylists
                                friendId = ownerId
                                page = FriendsPage.Profile
                            }
                        },
                        onManage = onOpenCollabPlaylists
                    )
                    FriendsPage.Privacy -> PrivateListeningScreen(
                        isPrivate = isPrivateListening,
                        onToggle = viewModel::togglePrivateListening,
                        onBack = onBack
                    )
                    FriendsPage.Add -> AddFriends(
                        viewModel = viewModel,
                        connections = connections,
                        query = peopleQuery,
                        onQuery = { peopleQuery = it },
                        onBack = onBack,
                        onProfile = { selectedId ->
                            profileOrigin = FriendsPage.Add
                            friendId = selectedId
                            page = FriendsPage.Profile
                        },
                        people = people
                    )
                    FriendsPage.FriendList -> FriendListPage(
                        friends = people.filter { it.id in connections.friends },
                        query = friendQuery,
                        onQuery = { friendQuery = it },
                        onBack = onBack,
                        onProfile = { selectedId ->
                            profileOrigin = FriendsPage.FriendList
                            friendId = selectedId
                            page = FriendsPage.Profile
                        }
                    )
                    FriendsPage.Profile -> {
                        val details = viewedProfile?.takeIf { it.uid == id }
                        val livePerson = people.firstOrNull { it.id == id }
                        val countedPerson = details?.person
                        val selectedPerson = if (livePerson != null && countedPerson != null) {
                            livePerson.copy(
                                followerCount = countedPerson.followerCount,
                                followingCount = countedPerson.followingCount
                            )
                        } else livePerson ?: countedPerson
                        FriendProfileContent(
                            person = selectedPerson,
                            connections = connections,
                            viewerUid = viewModel.myUid.orEmpty(),
                            onBack = onBack,
                            onToggleFollow = { id?.let(viewModel::toggleFollow) },
                            viewed = details,
                            isPreview = false,
                            onRetry = { id?.let { viewModel.loadViewedProfile(it) } },
                            onOpenFollowList = { followers ->
                                if (selectedPerson != null && details?.privacy != null) {
                                    if (details.privacy.showFollowLists) {
                                        onOpenFollowList(selectedPerson.id, selectedPerson.name, followers)
                                    } else {
                                        viewModel.showHiddenFollowList(selectedPerson.name, followers)
                                    }
                                }
                            },
                            onArtistClick = onArtistClick,
                            onPublisherClick = onPublisherClick,
                            onAlbumClick = onAlbumClick,
                            onPlaylistClick = onPlaylistClick,
                            onPlayRecentSong = { song ->
                                val pool = viewedProfile?.overview?.publishedSongs.orEmpty()
                                    .ifEmpty { viewedProfile?.overview?.recentSongs.orEmpty() }
                                onPlayRecentSong(song, pool)
                            },
                            onStartBlend = { showBlend = true },
                            onStartLiveJam = {
                                minimizedRoomId = null
                                showSampleJam = false
                                selectedPerson?.let(viewModel::startLiveJamWith)
                            },
                            showCollabActions = showCollabActions
                        )
                    }
                }
            }
        }
    }
    // Hiển thị màn Blend khi người dùng bấm "Tạo Blend"
    val blendInvites by viewModel.blendInvites.collectAsStateWithLifecycle()
    // Người được mời đã đồng ý thì tạo playlist
    LaunchedEffect(blendInvites) {
        blendInvites.filter {
            it.type == "playlist" && it.fromUid == viewModel.myUid && it.status == "accepted" && it.playlistId.isBlank()
        }.forEach { viewModel.createAcceptedPlaylist(it) }
    }
    if (showBlend || blendTarget != null) {
        val target = blendTarget
        val blendIds = blendSession?.blendedSongIds.orEmpty()
        val hydratedTracks = if (resolvedBlendSongs.isNotEmpty()) {
            resolvedBlendSongs.map { BlendTrack(id = it.id, title = it.title, artist = it.artistName, coverUrl = it.coverUrl) }
        } else {
            blendSession?.toTracks(people).orEmpty()
        }
        val closeAll = {
            showBlend = false
            viewModel.closeBlend()
        }
        BlendPanel(
            myUid = viewModel.myUid.orEmpty(),
            myAvatarUrl = userAvatarUrl.ifBlank { viewModel.profileAvatar },
            friend = target,
            blend = blendSession,
            tracks = hydratedTracks,
            errorMessage = blendError,
            friends = people.filter { it.id in connections.friends },
            invites = blendInvites,
            onSelectFriend = { viewModel.openBlendWith(it, context) },
            onInviteBlend = { viewModel.inviteBlend(it.id) },
            onRespond = viewModel::respondInvite,
            onCreatePlaylist = { name, description ->
                if (target != null) viewModel.invitePlaylist(target.id, name, description, blendIds)
            },
            onPlay = {
                onPlaySongIds(blendIds, "Blend · ${target?.name.orEmpty()}")
                closeAll()
            },
            onPlayFrom = { onPlaySongIds(blendIds.drop(it), "Blend · ${target?.name.orEmpty()}") },
            onDismiss = closeAll
        )
    }

    // ---- Đồng bộ phát nhạc trong phòng Live Jam ----
    val syncRoom by rememberUpdatedState(liveJamRoom)

    // Đồng hồ cho thanh tiến trình khi máy này không phát đúng bài của phòng
    var jamNowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(liveJamRoom?.roomId) {
        while (syncRoom != null) {
            jamNowMs = System.currentTimeMillis()
            kotlinx.coroutines.delay(1_000L)
        }
    }

    val pendingSwitch by viewModel.pendingRoomSwitch.collectAsStateWithLifecycle()
    HeartBubbleOverlay()

    // Hiển thị phòng Live Jam khi đang ở trong phòng
    val activeRoom = liveJamRoom?.takeIf { it.roomId != minimizedRoomId }
    if (activeRoom != null) {
        val room = activeRoom
        val isHost = room.hostId == viewModel.myUid
        val hostDisconnected = room.isHostDisconnected(jamNowMs)
        val baseSession = room.toSession(
            myUid = viewModel.myUid,
            myAvatarUrl = userAvatarUrl.ifBlank { viewModel.profileAvatar },
            people = people
        )
        val matchedSong = currentPlaybackSong?.takeIf { it.id == room.trackId }
            ?: playbackQueue.firstOrNull { it.id == room.trackId }
            ?: resolvedActiveTrack?.takeIf { it.id == room.trackId }
        LaunchedEffect(room.trackId, matchedSong?.coverUrl) {
            if (room.trackId.isNotBlank() && baseSession.coverUrl.isBlank() && matchedSong?.coverUrl.isNullOrBlank()) {
                val fetched = runCatching { onResolveSongsByIds(listOf(room.trackId)) }
                    .getOrDefault(emptyList())
                    .firstOrNull { it.id == room.trackId }
                if (fetched != null) resolvedActiveTrack = fetched
            }
        }
        val durationSec = when {
            currentPlaybackSong?.id == room.trackId && playbackDurationMs > 0L -> (playbackDurationMs / 1_000L).toInt()
            matchedSong != null && matchedSong.duration > 0L -> (matchedSong.duration / 1_000L).toInt()
            else -> baseSession.durationSeconds
        }
        val isPlayingRoomTrack = room.isPlaying && currentPlaybackSong?.id == room.trackId && isPlaybackPlaying
        val isListeningToRoom = isHost ||
            (!viewModel.isLiveJamLocallyPaused && !viewModel.isLiveJamListeningSolo)
        val canNextJamTrack = !hostDisconnected && (isHost || room.allowSkip) && room.queue.isNotEmpty()
        val session = baseSession.copy(
            isPlaying = !hostDisconnected && isPlayingRoomTrack && isListeningToRoom,
            extrapolatePosition = false,
            hostDisconnected = hostDisconnected,
            pendingInviteCount = viewModel.liveJamPendingInviteCount.takeIf { isHost } ?: 0,
            durationSeconds = durationSec,
            coverUrl = baseSession.coverUrl.ifBlank { matchedSong?.coverUrl.orEmpty() },
            positionSeconds = if (isHost && currentPlaybackSong?.id == room.trackId) {
                (playbackPositionMs / 1_000L).toInt()
            } else {
                (room.expectedPositionMs(
                    jamNowMs.coerceAtMost(room.hostLastSeenMs?.plus(60_000L) ?: Long.MAX_VALUE)
                ) / 1_000L).toInt()
                    .coerceAtMost(if (durationSec > 0) durationSec else Int.MAX_VALUE)
            }
        )
        val friendList = people.filter { it.id in connections.friends }
        val share = {
            val text = "Vào Live Jam \"${session.title}\" cùng mình nhé!\n" +
                "Mã phòng: ${formatLiveJamRoomCode(session.roomId)}\n${session.inviteLink}"
            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(android.content.Intent.EXTRA_TEXT, text)
            }
            context.startActivity(
                android.content.Intent.createChooser(send, null)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        LiveJamPanel(
            session = session,
            friends = friendList,
            onInviteFriend = { personId ->
                val targetName = friendList.firstOrNull { it.id == personId }?.name.orEmpty()
                viewModel.inviteFriendToLiveJam(personId, targetName, context)
            },
            onKickMember = { memberUid ->
                viewModel.kickLiveJamMember(memberUid, context)
            },
            isQueueDragging = isDraggingJamQueue,
            isBackdropBlurred = isAddSongSheetOpen,
            onShare = { share() },
            onSendEmoji = viewModel::sendLiveJamEmoji,
            onTogglePlay = {
                if (isHost && !hostDisconnected) {
                    if (currentPlaybackSong?.id == room.trackId && isPlaybackPlaying) onTogglePlayback()
                    else viewModel.toggleLiveJamPlayPause(currentPlaybackSong, playbackPositionMs)
                } else if (!isHost && !hostDisconnected && room.isPlaying && !viewModel.isLiveJamResyncing) {
                    if (session.isPlaying) {
                        viewModel.setLiveJamLocalPaused(true)
                        onTogglePlayback()
                    } else {
                        viewModel.resyncLiveJam()
                    }
                }
            },
            onNextTrack = { viewModel.playNextInLiveJam(room.trackId) },
            canNextTrack = canNextJamTrack,
            queueContent = {
                LiveJamSharedQueue(
                    room = room,
                    myUid = viewModel.myUid.orEmpty(),
                    playerSongs = (listOfNotNull(currentPlaybackSong) + playbackQueue).distinctBy { it.id },
                    onSearch = searchJamSongs,
                    onAdd = viewModel::addToLiveJamQueue,
                    onVote = viewModel::voteLiveJamTrack,
                    onMove = viewModel::moveLiveJamTrack,
                    onRemove = viewModel::removeLiveJamTrack,
                    onPlay = { viewModel.playNextInLiveJam(room.trackId, it) },
                    onSkip = { viewModel.playNextInLiveJam(room.trackId) },
                    onPermission = viewModel::setLiveJamPermission,
                    cachedCovers = jamQueueCoverCache,
                    onCacheCovers = { newCovers -> jamQueueCoverCache = jamQueueCoverCache + newCovers },
                    onResolveSongs = onResolveSongsByIds,
                    onPickerVisibleChange = { isAddSongSheetOpen = it },
                    onDraggingChange = { isDraggingJamQueue = it }
                )
            },
            canTogglePlay = !hostDisconnected && if (isHost) {
                room.trackId.isNotBlank() || currentPlaybackSong != null
            } else room.isPlaying && room.trackId.isNotBlank() && !viewModel.isLiveJamResyncing,
            onTransferHost = { viewModel.leaveLiveJam(it) },
            onLeave = { viewModel.leaveLiveJam() },
            onMinimize = { minimizedRoomId = room.roomId },
            onCloseRoom = viewModel::closeLiveJam
        )
    } else if (showSampleJam) {
        val sampleFriendSong = people.firstOrNull { !it.currentSongTitle.isNullOrBlank() }
        val sampleTitle = currentPlaybackSong?.title
            ?: sampleFriendSong?.currentSongTitle
            ?: "Phiên nghe cùng mẫu"
        val sampleArtist = currentPlaybackSong?.artistName
            ?: sampleFriendSong?.currentSongArtist
            ?: "GrandSoniq Live Jam"
        val sampleCover = currentPlaybackSong?.coverUrl
            ?: sampleFriendSong?.currentSongCover.orEmpty()
        val sampleDuration = when {
            currentPlaybackSong != null && playbackDurationMs > 0L -> (playbackDurationMs / 1_000L).toInt()
            currentPlaybackSong != null && currentPlaybackSong.duration > 0L -> (currentPlaybackSong.duration / 1_000L).toInt()
            else -> 210
        }
        val sampleSession = LiveJamSession(
            roomId = "sample-jam",
            title = "Phiên Nghe cùng mẫu",
            songTitle = sampleTitle,
            songArtist = sampleArtist,
            coverUrl = sampleCover,
            positionSeconds = if (currentPlaybackSong != null) (playbackPositionMs / 1_000L).toInt() else 12,
            durationSeconds = sampleDuration,
            isPlaying = if (currentPlaybackSong != null) isPlaybackPlaying else sampleJamPlaying,
            capacity = 6,
            members = listOf(
                LiveJamMember(
                    id = viewModel.myUid ?: "me",
                    name = "Bạn",
                    avatarUrl = userAvatarUrl.ifBlank { viewModel.profileAvatar },
                    isHost = true,
                    isMe = true
                ),
                LiveJamMember(
                    id = "sample_friend",
                    name = sampleFriendSong?.name ?: "Bạn mẫu",
                    avatarUrl = sampleFriendSong?.avatarUrl.orEmpty(),
                    isHost = false,
                    isMe = false
                )
            )
        )
        val queueCandidates = (listOfNotNull(currentPlaybackSong) + playbackQueue).distinctBy { it.id }
        LiveJamPanel(
            session = sampleSession,
            friends = people.filter { it.id in connections.friends },
            onInviteFriend = {
                android.widget.Toast.makeText(
                    context,
                    "Hãy tạo phòng Live Jam thật để mời bạn bè tham gia.",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            },
            onSendEmoji = { emoji ->
                android.widget.Toast.makeText(context, "Đã thả cảm xúc $emoji", android.widget.Toast.LENGTH_SHORT).show()
            },
            onTogglePlay = {
                if (currentPlaybackSong != null) {
                    onTogglePlayback()
                } else {
                    val songId = sampleFriendSong?.currentSongId?.trim().orEmpty()
                    if (songId.isNotEmpty()) {
                        onPlaySongById(songId, "Phiên Nghe cùng mẫu", 0L, true)
                    } else {
                        sampleJamPlaying = !sampleJamPlaying
                    }
                }
            },
            canTogglePlay = true,
            canNextTrack = queueCandidates.size > 1,
            onNextTrack = {
                val next = queueCandidates.firstOrNull { it.id != currentPlaybackSong?.id }
                if (next != null) onPlaySongById(next.id, "Phiên Nghe cùng mẫu", 0L, true)
            },
            queueSongs = queueCandidates,
            currentPlaybackSong = currentPlaybackSong,
            onSelectQueueSong = { song -> onPlaySongById(song.id, "Phiên Nghe cùng mẫu", 0L, true) },
            isSampleMode = true,
            onLeave = { showSampleJam = false },
            onMinimize = { showSampleJam = false },
            onCloseRoom = { showSampleJam = false }
        )
    }

    if (pendingSwitch != null) {
        SocialDialog("Chuyển phòng?", viewModel::cancelRoomSwitch) {
            Text("Bạn sẽ rời phòng Live Jam hiện tại. Nếu đang là chủ phòng, quyền chủ sẽ chuyển cho người khác.", color = Color.White, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.TextButton(onClick = viewModel::cancelRoomSwitch) { Text("Ở lại") }
                androidx.compose.material3.TextButton(onClick = viewModel::confirmRoomSwitch) { Text("Chuyển phòng") }
            }
        }
    }
}

@Composable
private fun FriendsOverview(
    people: List<FriendProfile>,
    profileAvatar: String,
    connections: FriendConnections,
    onSendReaction: (String, String) -> Unit = { _, _ -> },
    onListenTogether: (FriendProfile) -> Unit = {},
    weeklyDna: ntu.ntth.grandsoniq.feature.social.data.WeeklyMusicDna = ntu.ntth.grandsoniq.feature.social.data.WeeklyMusicDna(""),
    userAvatarUrl: String = "",
    onAvatarClick: (() -> Unit)? = null,
    onOpenOwnProfile: (() -> Unit)? = null,
    onOpenNotifications: (() -> Unit)? = null,
    unreadNotificationCount: Int = 0,
    scrollState: LazyListState = rememberLazyListState(),
    onAdd: () -> Unit,
    onOpenFriends: () -> Unit = {},
    onProfile: (String) -> Unit,
    onToggleFollow: (String) -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onCreateLiveJam: (String, Boolean, List<Song>, List<String>, () -> Unit) -> Unit = { _, _, _, _, _ -> },
    suggestedSongs: List<Song> = emptyList(),
    onSearchSongs: suspend (String) -> List<Song> = { emptyList() },
    onFindLiveJam: suspend () -> Result<LiveJamRoom?> = { Result.success(null) },
    inLiveJam: Boolean = false,
    onReturnToLiveJam: () -> Unit = {},
    onJoinLiveJamByCode: (String) -> Unit = {},
    onOpenBlend: () -> Unit = {},
    onTrySampleSession: (() -> Unit)? = null,
    onOpenCollabPlaylists: (() -> Unit)? = null,
    topOwners: List<CollabPlaylistItem> = emptyList(),
    onOpenMusicDna: (() -> Unit)? = null,
    myName: String = "",
    myUsername: String = "",
    myId: String = ""
) {
    val nowListening = people.filter { it.id in connections.friends && it.isNowPlaying }
    val trendingSuggestions = people
        .filter { it.id !in connections.following && it.id !in connections.friends }
        .sortedByDescending { it.trendingScore }
    var showDna by rememberSaveable { mutableStateOf(false) }
    if (showDna) MusicDnaSheet(weeklyDna, onDismiss = { showDna = false })
    val scope = rememberCoroutineScope()
    var showNotifications by rememberSaveable { mutableStateOf(false) }
    var showAccount by rememberSaveable { mutableStateOf(false) }
    if (showAccount) {
        AccountDialog(
            name = myName.ifBlank { "Tài khoản của bạn" },
            handle = myUsername.takeIf { it.isNotBlank() } ?: myId,
            avatarUrl = userAvatarUrl.ifBlank { profileAvatar },
            onOpenProfile = (onOpenOwnProfile ?: onAvatarClick)?.let { open -> { showAccount = false; open() } },
            onOpenDrawer = onAvatarClick?.takeIf { onOpenOwnProfile != null }?.let { open -> { showAccount = false; open() } },
            onOpenPrivacy = { showAccount = false; onOpenPrivacy() },
            onDismiss = { showAccount = false }
        )
    }
    var showCreateRoom by rememberSaveable { mutableStateOf(false) }
    var showExplore by rememberSaveable { mutableStateOf(false) }
    if (showCreateRoom) {
        CreateRoomDialog(
            friends = people.filter { it.id in connections.friends },
            suggestedSongs = suggestedSongs,
            onSearchSongs = onSearchSongs,
            onCreate = { name, isDiscoverable, selectedSongs, invitedIds ->
                onCreateLiveJam(name, isDiscoverable, selectedSongs, invitedIds) { showCreateRoom = false }
            },
            onDismiss = { showCreateRoom = false }
        )
    }
    if (showExplore) {
        ExploreRoomDialog(
            onFind = onFindLiveJam,
            onJoin = { roomId -> showExplore = false; onJoinLiveJamByCode(roomId) },
            onDismiss = { showExplore = false }
        )
    }
    val newFollowers = people.filter { it.id in connections.followBackSuggestions }
    if (showNotifications) {
        NotificationsDialog(
            followers = newFollowers,
            unreadNotificationCount = unreadNotificationCount,
            onFollowBack = onToggleFollow,
            onProfile = { id ->
                showNotifications = false
                onProfile(id)
            },
            onOpenAllNotifications = onOpenNotifications?.let { open -> { showNotifications = false; open() } },
            onDismiss = { showNotifications = false }
        )
    }

    GrandSoniqTabLayout(
        header = {
            FriendsTopBar(
                avatarUrl = userAvatarUrl.ifBlank { profileAvatar },
                onAvatarClick = { showAccount = true },
                onAddClick = onAdd,
                onFriendsClick = onOpenFriends
            )
        }
    ) { headerHeight ->
        LazyColumn(
            state = scrollState,
            modifier = Modifier.fillMaxSize().homeScrollBlur(),
            contentPadding = PaddingValues(top = headerHeight, bottom = HomeDesign.DockContentPadding)
        ) {
            item {
                ConnectMusicSection(
                    myAvatar = userAvatarUrl.ifBlank { profileAvatar },
                    friendAvatars = people.filter { it.id in connections.friends }.map { it.avatarUrl }.take(3),
                    onBlend = onOpenBlend,
                    onMusicDna = { if (onOpenMusicDna != null) onOpenMusicDna() else showDna = true },
                    onCollabPlaylists = onOpenCollabPlaylists,
                    topOwners = topOwners
                )
            }
            item { IncomingReactionsSection(people, Modifier.padding(horizontal = SidePadding)) }
            item { BlendInviteSection(people, Modifier.padding(horizontal = SidePadding)) }
            item {
                LiveJamPromoCard(
                    inRoom = inLiveJam,
                    onReturn = onReturnToLiveJam,
                    onCreate = { showCreateRoom = true },
                    onJoinRandom = { showExplore = true },
                    onJoinByCode = onJoinLiveJamByCode,
                    modifier = Modifier.padding(horizontal = SidePadding).padding(top = 14.dp)
                )
            }
            if (nowListening.isNotEmpty()) {
                item {
                    NowListeningCard(
                        listening = nowListening,
                        onProfile = onProfile,
                        onReaction = onSendReaction,
                        onListenTogether = onListenTogether,
                        onTrySample = onTrySampleSession,
                        onOpenPrivacy = onOpenPrivacy,
                        modifier = Modifier.padding(horizontal = SidePadding).padding(top = 16.dp)
                    )
                }
            }
            if (trendingSuggestions.isNotEmpty()) {
                item {
                    PeopleSection(
                        title = "Gợi ý kết nối",
                        subtitle = "Tìm thêm người để chia sẻ âm nhạc.",
                        people = trendingSuggestions.take(2),
                        onProfile = onProfile,
                        followerIds = connections.followers
                    ) { person ->
                        FollowPill("Follow") {
                            onToggleFollow(person.id)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendsTopBar(
    avatarUrl: String,
    onAvatarClick: (() -> Unit)?,
    onAddClick: () -> Unit,
    onFriendsClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Background)
            .statusBarsPadding()
            .padding(horizontal = SidePadding, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier
                .size(48.dp)
                .border(2.dp, androidx.compose.ui.graphics.Brush.linearGradient(listOf(Accent, Color(0xFF9B87F5))), CircleShape)
                .padding(3.dp)
                .clip(CircleShape)
                .clickable(enabled = onAvatarClick != null, role = Role.Button) { onAvatarClick?.invoke() }
                .semantics { contentDescription = "Tài khoản" },
            contentAlignment = Alignment.Center
        ) {
            FriendAvatar(avatarUrl, 42.dp)
        }
        Text(
            "Bạn bè", modifier = Modifier.weight(1f), color = Foreground,
            fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1
        )
        HeaderCircleButton("Thêm bạn bè", onAddClick) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(GrandSoniqIcons.PersonOutline, contentDescription = null, tint = Foreground, modifier = Modifier.size(22.dp))
                Text("+", color = Foreground, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
        HeaderCircleButton("Danh sách bạn bè", onFriendsClick) {
            Icon(GrandSoniqIcons.Group, contentDescription = null, tint = Foreground, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun HeaderCircleButton(label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Panel)
            .border(1.dp, Border, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
internal fun SocialDialog(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        val shape = RoundedCornerShape(24.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Color(0xFF17171F))
                .border(1.dp, Border, shape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    modifier = Modifier.weight(1f).semantics { heading() },
                    color = Foreground,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(NowRow)
                        .border(1.dp, Border, RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button, onClick = onDismiss)
                        .semantics { contentDescription = "Đóng" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(GrandSoniqIcons.Close, contentDescription = null, tint = Foreground, modifier = Modifier.size(18.dp))
                }
            }
            content()
        }
    }
}

@Composable
private fun DialogWideButton(label: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF2A2438))
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        icon()
        Text(label, color = Foreground, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AccountDialog(
    name: String,
    handle: String,
    avatarUrl: String,
    onOpenProfile: (() -> Unit)?,
    onOpenDrawer: (() -> Unit)?,
    onOpenPrivacy: () -> Unit,
    onDismiss: () -> Unit
) {
    SocialDialog(name, onDismiss) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(NowRow)
                .clickable(enabled = onOpenProfile != null, role = Role.Button) { onOpenProfile?.invoke() }
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FriendAvatar(avatarUrl, 40.dp, name = name)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (handle.isNotBlank()) {
                    Text(
                        "@$handle",
                        color = Foreground,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text("Xem hồ sơ", color = Muted, fontSize = 12.sp)
            }
        }
        if (onOpenDrawer != null) {
            DialogWideButton("Menu & Cài đặt", onOpenDrawer) {
                Icon(GrandSoniqIcons.Settings, contentDescription = null, tint = Foreground, modifier = Modifier.size(16.dp))
            }
        }
        DialogWideButton("Quyền riêng tư", onOpenPrivacy) { NowIcon(NowGlyph.Lock, Foreground, 16.dp) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateRoomDialog(
    friends: List<FriendProfile> = emptyList(),
    suggestedSongs: List<Song> = emptyList(),
    onSearchSongs: suspend (String) -> List<Song> = { emptyList() },
    onCreate: (name: String, isDiscoverable: Boolean, songs: List<Song>, invitedIds: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var isDiscoverable by rememberSaveable { mutableStateOf(true) }
    val validRoomName = name.trim().length in 1..40
    var activeTab by rememberSaveable { mutableStateOf(0) } // 0: Thêm nhạc, 1: Bạn bè
    var songQuery by rememberSaveable { mutableStateOf("") }
    var friendQuery by rememberSaveable { mutableStateOf("") }
    var selectedSongs by remember { mutableStateOf(suggestedSongs.take(1)) }
    var invitedFriendIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var remoteSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var loadingSongs by remember { mutableStateOf(false) }

    LaunchedEffect(songQuery) {
        val clean = songQuery.trim()
        loadingSongs = true
        try {
            if (clean.isNotEmpty()) kotlinx.coroutines.delay(240L)
            remoteSongs = onSearchSongs(clean)
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (_: Exception) {
            remoteSongs = emptyList()
        } finally {
            loadingSongs = false
        }
    }

    val availableSongs = remember(suggestedSongs, remoteSongs, songQuery) {
        val merged = (suggestedSongs + remoteSongs).distinctBy { it.id }
        val key = searchKey(songQuery)
        if (key.isEmpty()) merged
        else merged.filter {
            searchKey(it.title).contains(key) || searchKey(it.artistName).contains(key)
        }
    }

    val filteredFriends = remember(friends, friendQuery) {
        val key = searchKey(friendQuery)
        if (key.isEmpty()) friends
        else friends.filter {
            searchKey(it.name).contains(key) || searchKey(it.username).contains(key)
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetShape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    val roomNameStyle = LocalTextStyle.current.copy(
        color = Foreground,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = Color.Transparent,
        scrimColor = Color.Black.copy(alpha = 0.45f),
        contentColor = Foreground,
        shape = sheetShape
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 656.dp)
                .clip(sheetShape)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF1A2029), Color(0xFF111419), Color(0xFF0B0D11))
                    )
                )
                .drawWithCache {
                    val limeGlow = Brush.radialGradient(
                        colors = listOf(Accent.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.85f, 0f),
                        radius = size.width * 0.7f
                    )
                    val blueGlow = Brush.radialGradient(
                        colors = listOf(Color(0xFF5CA5F0).copy(alpha = 0.15f), Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.06f),
                        radius = size.width * 0.65f
                    )
                    onDrawBehind {
                        drawRect(limeGlow)
                        drawRect(blueGlow)
                    }
                }
                .border(1.dp, Color.White.copy(alpha = 0.20f), sheetShape)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .padding(top = 10.dp, bottom = 6.dp)
                        .align(Alignment.CenterHorizontally)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.28f))
                )

                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Accent.copy(alpha = 0.14f))
                                .border(1.dp, Accent.copy(alpha = 0.34f), CircleShape)
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Accent)
                            )
                            Text(
                                text = "LIVE JAM · TỐI ĐA 6 NGƯỜI",
                                color = Accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tạo phòng Live Jam",
                            color = Foreground,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.09f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                            .clickable(role = Role.Button, onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = GrandSoniqIcons.Close,
                            contentDescription = "Đóng",
                            tint = Foreground,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Room name + 2 Segmented Tabs
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        textStyle = roomNameStyle,
                        cursorBrush = SolidColor(Accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        decorationBox = { field ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(Color.White.copy(alpha = 0.07f))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(15.dp))
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (name.isEmpty()) {
                                        Text(
                                            text = "Đặt tên phòng...",
                                            color = Color.White.copy(alpha = 0.45f),
                                            style = roomNameStyle,
                                            maxLines = 1
                                        )
                                    }
                                    field()
                                }
                                Icon(
                                    imageVector = GrandSoniqIcons.Edit,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.45f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    )

                    // 2 Lựa chọn: Công khai / Riêng tư (lưu vào is_discoverable)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CreateRoomVisibilityOption(
                                label = "Công khai",
                                icon = GrandSoniqIcons.Public,
                                selected = isDiscoverable,
                                accentHighlight = true,
                                onClick = { isDiscoverable = true },
                                modifier = Modifier.weight(1f)
                            )
                            CreateRoomVisibilityOption(
                                label = "Riêng tư",
                                icon = GrandSoniqIcons.Lock,
                                selected = !isDiscoverable,
                                accentHighlight = false,
                                onClick = { isDiscoverable = false },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            text = if (isDiscoverable) {
                                "Mọi người có thể tìm thấy và tham gia phòng này."
                            } else {
                                "Chỉ bạn bè được mời hoặc người có mã phòng mới vào được."
                            },
                            color = Color.White.copy(alpha = 0.56f),
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CreateRoomTabPill(
                            label = "Thêm nhạc",
                            badge = "${selectedSongs.size}",
                            selected = activeTab == 0,
                            onClick = { activeTab = 0 },
                            modifier = Modifier.weight(1f)
                        )
                        CreateRoomTabPill(
                            label = "Bạn bè",
                            badge = "${invitedFriendIds.size}/5",
                            selected = activeTab == 1,
                            onClick = { activeTab = 1 },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Tab Content
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 240.dp, max = 310.dp)
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (activeTab == 0) {
                        CreateRoomSearchBox(
                            value = songQuery,
                            onValueChange = { songQuery = it },
                            placeholder = "Tìm trong bài hát gợi ý..."
                        )

                        if (loadingSongs && availableSongs.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Đang tải bài hát gợi ý...", color = Muted, fontSize = 13.sp)
                            }
                        } else if (availableSongs.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Không tìm thấy bài hát phù hợp.", color = Muted, fontSize = 13.sp)
                            }
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(bottom = 8.dp)
                            ) {
                                items(availableSongs, key = { it.id }) { song ->
                                    val orderIdx = selectedSongs.indexOfFirst { it.id == song.id }
                                    val isPicked = orderIdx >= 0
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(
                                                if (isPicked) Accent.copy(alpha = 0.14f)
                                                else Color.White.copy(alpha = 0.05f)
                                            )
                                            .border(
                                                1.dp,
                                                if (isPicked) Accent.copy(alpha = 0.48f) else Color.White.copy(alpha = 0.08f),
                                                RoundedCornerShape(16.dp)
                                            )
                                            .clickable {
                                                selectedSongs = if (isPicked) {
                                                    selectedSongs.filterNot { it.id == song.id }
                                                } else {
                                                    selectedSongs + song
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        GrandSoniqArtwork(
                                            url = song.coverUrl,
                                            modifier = Modifier.size(44.dp),
                                            shape = RoundedCornerShape(11.dp),
                                            fallbackIcon = GrandSoniqIcons.MusicNote
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                if (isPicked) {
                                                    Text(
                                                        text = if (orderIdx == 0) "PHÁT ĐẦU" else "#${orderIdx + 1}",
                                                        color = Accent,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                }
                                                Text(
                                                    text = song.title,
                                                    color = Foreground,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = song.artistName,
                                                color = Muted,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(if (isPicked) Accent else Color.White.copy(alpha = 0.10f))
                                                .border(
                                                    1.dp,
                                                    if (isPicked) Accent else Color.White.copy(alpha = 0.18f),
                                                    CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (isPicked) GrandSoniqIcons.Check else GrandSoniqIcons.Add,
                                                contentDescription = null,
                                                tint = if (isPicked) Background else Foreground,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Dãy 6 vị trí thành viên trực quan
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                                .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(Accent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Bạn", color = Background, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                                }
                                repeat(5) { idx ->
                                    val invitedFriend = invitedFriendIds.getOrNull(idx)?.let { fid ->
                                        friends.firstOrNull { it.id == fid }
                                    }
                                    if (invitedFriend != null) {
                                        FriendAvatar(
                                            url = invitedFriend.avatarUrl,
                                            size = 32.dp,
                                            name = invitedFriend.name,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .border(1.dp, Accent, CircleShape)
                                                .clickable(role = Role.Button) {
                                                    invitedFriendIds = invitedFriendIds.filterNot { it == invitedFriend.id }
                                                }
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("+", color = Color.White.copy(alpha = 0.35f), fontSize = 13.sp)
                                        }
                                    }
                                }
                            }
                            Text(
                                text = "Bạn · ${invitedFriendIds.size} lời mời",
                                color = Accent,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        CreateRoomSearchBox(
                            value = friendQuery,
                            onValueChange = { friendQuery = it },
                            placeholder = "Tìm tên bạn bè để mời..."
                        )

                        if (filteredFriends.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (friends.isEmpty()) "Chưa có bạn bè để mời." else "Không tìm thấy bạn bè phù hợp.",
                                    color = Muted,
                                    fontSize = 13.sp
                                )
                            }
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(bottom = 8.dp)
                            ) {
                                items(filteredFriends, key = { it.id }) { friend ->
                                    val isInvited = friend.id in invitedFriendIds
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(
                                                if (isInvited) Accent.copy(alpha = 0.14f)
                                                else Color.White.copy(alpha = 0.05f)
                                            )
                                            .border(
                                                1.dp,
                                                if (isInvited) Accent.copy(alpha = 0.48f) else Color.White.copy(alpha = 0.08f),
                                                RoundedCornerShape(16.dp)
                                            )
                                            .clickable {
                                                invitedFriendIds = when {
                                                    isInvited -> invitedFriendIds.filterNot { it == friend.id }
                                                    invitedFriendIds.size < 5 -> invitedFriendIds + friend.id
                                                    else -> invitedFriendIds
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        GrandSoniqArtwork(
                                            url = friend.avatarUrl,
                                            modifier = Modifier.size(40.dp),
                                            shape = CircleShape,
                                            fallbackIcon = GrandSoniqIcons.Person
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = friend.name,
                                                color = Foreground,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = friend.currentSongTitle?.takeIf { it.isNotBlank() }
                                                    ?.let { "Đang nghe: $it" }
                                                    ?: "Bạn bè",
                                                color = Muted,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isInvited) Accent else Color.White.copy(alpha = 0.10f),
                                            border = BorderStroke(
                                                1.dp,
                                                if (isInvited) Accent else Color.White.copy(alpha = 0.18f)
                                            )
                                        ) {
                                            Text(
                                                text = if (isInvited) "✓ Đã mời" else "Mời",
                                                color = if (isInvited) Background else Foreground,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Footer CTA
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0B0D11).copy(alpha = 0.92f))
                        .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(0.dp))
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    val summaryParts = buildList {
                        if (selectedSongs.isNotEmpty()) add("${selectedSongs.size} bài")
                        if (invitedFriendIds.isNotEmpty()) add("${invitedFriendIds.size} lời mời")
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(CircleShape)
                            .background(if (validRoomName) Accent else Accent.copy(alpha = 0.35f))
                            .clickable(enabled = validRoomName, role = Role.Button) {
                                onCreate(name.trim(), isDiscoverable, selectedSongs, invitedFriendIds)
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                    ) {
                        Text(
                            text = when {
                                name.isBlank() -> "Nhập tên phòng để bắt đầu"
                                !validRoomName -> "Tên phòng tối đa 40 ký tự"
                                else -> "Bắt đầu Live Jam"
                            },
                            color = Background,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        if (summaryParts.isNotEmpty()) {
                            Text(
                                text = summaryParts.joinToString(" · "),
                                color = Background,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.14f))
                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateRoomVisibilityOption(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accentHighlight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        selected && accentHighlight -> Accent.copy(alpha = 0.16f)
        selected -> Color.White.copy(alpha = 0.13f)
        else -> Color.Transparent
    }
    val borderColor = when {
        selected && accentHighlight -> Accent.copy(alpha = 0.42f)
        selected -> Color.White.copy(alpha = 0.24f)
        else -> Color.Transparent
    }
    val contentColor = when {
        selected && accentHighlight -> Accent
        selected -> Foreground
        else -> Muted
    }
    Row(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(bgColor)
            .then(
                if (selected) Modifier.border(1.dp, borderColor, RoundedCornerShape(11.dp))
                else Modifier
            )
            .clickable(role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            color = contentColor,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun CreateRoomTabPill(
    label: String,
    badge: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.Transparent)
            .then(
                if (selected) Modifier.border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                else Modifier
            )
            .clickable(role = Role.Tab, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        Text(
            text = label,
            color = if (selected) Foreground else Muted,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = badge,
            color = if (selected) Background else Foreground,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier
                .clip(CircleShape)
                .background(if (selected) Accent else Color.White.copy(alpha = 0.12f))
                .padding(horizontal = 7.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun CreateRoomSearchBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    val searchStyle = LocalTextStyle.current.copy(
        color = Foreground,
        fontSize = 12.5.sp,
        lineHeight = 18.sp
    )
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = searchStyle,
        cursorBrush = SolidColor(Accent),
        decorationBox = { field ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(Color.Black.copy(alpha = 0.28f))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(13.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = GrandSoniqIcons.Search,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.50f),
                    modifier = Modifier.size(16.dp)
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = Color.White.copy(alpha = 0.45f),
                            style = searchStyle,
                            maxLines = 1
                        )
                    }
                    field()
                }
            }
        }
    )
}

@Composable
private fun ExploreRoomDialog(
    onFind: suspend () -> Result<LiveJamRoom?>,
    onJoin: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var loading by remember { mutableStateOf(true) }
    var room by remember { mutableStateOf<LiveJamRoom?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        onFind()
            .onSuccess {
                room = it
                errorMessage = null
            }
            .onFailure {
                room = null
                errorMessage = it.localizedMessage ?: "Không thể tải danh sách phòng lúc này."
            }
        loading = false
    }
    SocialDialog("Khám phá phòng Jam", onDismiss) {
        val found = room
        Text(
            when {
                loading -> "Đang tìm phòng…"
                errorMessage != null -> errorMessage.orEmpty()
                found == null -> "Hiện chưa có phòng nào còn chỗ trống."
                else -> "Một phòng đang mở để bạn tham gia."
            },
            color = Muted,
            fontSize = 13.sp
        )
        if (found != null) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(NowRow).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF2A2438)),
                    contentAlignment = Alignment.Center
                ) { WaveformBars(color = JamLilac) }
                Column(Modifier.weight(1f)) {
                    Text(
                        found.title.ifBlank { "Phòng Live Jam" },
                        color = Foreground, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text("${found.memberIds.size}/${found.maxMembers} người", color = Muted, fontSize = 12.sp)
                }
                Box(
                    Modifier
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Accent)
                        .clickable(role = Role.Button) { onJoin(found.roomId) }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Tham gia", color = Background, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun NotificationsDialog(
    followers: List<FriendProfile>,
    unreadNotificationCount: Int,
    onFollowBack: (String) -> Unit,
    onProfile: (String) -> Unit,
    onOpenAllNotifications: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    SocialDialog("Thông báo", onDismiss) {
        if (followers.isEmpty()) {
            val emptyMsg = if (unreadNotificationCount > 0) {
                "Bạn có $unreadNotificationCount thông báo mới trong hộp thông báo."
            } else {
                "Chưa có thông báo mới"
            }
            FriendsMessage(emptyMsg, Modifier.padding(vertical = 8.dp))
        }
        LazyColumn(
            Modifier.heightIn(max = 360.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(followers, key = { it.id }) { person ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(NowRow)
                        .clickable(role = Role.Button) { onProfile(person.id) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FriendAvatar(person.avatarUrl, 40.dp, name = person.name)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        FriendName(person.name)
                        Text("đã theo dõi bạn.", color = Muted, fontSize = 12.sp)
                    }
                    FollowPill("Theo dõi lại") { onFollowBack(person.id) }
                }
            }
        }
        if (onOpenAllNotifications != null) {
            val label = if (unreadNotificationCount > 0) {
                "Xem tất cả thông báo ($unreadNotificationCount)"
            } else {
                "Xem tất cả thông báo"
            }
            DialogWideButton(label, onOpenAllNotifications) {
                BellIcon(unreadNotificationCount > 0)
            }
        }
    }
}

@Composable
private fun BellIcon(hasUnread: Boolean) {
    Canvas(Modifier.size(22.dp)) {
        val u = size.width / 24f
        val stroke = Stroke(width = 1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val bell = Path().apply {
            moveTo(4f * u, 17f * u)
            cubicTo(6f * u, 15f * u, 6f * u, 13f * u, 6f * u, 9.5f * u)
            cubicTo(6f * u, 1.5f * u, 18f * u, 1.5f * u, 18f * u, 9.5f * u)
            cubicTo(18f * u, 13f * u, 18f * u, 15f * u, 20f * u, 17f * u)
            close()
        }
        drawPath(bell, Foreground, style = stroke)
        drawLine(Foreground, Offset(10f * u, 21f * u), Offset(14f * u, 21f * u), 1.8f * u, StrokeCap.Round)
        if (hasUnread) drawCircle(Accent, radius = 3.5f * u, center = Offset(19f * u, 4f * u))
    }
}

@Composable
private fun FriendsHero(onInvite: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(GrandSoniqIcons.Group, contentDescription = null, tint = Accent, modifier = Modifier.size(16.dp))
            Text(
                "KHÔNG GIAN XÃ HỘI",
                color = Accent,
                fontSize = 12.sp,
                letterSpacing = 1.6.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            buildAnnotatedString {
                append(stringResource(R.string.nav_friends))
                withStyle(SpanStyle(color = Accent)) { append(".") }
            },
            modifier = Modifier.padding(top = 8.dp).semantics { heading() },
            color = Foreground,
            fontSize = 40.sp,
            lineHeight = 46.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Kết nối và chia sẻ âm nhạc với bạn bè.",
                modifier = Modifier.weight(1f),
                color = Muted,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
            Box(
                Modifier
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Accent)
                    .clickable(role = Role.Button, onClick = onInvite)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("+  Mời bạn bè", color = Background, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private val NowCard = Color(0xFF17171F)
private val NowRow = Color(0xFF20202A)
private val NowTint = Accent.copy(alpha = 0.12f)

private enum class NowGlyph { Heart, Headphones, Play, Lock }

@Composable
private fun NowIcon(glyph: NowGlyph, tint: Color, size: Dp, filled: Boolean = false) {
    Canvas(Modifier.size(size)) {
        val u = this.size.width / 24f
        val line = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (glyph) {
            NowGlyph.Heart -> {
                val heart = Path().apply {
                    moveTo(12f * u, 20f * u)
                    cubicTo(-4f * u, 10f * u, 6f * u, -1f * u, 12f * u, 7f * u)
                    cubicTo(18f * u, -1f * u, 28f * u, 10f * u, 12f * u, 20f * u)
                    close()
                }
                if (filled) drawPath(heart, tint)
                drawPath(heart, tint, style = line)
            }
            NowGlyph.Headphones -> {
                val band = Path().apply {
                    moveTo(4f * u, 18f * u)
                    lineTo(4f * u, 12f * u)
                    cubicTo(4f * u, 1.5f * u, 20f * u, 1.5f * u, 20f * u, 12f * u)
                    lineTo(20f * u, 18f * u)
                }
                drawPath(band, tint, style = line)
                listOf(5.5f, 18.5f).forEach { x ->
                    drawLine(tint, Offset(x * u, 15f * u), Offset(x * u, 19f * u), 4f * u, StrokeCap.Round)
                }
            }
            NowGlyph.Play -> {
                val triangle = Path().apply {
                    moveTo(7f * u, 4f * u)
                    lineTo(19f * u, 12f * u)
                    lineTo(7f * u, 20f * u)
                    close()
                }
                drawPath(triangle, tint, style = line)
            }
            NowGlyph.Lock -> {
                val body = Path().apply {
                    moveTo(5f * u, 11f * u)
                    lineTo(19f * u, 11f * u)
                    lineTo(19f * u, 21f * u)
                    lineTo(5f * u, 21f * u)
                    close()
                    moveTo(8f * u, 11f * u)
                    lineTo(8f * u, 8f * u)
                    cubicTo(8f * u, 2f * u, 16f * u, 2f * u, 16f * u, 8f * u)
                    lineTo(16f * u, 11f * u)
                }
                drawPath(body, tint, style = line)
            }
        }
    }
}

@Composable
private fun NowListeningCard(
    listening: List<FriendProfile>,
    onProfile: (String) -> Unit,
    onReaction: (String, String) -> Unit,
    onListenTogether: (FriendProfile) -> Unit,
    onTrySample: (() -> Unit)?,
    onOpenPrivacy: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(NowCard)
            .border(1.dp, Border, RoundedCornerShape(20.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(NowTint),
                contentAlignment = Alignment.Center
            ) { WaveformBars(color = Accent) }
            Column(Modifier.weight(1f)) {
                Text(
                    "Đang nghe",
                    modifier = Modifier.semantics { heading() },
                    color = Foreground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text("Hoạt động nghe của bạn bè", color = Muted, fontSize = 12.sp)
            }
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(NowTint).padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Accent))
                Text("${listening.size} đang nghe", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (listening.isEmpty()) {
            FriendsMessage("Chưa có bạn bè nào đang nghe", Modifier.padding(horizontal = 4.dp, vertical = 8.dp))
        }
        listening.forEach { person ->
            NowListeningRow(
                person = person,
                onOpenProfile = { onProfile(person.id) },
                onReaction = { emoji -> onReaction(person.id, emoji) },
                onListenTogether = { onListenTogether(person) }
            )
        }

    }
}

@Composable
private fun NowListeningRow(
    person: FriendProfile,
    onOpenProfile: () -> Unit,
    onReaction: (String) -> Unit,
    onListenTogether: () -> Unit
) {
    var liked by remember(person.id, person.recentReactionEmoji) {
        mutableStateOf(person.recentReactionEmoji == "💚")
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(NowRow)
            .clickable(onClick = onOpenProfile)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box {
            FriendAvatar(person.avatarUrl, 42.dp, name = person.name)
            Box(
                Modifier.align(Alignment.BottomEnd).size(12.dp).clip(CircleShape)
                    .background(Accent).border(2.dp, NowRow, CircleShape)
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            FriendName(person.name)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WaveformBars(color = Accent.copy(alpha = 0.7f))
                Text(
                    listOfNotNull(person.currentSongTitle, person.currentSongArtist?.takeIf { it.isNotBlank() })
                        .joinToString(" · "),
                    color = Muted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x14FFFFFF))
                .clickable(role = Role.Button) {
                    liked = true
                    onReaction("💚")
                }
                .semantics { contentDescription = "Gửi tim" },
            contentAlignment = Alignment.Center
        ) {
            NowIcon(NowGlyph.Heart, if (liked) Accent else Foreground, 18.dp, filled = liked)
        }
        NowPillButton("Nghe cùng", NowGlyph.Headphones, onClick = onListenTogether)
    }
}

@Composable
private fun NowPillButton(label: String, glyph: NowGlyph, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(NowTint)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        NowIcon(glyph, Accent, 16.dp)
        Text(label, color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
internal fun WaveformBars(modifier: Modifier = Modifier, color: Color = Accent) {
    Row(
        modifier.height(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        listOf(6, 12, 18, 10, 14, 7).forEach { h ->
            Box(Modifier.width(2.dp).height(h.dp).clip(RoundedCornerShape(1.dp)).background(color))
        }
    }
}

@Composable
private fun LiveJamPromoCard(
    inRoom: Boolean,
    onReturn: () -> Unit,
    onCreate: () -> Unit,
    onJoinRandom: () -> Unit,
    onJoinByCode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCodeDialog by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    if (showCodeDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showCodeDialog = false },
            title = { Text("Nhập mã phòng") },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (code.isNotBlank()) {
                            onJoinByCode(code)
                            showCodeDialog = false
                            code = ""
                        }
                    }),
                    placeholder = { Text("VD: T482913 hoặc liên kết") }
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    enabled = code.isNotBlank(),
                    onClick = {
                        onJoinByCode(code)
                        showCodeDialog = false
                        code = ""
                    }
                ) { Text("Vào phòng") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showCodeDialog = false }) { Text("Hủy") }
            }
        )
    }
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF2A1F47), Color(0xFF1B1728))))
            .border(1.dp, Border, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.fillMaxWidth()) {
            JamArtwork(Modifier.align(Alignment.TopEnd).size(140.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(Color(0x1FD9CCFF))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WaveformBars(color = JamLilac)
                    Text("PHÒNG NGHE", color = JamLilac, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    stringResource(R.string.social_live_jam),
                    modifier = Modifier.semantics { heading() },
                    color = Foreground,
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text("Nghe nhạc cùng nhau\ntheo thời gian thực.", color = Color(0xFFCFC8E2), fontSize = 13.sp, lineHeight = 18.sp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(GrandSoniqIcons.Group, contentDescription = null, tint = Muted, modifier = Modifier.size(14.dp))
                    Text("Tối đa 6 người", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(JamLilac)
                .clickable(role = Role.Button, onClick = if (inRoom) onReturn else onCreate),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(if (inRoom) "Quay lại phòng" else "+   Tạo phòng", color = Color(0xFF1E1A2E), fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        if (!inRoom) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            JamSecondaryPill("Vào ngẫu nhiên", onJoinRandom, Modifier.weight(1f)) { ShuffleGlyph() }
            JamSecondaryPill("Nhập mã", { showCodeDialog = true }, Modifier.weight(1f)) {
                Icon(GrandSoniqIcons.Link, contentDescription = null, tint = Foreground, modifier = Modifier.size(18.dp))
            }
        }
    }
}

private val JamLilac = Color(0xFFD9CCFF)

@Composable
private fun JamSecondaryPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    Row(
        modifier
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x1FFFFFFF))
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        icon()
        Text(label, color = Foreground, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun ShuffleGlyph() {
    Canvas(Modifier.size(18.dp)) {
        val u = size.width / 24f
        val path = Path().apply {
            moveTo(3f * u, 6f * u)
            lineTo(7f * u, 6f * u)
            lineTo(16f * u, 18f * u)
            lineTo(21f * u, 18f * u)
            moveTo(3f * u, 18f * u)
            lineTo(7f * u, 18f * u)
            lineTo(16f * u, 6f * u)
            lineTo(21f * u, 6f * u)
            moveTo(18f * u, 3f * u)
            lineTo(21f * u, 6f * u)
            lineTo(18f * u, 9f * u)
            moveTo(18f * u, 15f * u)
            lineTo(21f * u, 18f * u)
            lineTo(18f * u, 21f * u)
        }
        drawPath(path, Foreground, style = Stroke(2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Đĩa than và tai nghe vẽ bằng Canvas; thay bằng ảnh drawable khi có file 3D. */
@Composable
internal fun JamArtwork(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val u = size.width / 100f
        val disc = Offset(48f * u, 55f * u)
        drawCircle(Color(0xFF0E0C14), 33f * u, disc)
        listOf(27f, 21f, 16f).forEach { r ->
            drawCircle(Color(0x22FFFFFF), r * u, disc, style = Stroke(0.8f * u))
        }
        drawCircle(Accent, 10f * u, disc)
        drawCircle(Color(0xFF0E0C14), 2f * u, disc)
        drawArc(
            color = Accent,
            startAngle = 190f,
            sweepAngle = 165f,
            useCenter = false,
            topLeft = Offset(16f * u, 8f * u),
            size = Size(68f * u, 72f * u),
            style = Stroke(6f * u, cap = StrokeCap.Round)
        )
        listOf(10f, 76f).forEach { x ->
            drawRoundRect(Accent, Offset(x * u, 38f * u), Size(15f * u, 30f * u), CornerRadius(7f * u))
        }
    }
}

@Composable
private fun PeopleSection(
    title: String,
    subtitle: String,
    people: List<FriendProfile>,
    onProfile: (String) -> Unit,
    onSeeAll: (() -> Unit)? = null,
    followerIds: Set<String> = emptySet(),
    trailing: @Composable (FriendProfile) -> Unit
) {
    Column(Modifier.padding(horizontal = SidePadding).padding(top = 22.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FriendSectionTitle(title)
                Text(subtitle, color = Muted, fontSize = 12.sp)
            }
            if (onSeeAll != null) {
                Row(
                    Modifier.heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onSeeAll),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Xem tất cả", color = Foreground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Icon(GrandSoniqIcons.ChevronRight, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
                }
            }
        }
        val shape = RoundedCornerShape(18.dp)
        Column(
            Modifier
                .padding(top = 10.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(Color(0xFF17171F))
                .border(1.dp, Border, shape)
                .padding(horizontal = 12.dp)
        ) {
            people.forEachIndexed { index, person ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { onProfile(person.id) }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FriendAvatar(person.avatarUrl, 40.dp, name = person.name)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        FriendName(person.name)
                        val line = when {
                            person.id in followerIds -> "Đang theo dõi bạn"
                            person.username != person.id -> "@${person.username}"
                            else -> stringResource(
                                R.string.social_followers_compact,
                                formatCompact(person.followerCount.toLong())
                            )
                        }
                        Text(line, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    trailing(person)
                }
                if (index < people.lastIndex) HorizontalDivider(color = Border)
            }
        }
    }
}

@Composable
private fun FriendBadge() {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Accent.copy(alpha = 0.12f))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(GrandSoniqIcons.Check, contentDescription = null, tint = Accent, modifier = Modifier.size(14.dp))
        Text("Bạn bè", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FollowPill(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF2A2A36))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Foreground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

private enum class ConnectGlyph { Blend, Dna, Playlist }

@Composable
private fun ConnectMusicSection(
    myAvatar: String,
    friendAvatars: List<String>,
    onBlend: () -> Unit,
    onMusicDna: () -> Unit,
    onCollabPlaylists: (() -> Unit)?,
    topOwners: List<CollabPlaylistItem>
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = SidePadding).padding(top = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FriendSectionTitle("Âm nhạc kết nối")
        // Blend: hai vòng gu nhạc lồng vào nhau
        ArtTile(
            title = "Blend", subtitle = "Hai gu nhạc, một giai điệu chung",
            colors = listOf(Color(0xFF4A2360), Color(0xFF8E3B74)),
            modifier = Modifier.fillMaxWidth().height(148.dp), onClick = onBlend,
            art = {
                val y = size.height * 0.42f
                listOf(Color(0xFFFFB3DE) to 0.66f, Color(0xFFC9B6FF) to 0.82f).forEach { (color, x) ->
                    val center = Offset(size.width * x, y)
                    drawCircle(color.copy(alpha = 0.22f), 46.dp.toPx(), center)
                    repeat(4) {
                        drawCircle(color.copy(alpha = 0.35f), (46 + it * 9).dp.toPx(), center, style = Stroke(1.dp.toPx()))
                    }
                }
            }
        ) { AvatarCluster(listOf(myAvatar) + friendAvatars.take(1)) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Playlist cộng tác: các nốt của từng người nối thành một chuỗi
            ArtTile(
                title = "Playlist cộng tác", subtitle = "Cùng nhau thêm bài",
                colors = listOf(Color(0xFF12394A), Color(0xFF25697A)),
                modifier = Modifier.weight(1f).height(164.dp), onClick = onCollabPlaylists,
                art = {
                    val points = listOf(0.45f to 0.34f, 0.62f to 0.16f, 0.76f to 0.38f, 0.92f to 0.2f)
                        .map { Offset(size.width * it.first, size.height * it.second) }
                    points.zipWithNext().forEach { (a, b) ->
                        drawLine(Color(0xFF8EF0E0).copy(alpha = 0.55f), a, b, 2.dp.toPx())
                    }
                    points.forEach { drawCircle(Color(0xFF8EF0E0), 4.dp.toPx(), it) }
                }
            ) {
                if (topOwners.isEmpty()) AvatarCluster(listOf(myAvatar) + friendAvatars.take(2))
                else TopOwnerAvatars(topOwners)
            }
            // Music DNA: các vạch nhịp của riêng mình
            ArtTile(
                title = "Music DNA", subtitle = "Gu của bạn tuần này",
                colors = listOf(Color(0xFF26330F), Color(0xFF4C6318)),
                modifier = Modifier.weight(1f).height(164.dp), onClick = onMusicDna,
                art = {
                    listOf(0.3f, 0.6f, 0.9f, 0.5f, 0.75f, 0.4f, 0.65f).forEachIndexed { index, level ->
                        val x = 18.dp.toPx() + index * (size.width - 36.dp.toPx()) / 6f
                        val half = size.height * 0.2f * level
                        val y = size.height * 0.32f
                        drawLine(Accent, Offset(x, y - half), Offset(x, y + half), 5.dp.toPx(), StrokeCap.Round)
                    }
                }
            ) {}
        }
    }
}

@Composable
private fun AvatarCluster(urls: List<String>) {
    Row(horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
        urls.forEach { url ->
            Box(Modifier.border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape).padding(2.dp)) {
                FriendAvatar(url, 30.dp)
            }
        }
    }
}

@Composable
private fun ArtTile(
    title: String,
    subtitle: String,
    colors: List<Color>,
    modifier: Modifier,
    onClick: (() -> Unit)?,
    art: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit,
    people: @Composable () -> Unit
) {
    Box(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(androidx.compose.ui.graphics.Brush.linearGradient(colors))
            .drawBehind(art)
            .clickable(enabled = onClick != null, role = Role.Button) { onClick?.invoke() }
            .padding(14.dp)
    ) {
        Box(Modifier.align(Alignment.TopStart)) { people() }
        Column(Modifier.align(Alignment.BottomStart)) {
            Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            Text(subtitle, color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, maxLines = 1)
        }
    }
}

@Composable
private fun ConnectRow(
    title: String,
    subtitle: String,
    glyph: ConnectGlyph,
    tint: Color,
    onClick: (() -> Unit)?
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFF17171F))
            .border(1.dp, Border, shape)
            .clickable(enabled = onClick != null, role = Role.Button) { onClick?.invoke() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            ConnectIcon(glyph, tint)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = Foreground, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Icon(GrandSoniqIcons.ChevronRight, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ConnectIcon(glyph: ConnectGlyph, tint: Color) {
    Canvas(Modifier.size(22.dp)) {
        val u = size.width / 24f
        val w = 2f * u
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(tint, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), w, StrokeCap.Round)
        when (glyph) {
            ConnectGlyph.Blend -> {
                drawCircle(tint, 6.5f * u, Offset(8.5f * u, 12f * u), style = Stroke(w))
                drawCircle(tint, 6.5f * u, Offset(15.5f * u, 12f * u), style = Stroke(w))
            }
            ConnectGlyph.Dna -> {
                val strands = Path().apply {
                    moveTo(7f * u, 3f * u)
                    cubicTo(7f * u, 11f * u, 17f * u, 13f * u, 17f * u, 21f * u)
                    moveTo(17f * u, 3f * u)
                    cubicTo(17f * u, 11f * u, 7f * u, 13f * u, 7f * u, 21f * u)
                }
                drawPath(strands, tint, style = Stroke(w, cap = StrokeCap.Round))
                line(8.5f, 6f, 15.5f, 6f)
                line(8.5f, 18f, 15.5f, 18f)
            }
            ConnectGlyph.Playlist -> {
                line(3f, 6f, 17f, 6f)
                line(3f, 11f, 17f, 11f)
                line(3f, 16f, 11f, 16f)
                line(18f, 14f, 18f, 21f)
                line(14.5f, 17.5f, 21.5f, 17.5f)
            }
        }
    }
}

@Composable
private fun FollowActionButton(
    personId: String,
    connections: FriendConnections,
    onToggleFollow: (String) -> Unit
) {
    val isFriend = personId in connections.friends
    val isFollowing = personId in connections.following
    val isFollower = personId in connections.followers
    val label = when {
        isFriend -> "Bạn bè"
        isFollowing -> "Đã follow"
        else -> "Follow"
    }
    OutlinedButton(
        onClick = { onToggleFollow(personId) },
        shape = RoundedCornerShape(50),
        border = BorderStroke(
            width = 1.dp,
            color = if (isFriend || isFollowing) Accent else Color(0xFF7B827D)
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (isFollower && !isFollowing) Accent else if (isFriend) Color(0xFF242B26) else Color.Transparent,
            contentColor = if (isFollower && !isFollowing) Background else if (isFriend || isFollowing) Accent else Foreground
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
    ) {
        if (!isFollowing) {
            Icon(GrandSoniqIcons.PersonAdd, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun FriendProfileContent(
    person: FriendProfile?,
    connections: FriendConnections,
    onBack: () -> Unit,
    onToggleFollow: () -> Unit,
    viewerUid: String = "",
    onStartBlend: () -> Unit = {},
    onStartLiveJam: () -> Unit = {},
    showCollabActions: Boolean = true,
    viewed: ViewedFriendProfile? = null,
    isPreview: Boolean = true,
    onRetry: () -> Unit = {},
    onOpenFollowList: (Boolean) -> Unit = {},
    onArtistClick: (String) -> Unit = {},
    onPublisherClick: (String) -> Unit = {},
    onAlbumClick: (String) -> Unit = {},
    onPlaylistClick: (String) -> Unit = {},
    onPlayRecentSong: (Song) -> Unit = {}
) {
    if (person == null) {
        FriendSubHeader(stringResource(R.string.friends_profile_title), onBack)
        FriendsMessage(stringResource(R.string.friends_profile_unavailable), Modifier.padding(horizontal = SidePadding))
        return
    }

    val isFriend = person.id in connections.friends
    val privacy = if (isPreview) ProfilePrivacy() else viewed?.privacy
    val visibility = ProfileVisibility.from(privacy, isOwner = false)
    val playlists = if (isPreview) {
        person.publicPlaylists
    } else {
        filterProfilePlaylistsForViewer(
            playlists = viewed?.overview?.myPlaylists.orEmpty(),
            viewerUid = viewerUid,
            isMutualFriend = isFriend
        ).map { it.toFriendPlaylist() }
    }
    var recentTab by rememberSaveable(person.id) { mutableStateOf(ProfileRecentTab.ARTISTS) }
    var showAllRecent by rememberSaveable(person.id) { mutableStateOf(false) }
    val visibleTab = when {
        !visibility.recentArtists -> ProfileRecentTab.SONGS
        !visibility.recentSongs -> ProfileRecentTab.ARTISTS
        else -> recentTab
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().drawBehind {
            drawRect(Brush.verticalGradient(
                colors = listOf(Color(0xFF5A4537), Color(0xFF2B211B), Background),
                endY = 290.dp.toPx()
            ))
        },
        contentPadding = PaddingValues(start = SidePadding, top = 12.dp, end = SidePadding, bottom = 28.dp)
    ) {
        item {
            IconButton(onClick = onBack) {
                Icon(GrandSoniqIcons.Back, stringResource(R.string.friends_back), tint = Foreground)
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                FriendAvatar(person.avatarUrl, 100.dp, Modifier.border(1.dp, Color(0xFF453B35), CircleShape), name = person.name)

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        person.name,
                        Modifier.semantics { heading() },
                        color = Foreground,
                        fontSize = 23.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    val followers = person.followerCount
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(Modifier.clickable(enabled = privacy != null) { onOpenFollowList(true) }) {
                            Text(formatCompact(followers.toLong()), color = Foreground, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.social_followers_dot), color = Muted, fontSize = 13.sp)
                        }
                        Text(formatCompact(person.totalViews), color = Foreground, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.social_plays_label), color = Muted, fontSize = 13.sp)
                    }
                    Row(Modifier.clickable(enabled = privacy != null) { onOpenFollowList(false) }) {
                        Text(formatCompact(person.followingCount.toLong()), color = Foreground, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.profile_following_label), color = Muted, fontSize = 13.sp)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!person.isRestrictedFromFollow) {
                    FollowActionButton(
                        personId = person.id,
                        connections = connections,
                        onToggleFollow = { onToggleFollow() }
                    )
                }
                val linkedPublisher = viewed?.overview?.user?.representedPublishers?.firstOrNull { it.id.isNotBlank() }
                if (linkedPublisher != null) {
                    OutlinedButton(
                        onClick = { onPublisherClick(linkedPublisher.id) },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Accent.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Panel, contentColor = Accent),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(stringResource(R.string.publisher_open_profile), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (isFriend && showCollabActions) {
                    OutlinedButton(
                        onClick = onStartBlend,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Border),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Panel, contentColor = Foreground),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(stringResource(R.string.social_create_blend), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = onStartLiveJam,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Border),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Panel, contentColor = Foreground),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(stringResource(R.string.social_live_jam), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        if (viewed?.failed == true) {
            item {
                FriendsMessage(stringResource(R.string.friends_profile_unavailable))
                TextButton(onClick = onRetry) { Text(stringResource(R.string.common_retry)) }
            }
        }

        if (visibility.playlists) {
            item {
                Text(
                    stringResource(if (isFriend) R.string.library_filter_playlists else R.string.friends_public_playlists),
                    Modifier.padding(top = 24.dp, bottom = 10.dp).semantics { heading() },
                    color = Foreground, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold
                )
            }
            if (playlists.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp, horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        FriendsMessage(
                            stringResource(
                                if (isFriend) R.string.profile_no_playlists_title else R.string.friends_no_public_playlists
                            )
                        )
                    }
                }
            }
            items(playlists) { playlist ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            if (playlist.id.isNotBlank()) onPlaylistClick(playlist.id)
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AsyncImage(
                        model = playlist.coverUrl, contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(6.dp)).background(Panel)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        FriendName(playlist.title)
                        FriendsMessage(stringResource(playlist.access.label) + " · " +
                            stringResource(R.string.friends_playlist_song_count, playlist.songCount))
                    }
                }
            }
        }
        val pubAlbums = viewed?.overview?.publishedAlbums.orEmpty()
        val pubSongs = viewed?.overview?.publishedSongs.orEmpty()
        if (!isPreview && pubAlbums.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.publisher_albums_title),
                    Modifier.padding(top = 24.dp, bottom = 10.dp).semantics { heading() },
                    color = Foreground, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold
                )
            }
            items(pubAlbums, key = { "friend_alb_${it.id}" }) { album ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onAlbumClick(album.id) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AsyncImage(
                        model = album.coverUrl, contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(6.dp)).background(Panel)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        FriendName(album.title)
                        val trackCount = album.songIds.size
                        if (trackCount > 0) {
                            FriendsMessage(stringResource(R.string.gov_editor_album_tracks_count, trackCount))
                        }
                    }
                }
            }
        }
        if (!isPreview && pubSongs.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.publisher_songs_title),
                    Modifier.padding(top = 24.dp, bottom = 10.dp).semantics { heading() },
                    color = Foreground, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold
                )
            }
            items(pubSongs, key = { "friend_song_${it.id}" }) { song ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onPlayRecentSong(song) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AsyncImage(
                        model = song.coverUrl, contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(6.dp)).background(Panel)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        FriendName(song.title)
                        val artistSub = song.artistName.takeIf {
                            it.isNotBlank() && !it.equals(person.name, ignoreCase = true)
                        }.orEmpty()
                        if (artistSub.isNotBlank()) {
                            FriendsMessage(artistSub)
                        }
                    }
                }
            }
        }
        if (!isPreview && visibility.recent) {
            profileRecentSection(
                ProfileUiState(
                    isLoading = false,
                    privacy = privacy,
                    recentArtists = viewed?.overview?.recentArtists.orEmpty(),
                    recentSongs = viewed?.overview?.recentSongs.orEmpty(),
                    selectedRecentTab = visibleTab,
                    showAllRecent = showAllRecent
                ),
                onSelectRecentTab = {
                    recentTab = it
                    showAllRecent = false
                },
                onToggleShowAllRecent = { showAllRecent = !showAllRecent },
                onArtistClick = onArtistClick,
                onPlayRecentSong = onPlayRecentSong
            )
        }
    }
}

@Composable
private fun AddFriends(
    viewModel: SocialViewModel,
    connections: FriendConnections,
    people: List<FriendProfile>,
    query: String,
    onQuery: (String) -> Unit,
    onBack: () -> Unit,
    onProfile: (String) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val myId = viewModel.myUid.orEmpty()
    // Danh sách tải sẵn có giới hạn, nên ID đầy đủ được tra thêm trực tiếp
    val typedId = query.trim().removePrefix("@")
    val foundById by produceState<FriendProfile?>(null, typedId) {
        value = null
        if (typedId.length >= 20 && '/' !in typedId) {
            value = runCatching { SocialRepository().loadPerson(typedId) }.getOrNull()
        }
    }
    // Người vừa bấm follow tại đây vẫn ở lại danh sách để thấy trạng thái mới
    val followedHere = remember { mutableStateListOf<String>() }
    val exact = searchKey(query)
    // Người đã follow (gồm cả bạn bè) chỉ hiện khi gõ đúng hoàn toàn tên hoặc @ID
    fun visible(person: FriendProfile) =
        person.id !in connections.following || person.id in followedHere ||
            searchKey(person.name) == exact ||
            searchKey(person.username) == exact.removePrefix("@") ||
            person.id == typedId
    val results = (people.filter { it.matches(query) } +
        listOfNotNull(foundById?.takeIf { it.id == typedId && it.id != myId }))
        .distinctBy { it.id }
        .filter { visible(it) }
        .sortedWith(
            compareByDescending<FriendProfile> { it.id in connections.followers }
                .thenByDescending { it.trendingScore }
        )

    FriendSubHeader("Thêm bạn bè", onBack)
    LazyColumn(contentPadding = PaddingValues(horizontal = SidePadding, vertical = 12.dp)) {
        item {
            FriendsSearch(query, onQuery, "Tên hoặc @ID")
            if (myId.isNotBlank()) {
                Box(Modifier.padding(top = 10.dp)) {
                    DialogWideButton("Sao chép ID của bạn", {
                        val manager = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                            as? android.content.ClipboardManager
                        manager?.setPrimaryClip(android.content.ClipData.newPlainText("GrandSoniq User ID", myId))
                        android.widget.Toast.makeText(context, "Đã sao chép ID", android.widget.Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(GrandSoniqIcons.Link, contentDescription = null, tint = Foreground, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        if (results.isEmpty()) item {
            FriendsMessage(stringResource(R.string.friends_empty_people), Modifier.padding(vertical = 16.dp))
        }
        items(results, key = { it.id }) { person ->
            FriendRow(
                person,
                modifier = Modifier.clickable(role = Role.Button) { onProfile(person.id) },
                subtitle = when {
                    person.id in connections.followers && person.id !in connections.following -> "Đang theo dõi bạn"
                    person.username != person.id -> "@${person.username}"
                    else -> stringResource(R.string.social_followers_compact, formatCompact(person.followerCount.toLong()))
                }
            ) {
                FollowActionButton(person.id, connections) { personId ->
                    followedHere.add(personId)
                    viewModel.toggleFollow(personId)
                }
            }
            FriendDivider()
        }
    }
}

@Composable
private fun FriendListPage(
    friends: List<FriendProfile>,
    query: String,
    onQuery: (String) -> Unit,
    onBack: () -> Unit,
    onProfile: (String) -> Unit
) {
    val collator = remember { java.text.Collator.getInstance(Locale.forLanguageTag("vi-VN")) }
    val results = friends.filter { it.matches(query) }
        .sortedWith { a, b -> collator.compare(a.name.trim(), b.name.trim()) }

    FriendSubHeader("Bạn bè · ${friends.size}", onBack)
    LazyColumn(contentPadding = PaddingValues(horizontal = SidePadding, vertical = 12.dp)) {
        item { FriendsSearch(query, onQuery, "Tìm bạn bè...") }
        if (results.isEmpty()) item {
            FriendsMessage(
                if (friends.isEmpty()) "Bạn chưa có bạn bè nào." else "Không tìm thấy bạn bè phù hợp.",
                Modifier.padding(vertical = 16.dp)
            )
        }
        items(results, key = { it.id }) { person ->
            FriendRow(
                person,
                modifier = Modifier.clickable(role = Role.Button) { onProfile(person.id) },
                subtitle = person.username.takeIf { it != person.id }?.let { "@$it" }
            ) {
                Icon(GrandSoniqIcons.ChevronRight, contentDescription = null, tint = Muted, modifier = Modifier.size(20.dp))
            }
            FriendDivider()
        }
    }
}

/** Khớp theo tên (không phân biệt dấu), username hoặc @ID. */
private fun FriendProfile.matches(query: String): Boolean {
    val keyword = searchKey(query)
    val idKeyword = keyword.removePrefix("@")
    return keyword.isEmpty() || searchKey(name).contains(keyword) ||
        (idKeyword.isNotEmpty() &&
            (searchKey(username).contains(idKeyword) || id.contains(idKeyword, ignoreCase = true)))
}
@Composable
private fun FriendsSearch(query: String, onQuery: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    BrowseSearchField(
        value = query,
        onValueChange = onQuery,
        hint = hint,
        modifier = modifier,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
    )
}

@Composable
internal fun FriendSubHeader(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = SidePadding, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(GrandSoniqIcons.Back, stringResource(R.string.friends_back), tint = Foreground)
        }
        FriendSectionTitle(title)
    }
}

@Composable
internal fun FriendSectionTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        title, modifier.semantics { heading() }, color = Foreground, fontSize = 22.sp,
        lineHeight = 30.sp, fontWeight = FontWeight.ExtraBold
    )
}

@Composable
internal fun FriendRow(
    person: FriendProfile,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 72.dp).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FriendAvatar(person.avatarUrl, 38.dp, name = person.name)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FriendName(person.name)
            if (subtitle != null) FriendsMessage(subtitle)
        }
        trailing()
    }
}

@Composable
internal fun FriendsMessage(message: String, modifier: Modifier = Modifier) {
    Text(message, modifier, color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
}

@Composable
private fun FriendName(name: String) {
    Text(name, color = Foreground, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium,
        maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun FriendAvatar(
    url: String,
    size: Dp,
    modifier: Modifier = Modifier,
    name: String = ""
) {
    ntu.ntth.grandsoniq.core.ui.UserInitialAvatar(
        name = name,
        avatarUrl = url,
        size = size,
        modifier = modifier
    )
}

@Composable
private fun FriendDivider() {
    HorizontalDivider(color = Border.copy(alpha = 0.4f))
}

private fun formatCompact(value: Long): String = when {
    value < 1_000L -> value.toString()
    value < 1_000_000L -> String.format(Locale.ROOT, "%.1fk", value / 1000.0).replace(".0k", "k")
    else -> String.format(Locale.ROOT, "%.1fM", value / 1_000_000.0).replace(".0M", "M")
}
internal fun searchKey(value: String): String =
    Normalizer.normalize(value.trim().lowercase(), Normalizer.Form.NFD)
        .replace(Diacritics, "").replace('đ', 'd')


@Preview(showBackground = true, backgroundColor = 0xFF0E0D14, widthDp = 390, heightDp = 760, locale = "vi")
@Composable
private fun FriendsScreenPreview() {
    val samplePeople = listOf(
        FriendProfile("thu-ha", "Thu Hà", "", lastListenedMinutesAgo = 20, followerCount = 320, totalViews = 1450),
        FriendProfile("minh-anh", "Minh Anh", "", followerCount = 10300, totalViews = 85400)
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Box(Modifier.fillMaxSize().browseBackdrop()) {
            PlayerDockLayout(
                overlay = true,
                content = {
                    FriendsOverview(
                        people = samplePeople,
                        profileAvatar = "",
                        connections = FriendConnections(
                            following = setOf("thu-ha"),
                            followers = setOf("thu-ha", "minh-anh")
                        ),
                        onAdd = {},
                        onProfile = {}
                    )
                },
                dock = {
                    GrandSoniqBottomBar(
                        MainTab.Friends, MainTab.entries.toSet(), {},
                        selectedColor = BrowseDesign.Lime, unselectedColor = BrowseDesign.Muted
                    )
                }
            )
        }
    }
}


@Preview(showBackground = true, backgroundColor = 0xFF101311, heightDp = 760)
@Composable
private fun FriendProfilePreview() {
    val sampleFriend = FriendProfile(
        id = "minh-anh",
        name = "Minh Anh",
        avatarUrl = "",
        username = "minhanh",
        followerCount = 10_300,
        followingCount = 1326,
        publicPlaylists = listOf(
            FriendPlaylist("List nhạc Chill", 12, ""),
            FriendPlaylist("List nhạc yêu đời", 5, ""),
            FriendPlaylist("Những ngày chậm", 15, "")
        )
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(Modifier.fillMaxSize().background(Background)) {
            FriendProfileContent(
                person = sampleFriend,
                connections = FriendConnections(following = setOf("minh-anh"), followers = setOf("minh-anh")),
                onBack = {},
                onToggleFollow = {}
            )
        }
    }
}
@Composable
private fun IncomingReactionsSection(people: List<FriendProfile>, modifier: Modifier = Modifier) {
    // Màn xem trước không có Hilt nên bỏ qua
    if (androidx.compose.ui.platform.LocalInspectionMode.current) return
    val viewModel: SocialViewModel = hiltViewModel()
    val reactions by viewModel.incomingReactions.collectAsStateWithLifecycle()
    val recent = reactions.mapNotNull { reaction ->
        people.firstOrNull { it.id == reaction.fromUid }?.let { it to reaction }
    }.take(3)
    if (recent.isEmpty()) return
    Column(modifier.padding(top = 18.dp)) {
        FriendSectionTitle("Cảm xúc gửi cho bạn", Modifier.padding(bottom = 4.dp))
        recent.forEach { (person, reaction) ->
            FriendRow(
                person,
                subtitle = if (reaction.songTitle.isBlank()) "Đã gửi ${reaction.emoji}"
                else "${reaction.emoji} cho bài ${reaction.songTitle}"
            ) {
                androidx.compose.material3.TextButton(onClick = { viewModel.replyReaction(person.id, "❤️") }) {
                    Text("Đáp ❤️", color = Accent)
                }
            }
        }
    }
}

private data class HeartBubble(val key: String, val name: String, val emoji: String, val lane: Int)

private val HeartEmojis = setOf("💚", "❤️")

/** Tim bay lên kèm tên người gửi, hiện khi đang ở tab Bạn bè. */
@Composable
private fun HeartBubbleOverlay() {
    if (androidx.compose.ui.platform.LocalInspectionMode.current) return
    // Theo dõi đăng nhập để nghe đúng tài khoản hiện tại
    val uid by produceState<String?>(null) {
        val auth = FirebaseAuth.getInstance()
        val listener = FirebaseAuth.AuthStateListener { value = it.currentUser?.uid }
        auth.addAuthStateListener(listener)
        awaitDispose { auth.removeAuthStateListener(listener) }
    }
    val bubbles = remember { mutableStateListOf<HeartBubble>() }

    LaunchedEffect(uid) {
        bubbles.clear()
        if (uid == null) return@LaunchedEffect
        val repository = SocialRepository()
        // Chỉ hiện tim mới, không phát lại tim cũ mỗi lần mở app
        val since = System.currentTimeMillis() - 60_000L
        val seen = mutableSetOf<String>()
        var count = 0
        repository.observeIncomingReactions().collect { reactions ->
            reactions
                .filter { it.emoji in HeartEmojis && it.atMs >= since }
                .forEach { reaction ->
                    val key = "${reaction.fromUid}_${reaction.atMs}"
                    if (seen.add(key)) launch {
                        val name = runCatching { repository.loadPerson(reaction.fromUid)?.name }
                            .getOrNull() ?: "Một người bạn"
                        bubbles.add(HeartBubble(key, name, reaction.emoji, count++ % 3))
                    }
                }
        }
    }

    if (bubbles.isEmpty()) return
    Popup(alignment = Alignment.BottomEnd, properties = PopupProperties(focusable = false)) {
        Box(Modifier.size(width = 230.dp, height = 380.dp), contentAlignment = Alignment.BottomEnd) {
            bubbles.forEach { bubble ->
                key(bubble.key) {
                    FloatingHeart(bubble) { bubbles.remove(bubble) }
                }
            }
        }
    }
}

@Composable
private fun FloatingHeart(bubble: HeartBubble, onFinished: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 3_000, easing = LinearEasing))
        onFinished()
    }
    Row(
        Modifier
            .offset(x = -(16 + bubble.lane * 18).dp, y = -(96).dp)
            .graphicsLayer {
                val p = progress.value
                translationY = -p * 260.dp.toPx()
                translationX = kotlin.math.sin(p * 9f) * 8.dp.toPx()
                alpha = if (p < 0.7f) 1f else (1f - p) / 0.3f
                val scale = if (p < 0.15f) 0.6f + p / 0.15f * 0.4f else 1f
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(50))
            .background(Color(0xE6241E33))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(bubble.emoji, fontSize = 22.sp)
        Text(
            bubble.name,
            modifier = Modifier.padding(start = 8.dp),
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BlendInviteSection(people: List<FriendProfile>, modifier: Modifier = Modifier) {
    if (androidx.compose.ui.platform.LocalInspectionMode.current) return
    val viewModel: SocialViewModel = hiltViewModel()
    val invites by viewModel.blendInvites.collectAsStateWithLifecycle()
    BlendInviteList(invites, people, viewModel.myUid.orEmpty(), viewModel::respondInvite, modifier)
}
