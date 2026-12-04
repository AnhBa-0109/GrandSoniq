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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import java.text.Normalizer
import java.util.Locale
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.ui.AssetSvgIcon
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.GrandSoniqHeader
import ntu.ntth.grandsoniq.feature.social.data.FriendConnections
import ntu.ntth.grandsoniq.feature.social.data.FriendPlaylist
import ntu.ntth.grandsoniq.feature.social.data.FriendProfile
import ntu.ntth.grandsoniq.feature.social.data.SocialRepository
import ntu.ntth.grandsoniq.feature.social.viewmodel.SocialViewModel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme

private val Background = Color(0xFF101311)
private val Panel = Color(0xFF191E1B)
private val Border = Color(0xFF343D36)
private val Accent = Color(0xFFD5F47A)
private val Foreground = Color(0xFFF3F5EF)
private val Muted = Color(0xFFB2BBB4)
private val SidePadding = 20.dp
private val Diacritics = Regex("\\p{M}+")

private enum class FriendsPage { Overview, Add, Profile }

@Composable
internal fun FriendsScreen(
    viewModel: SocialViewModel = viewModel(),
    userAvatarUrl: String = "",
    onAvatarClick: (() -> Unit)? = null,
    resetTrigger: Int = 0
) {
    val connections by viewModel.connections.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf(FriendsPage.Overview) }
    var friendId by rememberSaveable { mutableStateOf<String?>(null) }
    var listQuery by rememberSaveable { mutableStateOf("") }
    var peopleQuery by rememberSaveable { mutableStateOf("") }
    var showRequests by rememberSaveable { mutableStateOf(false) }
    val overviewScroll = rememberLazyListState()

    LaunchedEffect(resetTrigger) {
        if (resetTrigger > 0) {
            page = FriendsPage.Overview
            showRequests = false
            overviewScroll.animateScrollToItem(0)
        }
    }

    val back = { page = FriendsPage.Overview }
    val navigation = updateTransition(page to friendId.takeIf { page == FriendsPage.Profile }, label = "Friends navigation")
    BackHandler(enabled = page != FriendsPage.Overview, onBack = back)

    Box(Modifier.fillMaxSize().background(Background), contentAlignment = Alignment.TopCenter) {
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
            Column(Modifier.fillMaxSize().background(Background)) {
                when (visiblePage) {
                    FriendsPage.Overview -> FriendsOverview(
                        people = viewModel.people,
                        profileAvatar = viewModel.profileAvatar,
                        connections = connections,
                        userAvatarUrl = userAvatarUrl,
                        onAvatarClick = onAvatarClick,
                        scrollState = overviewScroll,
                        query = listQuery,
                        onQuery = { listQuery = it },
                        onAdd = {
                            if (page == FriendsPage.Overview) {
                                peopleQuery = ""
                                showRequests = false
                                page = FriendsPage.Add
                            }
                        },
                        onProfile = { selectedId ->
                            if (page == FriendsPage.Overview) {
                                friendId = selectedId
                                page = FriendsPage.Profile
                            }
                        }
                    )
                    FriendsPage.Add -> AddFriends(
                        viewModel, connections, showRequests, { showRequests = it },
                        peopleQuery, { peopleQuery = it }, onBack
                    )
                    FriendsPage.Profile -> FriendProfileContent(
                        person = viewModel.people.firstOrNull { it.id == id },
                        following = id in connections.following,
                        onBack = onBack,
                        onToggleFollow = { id?.let(viewModel::toggleFollow) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FriendsOverview(
    people: List<FriendProfile>,
    profileAvatar: String,
    connections: FriendConnections,
    userAvatarUrl: String = "",
    onAvatarClick: (() -> Unit)? = null,
    scrollState: LazyListState = rememberLazyListState(),
    query: String,
    onQuery: (String) -> Unit,
    onAdd: () -> Unit,
    onProfile: (String) -> Unit
) {
    GrandSoniqHeader(
        title = stringResource(R.string.nav_friends),
        avatar = {
            if (onAvatarClick != null || userAvatarUrl.isNotBlank()) {
                GrandSoniqArtwork(
                    url = userAvatarUrl,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (onAvatarClick != null) Modifier.clickable(onClick = onAvatarClick) else Modifier),
                    shape = CircleShape,
                    fallbackIcon = Icons.Rounded.Person,
                    iconSizeFraction = 0.55f
                )
            } else {
                FriendAvatar(profileAvatar, 40.dp)
            }
        },
        trailingContent = {
            IconButton(onClick = onAdd) {
                AssetSvgIcon("social/add-friend.svg", 24.dp, stringResource(R.string.friends_add))
            }
        }
    )
    FriendsSearch(
        query, onQuery, stringResource(R.string.friends_search_list),
        Modifier.padding(horizontal = SidePadding).padding(top = 4.dp)
    )

    val keyword = searchKey(query)
    val friends = people.filter { it.id in connections.friends && searchKey(it.name).contains(keyword) }
    val suggestions = people.filter {
        it.mutualFriends > 0 && it.id !in connections.friends && it.id !in connections.sent
    }

    LazyColumn(state = scrollState, contentPadding = PaddingValues(bottom = 16.dp)) {
        if (keyword.isEmpty() && suggestions.isNotEmpty()) {
            item {
                FriendSectionTitle(
                    stringResource(R.string.friends_suggestions),
                    Modifier.padding(start = SidePadding, top = 24.dp, bottom = 12.dp)
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = SidePadding),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(suggestions, key = { it.id }) { person ->
                        Column(
                            Modifier.width(152.dp).clickable(role = Role.Button) { onProfile(person.id) }
                        ) {
                            FriendAvatar(person.avatarUrl, 152.dp)
                            Box(Modifier.padding(top = 9.dp, bottom = 2.dp)) { FriendName(person.name) }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FriendAvatar(profileAvatar, 20.dp)
                                FriendsMessage(stringResource(R.string.friends_mutual_count, person.mutualFriends))
                            }
                        }
                    }
                }
            }
        }

        item {
            FriendSectionTitle(
                stringResource(R.string.friends_list_title),
                Modifier.padding(start = SidePadding, top = 24.dp, bottom = 10.dp)
            )
        }
        if (friends.isEmpty()) {
            item {
                FriendsMessage(
                    stringResource(R.string.friends_empty_list),
                    Modifier.padding(horizontal = SidePadding, vertical = 16.dp)
                )
            }
        }
        itemsIndexed(friends, key = { _, person -> person.id }) { index, person ->
            val activity = person.lastListenedMinutesAgo
            val subtitle = when {
                activity == null -> stringResource(R.string.friends_activity_hidden)
                activity < 60 -> stringResource(R.string.friends_listened_minutes_ago, activity)
                else -> stringResource(R.string.friends_listened_hours_ago, activity / 60)
            }
            Column(Modifier.padding(horizontal = SidePadding)) {
                FriendRow(
                    person,
                    modifier = Modifier.clickable(role = Role.Button) { onProfile(person.id) },
                    subtitle = subtitle
                ) {
                    AssetSvgIcon("social/chevron.svg", 20.dp)
                }
                if (index < friends.lastIndex) FriendDivider()
            }
        }
    }
}

@Composable
private fun FriendProfileContent(
    person: FriendProfile?,
    following: Boolean,
    onBack: () -> Unit,
    onToggleFollow: () -> Unit
) {
    if (person == null) {
        FriendSubHeader(stringResource(R.string.friends_profile_title), onBack)
        FriendsMessage(stringResource(R.string.friends_profile_unavailable), Modifier.padding(horizontal = SidePadding))
        return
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
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.friends_back), tint = Foreground)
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

                    val followers = person.followerCount + if (following) 1 else 0
                    val count = if (followers < 1_000) followers.toString()
                    else String.format(Locale.ROOT, "%.2fk", followers / 1000.0)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(count, color = Foreground, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("người theo dõi  •", color = Muted, fontSize = 13.sp)
                        Text(person.followingCount.toString(), color = Foreground, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.friends_following_count), color = Muted, fontSize = 13.sp)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onToggleFollow,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (following) Accent else Color(0xFF7B827D)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (following) Color(0xFF242B26) else Color.Transparent,
                        contentColor = if (following) Accent else Foreground
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(if (following) R.string.friends_following else R.string.friends_follow),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        item {
            Text(
                stringResource(R.string.friends_public_playlists),
                Modifier.padding(top = 24.dp, bottom = 10.dp).semantics { heading() },
                color = Foreground, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold
            )
        }
        if (person.publicPlaylists.isEmpty()) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp, horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    FriendsMessage(stringResource(R.string.friends_no_public_playlists))
                }
            }
        }
        items(person.publicPlaylists) { playlist ->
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
}

@Composable
private fun AddFriends(
    viewModel: SocialViewModel,
    connections: FriendConnections,
    showRequests: Boolean,
    onTabSelected: (Boolean) -> Unit,
    query: String,
    onQuery: (String) -> Unit,
    onBack: () -> Unit
) {
    FriendSubHeader(stringResource(R.string.friends_add), onBack)
    Row(Modifier.fillMaxWidth().padding(horizontal = SidePadding).selectableGroup()) {
        listOf(false to R.string.friends_find_people, true to R.string.friends_requests).forEach { (requests, label) ->
            val selected = showRequests == requests
            Box(
                Modifier.weight(1f).height(48.dp)
                    .selectable(selected, role = Role.Tab, onClick = { onTabSelected(requests) }),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(label), color = if (selected) Accent else Muted, fontWeight = FontWeight.Medium)
            }
        }
    }

    val keyword = searchKey(query)
    val people = viewModel.people.filter { person ->
        if (showRequests) person.id in connections.incoming
        else person.id !in connections.friends && searchKey(person.name).contains(keyword)
    }
    LazyColumn(contentPadding = PaddingValues(horizontal = SidePadding, vertical = 12.dp)) {
        if (!showRequests) item {
            FriendsSearch(query, onQuery, stringResource(R.string.friends_search_people))
        }
        if (people.isEmpty()) item {
            FriendsMessage(
                stringResource(if (showRequests) R.string.friends_empty_requests else R.string.friends_empty_people),
                Modifier.padding(vertical = 16.dp)
            )
        }
        items(people, key = { it.id }) { person ->
            if (showRequests) {
                FriendRow(person)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { viewModel.replyToRequest(person.id, false) }) {
                        Text(stringResource(R.string.friends_decline), color = Muted)
                    }
                    TextButton(onClick = { viewModel.replyToRequest(person.id, true) }) {
                        Text(stringResource(R.string.friends_accept), color = Accent)
                    }
                }
            } else {
                FriendRow(
                    person,
                    subtitle = if (person.mutualFriends > 0) {
                        stringResource(R.string.friends_mutual_count, person.mutualFriends)
                    } else null
                ) { FriendRequestAction(person, connections, viewModel) }
            }
            FriendDivider()
        }
    }
}

@Composable
private fun FriendRequestAction(person: FriendProfile, connections: FriendConnections, viewModel: SocialViewModel) {
    when (person.id) {
        in connections.sent -> FriendsMessage(stringResource(R.string.friends_sent))
        in connections.incoming -> FriendsMessage(stringResource(R.string.friends_invited_you))
        else -> TextButton(onClick = { viewModel.sendRequest(person.id) }) {
            Text(stringResource(R.string.friends_connect), color = Accent)
        }
    }
}

@Composable
private fun FriendsSearch(query: String, onQuery: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    BasicTextField(
        value = query,
        onValueChange = onQuery,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp)
            .background(Panel, shape).border(1.dp, Border, shape),
        textStyle = TextStyle(color = Foreground, fontSize = 16.sp),
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        cursorBrush = SolidColor(Accent)
    ) { field ->
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AssetSvgIcon("social/search.svg", 22.dp, tint = Muted)
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text(hint, color = Muted, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                field()
            }
        }
    }
}

@Composable
private fun FriendSubHeader(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = SidePadding, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.friends_back), tint = Foreground)
        }
        FriendSectionTitle(title)
    }
}

@Composable
internal fun FriendSectionTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        title, modifier.semantics { heading() }, color = Foreground, fontSize = 22.sp,
        lineHeight = 30.sp, fontWeight = FontWeight.SemiBold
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
    AsyncImage(
        model = url, contentDescription = null, contentScale = ContentScale.Crop,
        modifier = modifier.size(size).clip(CircleShape).background(Panel)
    )
}

@Composable
private fun FriendDivider() {
    HorizontalDivider(color = Border.copy(alpha = 0.4f))
}

private fun searchKey(value: String): String =
    Normalizer.normalize(value.trim().lowercase(), Normalizer.Form.NFD)
        .replace(Diacritics, "").replace('đ', 'd')


@Preview(showBackground = true, backgroundColor = 0xFF101311, heightDp = 760)
@Composable
private fun FriendsScreenPreview() {
    val repo = remember { SocialRepository() }
    val connections by repo.connections.collectAsStateWithLifecycle()
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(Modifier.fillMaxSize().background(Background)) {
            FriendsOverview(
                people = repo.people,
                profileAvatar = repo.profileAvatar,
                connections = connections,
                query = "",
                onQuery = {},
                onAdd = {},
                onProfile = {}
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
                following = false,
                onBack = {},
                onToggleFollow = {}
            )
        }
    }
}
