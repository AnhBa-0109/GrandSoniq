package ntu.ntth.grandsoniq.feature.social.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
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
import ntu.ntth.grandsoniq.feature.auth.ui.profileRecentSection
import ntu.ntth.grandsoniq.feature.auth.viewmodel.ProfileRecentTab
import ntu.ntth.grandsoniq.feature.auth.viewmodel.ProfileUiState
import ntu.ntth.grandsoniq.feature.social.viewmodel.ViewedFriendProfile
import coil.compose.AsyncImage
import java.text.Normalizer
import java.util.Locale
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.ui.BrowseChip
import ntu.ntth.grandsoniq.core.ui.BrowseEmptyState
import ntu.ntth.grandsoniq.core.ui.BrowseSearchField
import ntu.ntth.grandsoniq.core.ui.BrowseSwitchIndicator
import ntu.ntth.grandsoniq.core.ui.GrandSoniqBottomBar
import ntu.ntth.grandsoniq.core.ui.GrandSoniqHeader
import ntu.ntth.grandsoniq.core.ui.GrandSoniqHeaderAction
import ntu.ntth.grandsoniq.core.ui.GrandSoniqTabLayout
import ntu.ntth.grandsoniq.core.ui.MainTab
import ntu.ntth.grandsoniq.core.ui.PlayerDockLayout
import ntu.ntth.grandsoniq.core.ui.browseBackdrop
import ntu.ntth.grandsoniq.core.ui.browseSurface
import ntu.ntth.grandsoniq.core.ui.homeScrollBlur
import ntu.ntth.grandsoniq.feature.social.data.DEFAULT_MEMBER_AVATAR_URI
import ntu.ntth.grandsoniq.feature.social.data.FriendConnections
import ntu.ntth.grandsoniq.feature.social.data.FriendPlaylist
import ntu.ntth.grandsoniq.feature.social.data.FriendProfile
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

private enum class FriendsPage { Overview, Add, Profile }
private enum class RelationshipFilter { Friends, Following, Followers }

@Composable
internal fun FriendsScreen(
    viewModel: SocialViewModel = hiltViewModel(),
    userAvatarUrl: String = "",
    onAvatarClick: (() -> Unit)? = null,
    resetTrigger: Int = 0,
    onArtistClick: (String) -> Unit = {},
    onPlayRecentSong: (Song, List<Song>) -> Unit = { _, _ -> },
    profileUid: String? = null,
    onProfileBack: () -> Unit = {},
    onOpenFollowList: (String, String, Boolean) -> Unit = { _, _, _ -> }
) {
    val connections by viewModel.connections.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()
    val isPrivateListening by viewModel.isPrivateListening.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf(if (profileUid == null) FriendsPage.Overview else FriendsPage.Profile) }
    var friendId by rememberSaveable { mutableStateOf(profileUid) }
    var listQuery by rememberSaveable { mutableStateOf("") }
    var peopleQuery by rememberSaveable { mutableStateOf("") }
    var showFollowBacks by rememberSaveable { mutableStateOf(false) }
    val overviewScroll = rememberLazyListState()
    val blendTarget by viewModel.blendTargetFriend.collectAsStateWithLifecycle()
    val blendSession by viewModel.blendSession.collectAsStateWithLifecycle()
    val blendError by viewModel.blendError.collectAsStateWithLifecycle()
    val liveJamRoom by viewModel.activeLiveJamRoom.collectAsStateWithLifecycle()
    val weeklyDna by viewModel.weeklyDna.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val resources = LocalResources.current

    LaunchedEffect(resetTrigger) {
        if (resetTrigger > 0) {
            page = FriendsPage.Overview
            showFollowBacks = false
            overviewScroll.animateScrollToItem(0)
        }
    }

    val viewedProfile by viewModel.viewedProfile.collectAsStateWithLifecycle()
    val viewedId = friendId.takeIf { page == FriendsPage.Profile }
    LaunchedEffect(viewedId) {
        if (viewedId == null) viewModel.closeViewedProfile()
        else viewModel.loadViewedProfile(viewedId, resolvePerson = profileUid != null)
    }
    DisposableEffect(viewModel) {
        onDispose { viewModel.closeViewedProfile() }
    }

    val back = { if (profileUid == null) page = FriendsPage.Overview else onProfileBack() }
    val navigation = updateTransition(page to friendId.takeIf { page == FriendsPage.Profile }, label = "Friends navigation")
    BackHandler(enabled = page != FriendsPage.Overview, onBack = back)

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
                        isPrivateListening = isPrivateListening,
                        onTogglePrivateListening = viewModel::togglePrivateListening,
                        onSendReaction = viewModel::sendReaction,
                        onListenTogether = viewModel::listenTogether,
                        userAvatarUrl = userAvatarUrl,
                        onAvatarClick = onAvatarClick,
                        weeklyDna = weeklyDna,
                        scrollState = overviewScroll,
                        query = listQuery,
                        onQuery = { listQuery = it },
                        onAdd = {
                            if (page == FriendsPage.Overview) {
                                peopleQuery = ""
                                showFollowBacks = false
                                page = FriendsPage.Add
                            }
                        },
                        onProfile = { selectedId ->
                            if (page == FriendsPage.Overview) {
                                friendId = selectedId
                                page = FriendsPage.Profile
                            }
                        },
                        onToggleFollow = viewModel::toggleFollow
                    )
                    FriendsPage.Add -> AddFriends(
                        viewModel = viewModel,
                        connections = connections,
                        showFollowBacks = showFollowBacks,
                        onTabSelected = { showFollowBacks = it },
                        query = peopleQuery,
                        onQuery = { peopleQuery = it },
                        onBack = onBack,
                        people = people
                    )
                    FriendsPage.Profile -> {
                        val details = viewedProfile?.takeIf { it.uid == id }
                        val selectedPerson = people.firstOrNull { it.id == id } ?: details?.person
                        FriendProfileContent(
                            person = selectedPerson,
                            connections = connections,
                            onBack = onBack,
                            onToggleFollow = { id?.let(viewModel::toggleFollow) },
                            viewed = details,
                            isPreview = false,
                            onRetry = { id?.let { viewModel.loadViewedProfile(it, resolvePerson = profileUid != null) } },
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
                            onPlayRecentSong = { song ->
                                onPlayRecentSong(song, viewedProfile?.overview?.recentSongs.orEmpty())
                            },
                            onStartBlend = { selectedPerson?.let { viewModel.openBlendWith(it, context) } },
                            onStartLiveJam = { selectedPerson?.let(viewModel::startLiveJamWith) }
                        )
                    }
                }
            }
        }
    }
    // Hiển thị BlendSheet khi người dùng bấm "Tạo Blend"
    blendTarget?.let { target ->
        BlendSheet(
            friendName = target.name,
            blend = blendSession,
            errorMessage = blendError,
            onDismiss = viewModel::closeBlend,
            onPlayBlend = { songIds ->
                android.widget.Toast.makeText(
                    context,
                    resources.getString(R.string.social_blend_playing_toast, songIds.size, target.name),
                    android.widget.Toast.LENGTH_SHORT
                ).show()
                viewModel.closeBlend()
            }
        )
    }

    // Hiển thị LiveJamSheet khi phòng nghe chung được mở
    liveJamRoom?.let { room ->
        val friendList = people.filter { it.id in connections.friends }
        LiveJamSheet(
            room = room,
            friends = friendList,
            onInviteFriend = {
                android.widget.Toast.makeText(
                    context,
                    resources.getString(R.string.social_live_jam_invited_toast, room.inviteLink),
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            },
            onSendEmoji = viewModel::sendLiveJamEmoji,
            onLeaveRoom = viewModel::leaveLiveJam
        )
    }
}

@Composable
private fun FriendsOverview(
    people: List<FriendProfile>,
    profileAvatar: String,
    connections: FriendConnections,
    isPrivateListening: Boolean = false,
    onTogglePrivateListening: (Boolean) -> Unit = {},
    onSendReaction: (String, String) -> Unit = { _, _ -> },
    onListenTogether: (FriendProfile) -> Unit = {},
    weeklyDna: ntu.ntth.grandsoniq.feature.social.data.WeeklyMusicDna = ntu.ntth.grandsoniq.feature.social.data.WeeklyMusicDna(""),
    userAvatarUrl: String = "",
    onAvatarClick: (() -> Unit)? = null,
    scrollState: LazyListState = rememberLazyListState(),
    query: String,
    onQuery: (String) -> Unit,
    onAdd: () -> Unit,
    onProfile: (String) -> Unit,
    onToggleFollow: (String) -> Unit = {}
) {
    var selectedFilter by rememberSaveable { mutableStateOf(RelationshipFilter.Friends) }

    val tabs = listOf(
        Triple(RelationshipFilter.Friends, stringResource(R.string.social_tab_friends), connections.friends.size),
        Triple(RelationshipFilter.Following, stringResource(R.string.social_tab_following), connections.following.size),
        Triple(RelationshipFilter.Followers, stringResource(R.string.social_tab_followers), connections.followers.size)
    )
    val keyword = searchKey(query)
    val targetIds = when (selectedFilter) {
        RelationshipFilter.Friends -> connections.friends
        RelationshipFilter.Following -> connections.following
        RelationshipFilter.Followers -> connections.followers
    }
    val filteredList = people.filter { it.id in targetIds && searchKey(it.name).contains(keyword) }
    val trendingSuggestions = people
        .filter { it.id !in connections.following }
        .sortedByDescending { it.trendingScore }

    GrandSoniqTabLayout(
        header = {
            GrandSoniqHeader(
                title = stringResource(R.string.nav_friends),
                avatarUrl = userAvatarUrl.ifBlank { profileAvatar },
                onAvatarClick = onAvatarClick,
                browseStyle = true,
                trailingContent = {
                    GrandSoniqHeaderAction(onAdd, browseStyle = true) {
                        Icon(
                            imageVector = GrandSoniqIcons.PersonAdd,
                            contentDescription = stringResource(R.string.friends_add),
                            tint = HomeDesign.Text,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            )
        }
    ) { headerHeight ->
        LazyColumn(
            state = scrollState,
            modifier = Modifier.fillMaxSize().homeScrollBlur(),
            contentPadding = PaddingValues(top = headerHeight, bottom = HomeDesign.DockContentPadding)
        ) {
            item {
                FriendsSearch(
                    query, onQuery, stringResource(R.string.social_search_community),
                    Modifier.padding(horizontal = SidePadding).padding(top = 4.dp)
                )
                PrivateListeningBanner(
                    isPrivate = isPrivateListening,
                    onToggle = onTogglePrivateListening
                )
            }
            item {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(tabs, key = { it.first.name }) { (filter, label, count) ->
                        BrowseChip("$label ($count)", selectedFilter == filter) { selectedFilter = filter }
                    }
                }
            }
            if (keyword.isEmpty() && trendingSuggestions.isNotEmpty() && selectedFilter == RelationshipFilter.Friends) {
                item {
                    FriendSectionTitle(
                        stringResource(R.string.social_trending_suggestions),
                        Modifier.padding(start = SidePadding, top = 24.dp, bottom = 12.dp).heightIn(min = 44.dp)
                    )
                }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = SidePadding),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(trendingSuggestions, key = { it.id }) { person ->
                            Column(
                                Modifier
                                    .width(152.dp)
                                    .clickable(role = Role.Button) { onProfile(person.id) }
                            ) {
                                FriendAvatar(person.avatarUrl, 112.dp)
                                Box(Modifier.padding(top = 9.dp, bottom = 2.dp)) { FriendName(person.name) }
                                val statText = if (person.followerCount >= 1000 || person.totalViews >= 1000) {
                                    stringResource(
                                        R.string.social_stats_follow_views,
                                        formatCompact(person.followerCount.toLong()),
                                        formatCompact(person.totalViews)
                                    )
                                } else if (person.mutualFriends > 0) {
                                    stringResource(R.string.friends_mutual_count, person.mutualFriends)
                                } else {
                                    stringResource(R.string.social_recently_joined)
                                }
                                FriendsMessage(statText)
                            }
                        }
                    }
                }
            }
            if (keyword.isEmpty() && selectedFilter == RelationshipFilter.Friends) {
                item {
                    MusicDnaCard(
                        dna = weeklyDna,
                        modifier = Modifier.padding(horizontal = SidePadding, vertical = 6.dp)
                    )
                }
            }

            item {
                val sectionTitle = stringResource(
                    when (selectedFilter) {
                        RelationshipFilter.Friends -> R.string.social_section_active_friends
                        RelationshipFilter.Following -> R.string.social_section_following
                        RelationshipFilter.Followers -> R.string.social_section_followers
                    }
                )
                FriendSectionTitle(
                    sectionTitle,
                    Modifier.padding(start = SidePadding, top = 24.dp, bottom = 10.dp).heightIn(min = 44.dp)
                )
            }
            if (filteredList.isEmpty()) {
                item {
                    BrowseEmptyState(
                        stringResource(R.string.social_empty_section), GrandSoniqIcons.PersonOutline,
                        Modifier.padding(horizontal = SidePadding)
                    )
                }
            }
            itemsIndexed(filteredList, key = { _, person -> person.id }) { index, person ->
                val isFriend = person.id in connections.friends
                Column(Modifier.padding(horizontal = SidePadding)) {
                    if (selectedFilter == RelationshipFilter.Friends) {
                        ActiveFriendCard(
                            person = person,
                            isFriend = isFriend,
                            onOpenProfile = { onProfile(person.id) },
                            onReaction = { emoji -> onSendReaction(person.id, emoji) },
                            onListenTogether = { onListenTogether(person) }
                        )
                    } else {
                        val subtitle = stringResource(
                            R.string.social_followers_compact,
                            formatCompact(person.followerCount.toLong())
                        )
                        FriendRow(
                            person,
                            modifier = Modifier.clickable(role = Role.Button) { onProfile(person.id) },
                            subtitle = subtitle
                        ) {
                            if (selectedFilter == RelationshipFilter.Followers && !isFriend) {
                                FollowActionButton(person.id, connections, onToggleFollow)
                            } else {
                                Icon(
                                    imageVector = GrandSoniqIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = Muted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        if (index < filteredList.lastIndex) FriendDivider()
                    }
                }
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
    val label = stringResource(
        when {
            isFriend -> R.string.social_status_friend
            isFollowing -> R.string.social_status_following
            isFollower -> R.string.social_status_follow_back
            else -> R.string.social_status_follow
        }
    )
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
    onStartBlend: () -> Unit = {},
    onStartLiveJam: () -> Unit = {},
    viewed: ViewedFriendProfile? = null,
    isPreview: Boolean = true,
    onRetry: () -> Unit = {},
    onOpenFollowList: (Boolean) -> Unit = {},
    onArtistClick: (String) -> Unit = {},
    onPlayRecentSong: (Song) -> Unit = {}
) {
    if (person == null) {
        FriendSubHeader(stringResource(R.string.friends_profile_title), onBack)
        FriendsMessage(stringResource(R.string.friends_profile_unavailable), Modifier.padding(horizontal = SidePadding))
        return
    }

    val isFollowing = person.id in connections.following
    val isFriend = person.id in connections.friends
    val privacy = if (isPreview) ProfilePrivacy() else viewed?.privacy
    val visibility = ProfileVisibility.from(privacy, isOwner = false)
    val playlists = if (isPreview) person.publicPlaylists else viewed?.overview?.myPlaylists.orEmpty()
        .map { FriendPlaylist(it.name, it.songIds.size, it.coverUrl) }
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
                FriendAvatar(person.avatarUrl, 100.dp, Modifier.border(1.dp, Color(0xFF453B35), CircleShape))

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

                    val followers = maxOf(person.followerCount, if (isFollowing) 1 else 0)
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
                FollowActionButton(
                    personId = person.id,
                    connections = connections,
                    onToggleFollow = { onToggleFollow() }
                )
                if(isFriend) {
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
                    stringResource(R.string.friends_public_playlists),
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
                        FriendsMessage(stringResource(R.string.friends_no_public_playlists))
                    }
                }
            }
            items(playlists) { playlist ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AsyncImage(
                        model = playlist.coverUrl, contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(6.dp)).background(Panel)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        FriendName(playlist.title)
                        FriendsMessage(stringResource(R.string.friends_playlist_song_count, playlist.songCount))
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
    showFollowBacks: Boolean,
    onTabSelected: (Boolean) -> Unit,
    query: String,
    onQuery: (String) -> Unit,
    onBack: () -> Unit
) {
    FriendSubHeader(stringResource(R.string.social_discover_community), onBack)
    Row(Modifier.fillMaxWidth().padding(horizontal = SidePadding).selectableGroup()) {
        val tabs = listOf(
            false to stringResource(R.string.social_tab_search),
            true to stringResource(R.string.social_tab_follow_back_count, connections.followBackSuggestions.size)
        )
        tabs.forEach { (isFollowBackTab, label) ->
            val selected = showFollowBacks == isFollowBackTab
            Box(
                Modifier.weight(1f).height(48.dp)
                    .selectable(selected, role = Role.Tab, onClick = { onTabSelected(isFollowBackTab) }),
                contentAlignment = Alignment.Center
            ) {
                Text(label, color = if (selected) Accent else Muted, fontWeight = FontWeight.Medium)
            }
        }
    }

    val keyword = searchKey(query)
    val filterPeople = people.filter { person ->
        if (showFollowBacks) person.id in connections.followBackSuggestions
        else searchKey(person.name).contains(keyword)
    }.sortedByDescending { it.trendingScore }
    LazyColumn(contentPadding = PaddingValues(horizontal = SidePadding, vertical = 12.dp)) {
        if (!showFollowBacks) item {
            FriendsSearch(query, onQuery, stringResource(R.string.friends_search_people))
        }
        if (filterPeople.isEmpty()) item { // <-- Sửa people thành filterPeople
            FriendsMessage(
                stringResource(if (showFollowBacks) R.string.friends_empty_requests else R.string.friends_empty_people),
                Modifier.padding(vertical = 16.dp)
            )
        }
        items(filterPeople, key = { it.id }) { person -> // <-- Sửa people thành filterPeople
            val baseStats = stringResource(
                R.string.social_stats_follow_views,
                formatCompact(person.followerCount.toLong()),
                formatCompact(person.totalViews)
            )
            val subInfo = buildString {
                append(baseStats)
                if (person.mutualFriends > 0) {
                    append(stringResource(R.string.social_mutual_friends_suffix, person.mutualFriends))
                }
            }
            FriendRow(person, subtitle = subInfo) {
                FollowActionButton(
                    personId = person.id,
                    connections = connections,
                    onToggleFollow = { viewModel.toggleFollow(it) }
                )
            }
            FriendDivider()
        }
    }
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
private fun FriendSubHeader(title: String, onBack: () -> Unit) {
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
        FriendAvatar(person.avatarUrl, 38.dp)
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
private fun FriendAvatar(url: String, size: Dp, modifier: Modifier = Modifier) {
    var fallbackToDefault by remember(url) { mutableStateOf(false) }
    val cleanUrl = url.trim()
    val effectiveUrl = if (fallbackToDefault || cleanUrl.isBlank()) {
        DEFAULT_MEMBER_AVATAR_URI
    } else {
        cleanUrl
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Panel),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = GrandSoniqIcons.Person,
            contentDescription = null,
            tint = Muted,
            modifier = Modifier.size(size * 0.54f)
        )
        AsyncImage(
            model = effectiveUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            onError = {
                if (!fallbackToDefault && effectiveUrl != DEFAULT_MEMBER_AVATAR_URI) {
                    fallbackToDefault = true
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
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
                        query = "",
                        onQuery = {},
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
private fun PrivateListeningBanner(
    isPrivate: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SidePadding, vertical = 4.dp)
            .heightIn(min = 44.dp)
            .browseSurface(RoundedCornerShape(14.dp))
            .toggleable(value = isPrivate, role = Role.Switch, onValueChange = onToggle)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(if (isPrivate) R.string.social_private_listening_on else R.string.social_private_listening_off),
                color = if (isPrivate) Accent else Foreground,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.social_private_listening_desc),
                color = Muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        BrowseSwitchIndicator(isPrivate)
    }
}

@Composable
private fun ActiveFriendCard(
    person: FriendProfile,
    isFriend: Boolean,
    onOpenProfile: () -> Unit,
    onReaction: (String) -> Unit,
    onListenTogether: () -> Unit
) {
    var pickedEmoji by remember(person.id) { mutableStateOf(person.recentReactionEmoji) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Panel)
            .border(
                width = 1.dp,
                color = if (person.isNowPlaying) Accent.copy(alpha = 0.55f) else Border,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onOpenProfile)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Hàng thông tin chính: Avatar + Tên + Trạng thái + Nút Nghe cùng
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box {
                FriendAvatar(person.avatarUrl, 46.dp)
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .align(Alignment.BottomEnd)
                        .clip(CircleShape)
                        .background(if (person.isNowPlaying) Accent else Color(0xFF5A625C))
                        .border(2.dp, Panel, CircleShape)
                )
            }

            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FriendName(person.name)
                    if (person.isNowPlaying) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Accent.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(stringResource(R.string.social_badge_live), color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                val statusText = when {
                    person.isPrivateListening -> stringResource(R.string.social_card_private_status)
                    person.isNowPlaying -> "${person.currentSongTitle} • ${person.currentSongArtist.orEmpty()}"
                    person.lastListenedMinutesAgo != null ->
                        stringResource(R.string.social_card_active_minutes_ago, person.lastListenedMinutesAgo)
                    else -> stringResource(
                        R.string.social_card_idle_followers,
                        formatCompact(person.followerCount.toLong())
                    )
                }
                Text(
                    text = statusText,
                    color = if (person.isNowPlaying) Accent else Muted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isFriend && person.isNowPlaying) {
                OutlinedButton(
                    onClick = onListenTogether,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, Accent),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Accent,
                        contentColor = Background
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(stringResource(R.string.social_listen_together), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 2. Hàng Reaction một chạm (hiện khi là bạn bè và đang nghe nhạc)
        if (isFriend && person.isNowPlaying) {
            HorizontalDivider(color = Border.copy(alpha = 0.5f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.social_one_tap_reaction), color = Muted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("🔥", "❤️", "🎧", "👏").forEach { emoji ->
                        val selected = pickedEmoji == emoji
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) Accent.copy(alpha = 0.25f) else Background)
                                .border(1.dp, if (selected) Accent else Border, CircleShape)
                                .clickable {
                                    pickedEmoji = emoji
                                    onReaction(emoji)
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(emoji, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}
