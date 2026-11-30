package ntu.ntth.grandsoniq.feature.social.ui

import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.AssetSvgIcon
import ntu.ntth.grandsoniq.feature.social.data.ChatContent
import ntu.ntth.grandsoniq.feature.social.data.ChatMessage
import ntu.ntth.grandsoniq.feature.social.data.FriendProfile

private val Background = Color(0xFF101311)
private val Accent = Color(0xFFD5F47A)
private val Panel = Color(0xFF191E1B)
private val SongPanel = Color(0xFF242B26)
private val Sent = Color(0xFF334329)
private val Border = Color(0xFF343D36)
private val Foreground = Color(0xFFF3F5EF)
private val Muted = Color(0xFFB2BBB4)

@Composable
internal fun ChatScreen(
    chatId: String,
    title: String,
    avatar: String?,
    ownAvatar: String,
    groupSize: Int?,
    people: List<FriendProfile>,
    messages: List<ChatMessage>,
    songs: List<Song>,
    onBack: () -> Unit,
    onOpenInfo: () -> Unit,
    onSend: (String) -> Unit,
    onShareSong: (Song) -> Unit
) {
    var draft by rememberSaveable(chatId) { mutableStateOf("") }
    var showSongs by rememberSaveable(chatId) { mutableStateOf(false) }
    val scroll = rememberLazyListState()
    val history = messages.asReversed()

    LaunchedEffect(chatId, messages.lastOrNull()?.id) {
        if (messages.isNotEmpty()) scroll.scrollToItem(0)
    }

    Column(Modifier.fillMaxSize().background(Background)) {
        ChatHeader(title, avatar, groupSize, onBack, onOpenInfo)
        HorizontalDivider(color = Border.copy(alpha = 0.45f))

        if (messages.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                FriendsMessage(stringResource(R.string.friends_chat_empty))
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                state = scroll,
                reverseLayout = true,
                verticalArrangement = Arrangement.Top,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)
            ) {
                itemsIndexed(history, key = { _, message -> message.id }) { index, message ->
                    val older = history.getOrNull(index + 1)
                    val newer = history.getOrNull(index - 1)
                    val day = DateFormat.format("yyyyMMdd", message.sentAtMillis)
                    val startsDay = older == null || DateFormat.format("yyyyMMdd", older.sentAtMillis) != day
                    val sameAsNewer = newer != null && newer.senderId == message.senderId &&
                        DateFormat.format("yyyyMMdd", newer.sentAtMillis) == day
                    val person = people.firstOrNull { it.id == message.senderId }
                    val senderName = person?.name?.takeIf {
                        groupSize != null && (startsDay || older?.senderId != message.senderId)
                    }
                    Column(Modifier.fillMaxWidth()) {
                        if (startsDay) {
                            ChatDate(message.sentAtMillis)
                        }
                        ChatMessageRow(
                            message,
                            if (message.senderId == null) ownAvatar else person?.avatar,
                            senderName,
                            showAvatar = !sameAsNewer,
                            modifier = Modifier.padding(bottom = if (newer == null) 0.dp else if (sameAsNewer) 6.dp else 16.dp)
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = Border.copy(alpha = 0.45f))
        ChatComposer(
            draft = draft,
            onDraftChange = { draft = it },
            canShare = songs.isNotEmpty(),
            onShare = { showSongs = true },
            onSend = {
                onSend(draft)
                draft = ""
            }
        )
    }

    if (showSongs) {
        AlertDialog(
            onDismissRequest = { showSongs = false },
            title = { Text(stringResource(R.string.friends_chat_share)) },
            text = {
                Column {
                    songs.forEach { song ->
                        TextButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                onShareSong(song)
                                showSongs = false
                            }
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(song.title, color = Foreground, fontWeight = FontWeight.Medium)
                                FriendsMessage(song.artistName)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSongs = false }) {
                    Text(stringResource(R.string.friends_chat_cancel))
                }
            }
        )
    }
}

@Composable
private fun ChatHeader(title: String, avatar: String?, groupSize: Int?, onBack: () -> Unit, onOpenInfo: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChatBackButton(onBack, Modifier.align(Alignment.Top))
        Spacer(Modifier.size(8.dp))
        ChatAvatar(avatar, 36.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 4.dp)) {
            Text(
                title, Modifier.semantics { heading() }, color = Foreground, fontSize = 18.sp,
                lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (groupSize != null) FriendsMessage(stringResource(R.string.friends_chat_group_size, groupSize))
        }
        IconButton(onClick = onOpenInfo, modifier = Modifier.padding(end = 10.dp)) {
            Icon(Icons.Filled.MoreVert, stringResource(R.string.friends_chat_info), tint = Foreground)
        }
    }
}

@Composable
internal fun ChatBackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onBack, modifier = modifier) {
        AssetSvgIcon("social/chat-back.svg", 24.dp, stringResource(R.string.friends_back))
    }
}

@Composable
private fun ChatDate(time: Long) {
    val formattedTime = DateFormat.format("HH:mm", time).toString()
    val label = if (DateUtils.isToday(time)) {
        stringResource(R.string.friends_chat_today, formattedTime)
    } else {
        DateFormat.format("dd/MM/yyyy, HH:mm", time).toString()
    }
    Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 24.dp), contentAlignment = Alignment.Center) {
        Text(label, color = Muted, fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ChatMessageRow(
    message: ChatMessage,
    avatar: String?,
    senderName: String?,
    showAvatar: Boolean,
    modifier: Modifier = Modifier
) {
    val outgoing = message.senderId == null
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, if (outgoing) Alignment.End else Alignment.Start),
        verticalAlignment = Alignment.Bottom
    ) {
        if (!outgoing) MessageAvatar(avatar, showAvatar)
        Column(Modifier.widthIn(max = 264.dp).weight(1f, fill = false)) {
            if (senderName != null) {
                FriendsMessage(senderName, Modifier.padding(start = 8.dp, bottom = 4.dp))
            }
            when (val content = message.content) {
                is ChatContent.Text -> {
                    val shape = if (outgoing) {
                        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 8.dp)
                    } else {
                        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 8.dp, bottomEnd = 16.dp)
                    }
                    val border = if (outgoing) Modifier else Modifier.border(1.dp, Border.copy(alpha = 0.6f), shape)
                    Text(
                        content.value,
                        Modifier.background(if (outgoing) Sent else Panel, shape).then(border)
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        color = Foreground, fontSize = 14.sp, lineHeight = 20.sp
                    )
                }
                is ChatContent.SharedSong -> ChatSongCard(content.song)
            }
        }
        if (outgoing) MessageAvatar(avatar, showAvatar)
    }
}

@Composable
private fun MessageAvatar(avatar: String?, visible: Boolean) {
    if (visible) ChatAvatar(avatar, 32.dp) else Spacer(Modifier.size(32.dp))
}

@Composable
private fun ChatSongCard(song: Song) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().background(SongPanel, shape).border(1.dp, Border, shape).padding(11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(48.dp)) {
            if (song.coverUrl.isNotBlank()) {
                AsyncImage(
                    model = song.coverUrl, contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize().clip(RoundedCornerShape(8.dp))
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.friends_chat_song_label), color = Accent, fontSize = 12.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold)
            Text(song.title, color = Foreground, fontSize = 14.sp, lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artistName, color = Muted, fontSize = 12.sp, lineHeight = 18.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(
            onClick = {},
            enabled = false,
            modifier = Modifier.size(44.dp).background(Accent, CircleShape)
        ) {
            AssetSvgIcon("social/chat-play.svg", 22.dp, stringResource(R.string.friends_chat_play_track, song.title),
                tint = Background)
        }
    }
}

@Composable
private fun ChatComposer(
    draft: String,
    onDraftChange: (String) -> Unit,
    canShare: Boolean,
    onShare: () -> Unit,
    onSend: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        IconButton(
            onClick = onShare,
            enabled = canShare,
            modifier = Modifier.size(48.dp).background(Panel, CircleShape).border(1.dp, Border, CircleShape)
        ) {
            Icon(Icons.Filled.MusicNote, stringResource(R.string.friends_chat_share), tint = Foreground)
        }

        val shape = RoundedCornerShape(24.dp)
        BasicTextField(
            value = draft,
            onValueChange = onDraftChange,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).background(Panel, shape).border(1.dp, Border, shape),
            cursorBrush = SolidColor(Accent),
            textStyle = TextStyle(color = Foreground, fontSize = 14.sp, lineHeight = 20.sp),
            maxLines = 4,
            decorationBox = { inner ->
                Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.CenterStart) {
                    if (draft.isEmpty()) Text(stringResource(R.string.friends_chat_input), color = Muted, fontSize = 14.sp)
                    inner()
                }
            }
        )

        IconButton(
            onClick = onSend,
            enabled = draft.isNotBlank(),
            modifier = Modifier.size(48.dp).background(Accent, CircleShape)
        ) {
            Icon(Icons.AutoMirrored.Filled.Send, stringResource(R.string.friends_chat_send), tint = Background)
        }
    }
}
