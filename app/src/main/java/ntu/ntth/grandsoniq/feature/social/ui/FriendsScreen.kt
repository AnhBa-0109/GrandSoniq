package ntu.ntth.grandsoniq.feature.social.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import java.text.Normalizer
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.ui.AssetSvgIcon
import ntu.ntth.grandsoniq.core.ui.GrandSoniqHeader
import ntu.ntth.grandsoniq.feature.social.data.ChatContent
import ntu.ntth.grandsoniq.feature.social.data.ChatMessage
import ntu.ntth.grandsoniq.feature.social.data.FriendConnections
import ntu.ntth.grandsoniq.feature.social.data.FriendProfile
import ntu.ntth.grandsoniq.feature.social.viewmodel.SocialViewModel

private val Background = Color(0xFF101311)
private val Panel = Color(0xFF191E1B)
private val Border = Color(0xFF343D36)
private val Accent = Color(0xFFD5F47A)
private val Foreground = Color(0xFFF3F5EF)
private val Muted = Color(0xFFB2BBB4)
private val SidePadding = 20.dp
private val Diacritics = Regex("\\p{M}+")

private enum class FriendsPage {
    Overview, Add, Chat, Info;

    val isConversation: Boolean
        get() = this == Chat || this == Info
}

@Composable
internal fun FriendsScreen(
    viewModel: SocialViewModel = viewModel(),
    onConversationVisibilityChanged: (Boolean) -> Unit = {}
) {
    val connections by viewModel.connections.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val mutedChats by viewModel.mutedChats.collectAsStateWithLifecycle()
    val chatState = rememberSaveableStateHolder()
    var page by rememberSaveable { mutableStateOf(FriendsPage.Overview) }
    var chatId by rememberSaveable { mutableStateOf<String?>(null) }
    var listQuery by rememberSaveable { mutableStateOf("") }
    var peopleQuery by rememberSaveable { mutableStateOf("") }
    var showRequests by rememberSaveable { mutableStateOf(false) }

    val back = { page = if (page == FriendsPage.Info) FriendsPage.Chat else FriendsPage.Overview }
    val navigation = updateTransition(page to chatId.takeIf { page.isConversation }, label = "Friends navigation")
    val conversationVisible = page.isConversation || navigation.currentState.first.isConversation
    LaunchedEffect(conversationVisible) { onConversationVisibilityChanged(conversationVisible) }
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
                        viewModel = viewModel,
                        connections = connections,
                        messages = messages,
                        query = listQuery,
                        onQuery = { listQuery = it },
                        onAdd = {
                            if (page == FriendsPage.Overview) {
                                peopleQuery = ""
                                showRequests = false
                                page = FriendsPage.Add
                            }
                        },
                        onChat = { selectedId ->
                            if (page == FriendsPage.Overview) {
                                // Resize the host before the first slide frame is measured.
                                onConversationVisibilityChanged(true)
                                chatId = selectedId
                                page = FriendsPage.Chat
                            }
                        }
                    )
                    FriendsPage.Add -> AddFriends(
                        viewModel, connections, showRequests, { showRequests = it },
                        peopleQuery, { peopleQuery = it }, onBack
                    )
                    FriendsPage.Chat, FriendsPage.Info -> {
                        val group = viewModel.groups.firstOrNull { it.id == id }
                        val person = viewModel.people.firstOrNull { it.id == id }
                        if (id != null && (group != null || person != null)) {
                            val title = group?.name ?: person?.name.orEmpty()
                            val history = messages[id].orEmpty()
                            if (visiblePage == FriendsPage.Info) {
                                ChatInfoScreen(
                                    title = title,
                                    avatar = person?.avatar,
                                    songs = history.mapNotNull { (it.content as? ChatContent.SharedSong)?.song },
                                    muted = id in mutedChats,
                                    onBack = onBack,
                                    onToggleMute = { viewModel.toggleMute(id) }
                                )
                            } else {
                                chatState.SaveableStateProvider(id) {
                                    ChatScreen(
                                        chatId = id,
                                        title = title,
                                        avatar = person?.avatar,
                                        ownAvatar = viewModel.profileAvatar,
                                        groupSize = group?.let { it.memberIds.size + 1 },
                                        people = viewModel.people,
                                        messages = history,
                                        songs = viewModel.songs,
                                        onBack = onBack,
                                        onOpenInfo = {
                                            if (page == FriendsPage.Chat) page = FriendsPage.Info
                                        },
                                        onSend = { viewModel.sendText(id, it) },
                                        onShareSong = { viewModel.shareSong(id, it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendsOverview(
    viewModel: SocialViewModel,
    connections: FriendConnections,
    messages: Map<String, List<ChatMessage>>,
    query: String,
    onQuery: (String) -> Unit,
    onAdd: () -> Unit,
    onChat: (String) -> Unit
) {
    GrandSoniqHeader(
        title = stringResource(R.string.nav_friends),
        avatar = { FriendAvatar(viewModel.profileAvatar, 40.dp) },
        trailingContent = {
            IconButton(onClick = onAdd) {
                AssetSvgIcon("social/add-friend.svg", 24.dp, stringResource(R.string.friends_add))
            }
        }
    )
    FriendsSearch(query, onQuery, stringResource(R.string.friends_search_list), Modifier.padding(horizontal = SidePadding))

    val keyword = searchKey(query)
    val friends = viewModel.people.filter { it.id in connections.friends }
    val groups = viewModel.groups.associateBy { it.id }
    val titles = friends.associate { it.id to it.name } + groups.mapValues { it.value.name }
    val chatIds = titles.keys.filter { id -> searchKey(titles.getValue(id)).contains(keyword) }
        .sortedByDescending { id -> messages[id]?.lastOrNull()?.id ?: 0L }

    LazyColumn(contentPadding = PaddingValues(horizontal = SidePadding, vertical = 12.dp)) {
        if (chatIds.isEmpty()) {
            item { FriendsMessage(stringResource(R.string.friends_empty_chats), Modifier.padding(vertical = 16.dp)) }
        }
        items(chatIds, key = { it }) { id ->
            val group = groups[id]
            val person = friends.firstOrNull { it.id == id }
            val preview = when (val content = messages[id]?.lastOrNull()?.content) {
                is ChatContent.Text -> content.value
                is ChatContent.SharedSong -> stringResource(R.string.friends_chat_shared_preview, content.song.title)
                null -> stringResource(R.string.friends_chat_empty)
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 72.dp)
                    .clickable(role = Role.Button) { onChat(id) }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (person != null) {
                    FriendAvatar(person.avatar, 44.dp)
                } else {
                    Box(Modifier.size(44.dp).background(Panel, CircleShape), contentAlignment = Alignment.Center) {
                        AssetSvgIcon("discover/friends.svg", 24.dp, tint = Accent)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    FriendName(titles.getValue(id))
                    Text(
                        if (group == null) preview else stringResource(
                            R.string.friends_chat_group_preview, group.memberIds.size + 1, preview
                        ),
                        color = Muted, fontSize = 14.sp, lineHeight = 20.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                AssetSvgIcon("social/chevron.svg", 20.dp)
            }
            FriendDivider()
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
            AssetSvgIcon("social/search.svg", 22.dp)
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
        FriendAvatar(person.avatar, 36.dp)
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
private fun FriendAvatar(asset: String, size: Dp) {
    AsyncImage(
        model = "file:///android_asset/$asset", contentDescription = null, contentScale = ContentScale.Crop,
        modifier = Modifier.size(size).clip(CircleShape).background(Panel)
    )
}

@Composable
private fun FriendDivider() {
    HorizontalDivider(color = Border.copy(alpha = 0.4f))
}

private fun searchKey(value: String): String =
    Normalizer.normalize(value.trim().lowercase(), Normalizer.Form.NFD)
        .replace(Diacritics, "").replace('đ', 'd')
