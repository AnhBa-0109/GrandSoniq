package ntu.ntth.grandsoniq.feature.social.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import ntu.ntth.grandsoniq.feature.social.data.BlendInvite
import ntu.ntth.grandsoniq.feature.social.data.BlendSession
import ntu.ntth.grandsoniq.feature.social.data.FriendProfile
import ntu.ntth.grandsoniq.ui.theme.BrowseDesign

private val Lilac = Color(0xFFDAC8FF)
private val Lime = BrowseDesign.Lime
private val Muted = BrowseDesign.Muted
private val Surface = BrowseDesign.Surface1

/** Một bài trong Blend hôm nay. */
internal data class BlendTrack(
    val id: String,
    val title: String,
    val artist: String = "",
    val coverUrl: String = ""
)

/**
 * Map danh sách id bài hát của Blend sang dữ liệu hiển thị.
 * TODO: thay bằng tra cứu bài hát thật (repository bài hát) để lấy tên, nghệ sĩ, ảnh bìa.
 * Hiện chỉ lấy được thông tin của bài mà bạn bè đang phát.
 */
internal fun BlendSession.toTracks(people: List<FriendProfile>): List<BlendTrack> =
    blendedSongIds.mapIndexed { index, songId ->
        val person = people.firstOrNull { it.currentSongId == songId }
        BlendTrack(
            id = songId,
            title = person?.currentSongTitle ?: "Bài hát ${index + 1}",
            artist = person?.currentSongArtist.orEmpty(),
            coverUrl = person?.currentSongCover.orEmpty()
        )
    }

private enum class BlendPage { None, Pick, Invite, Songs, Playlist }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BlendPageSheet(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = BrowseDesign.Background,
        dragHandle = null,
        shape = RoundedCornerShape(0.dp)
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp)) {
            JamTopBar(title, onClose, showMore = false)
            content()
        }
    }
}

@Composable
private fun PersonLine(person: FriendProfile, note: String, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = onClick != null) { onClick?.invoke() }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FriendAvatar(person.avatarUrl, 44.dp)
        Column(Modifier.weight(1f)) {
            Text(person.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            if (note.isNotBlank()) Text(note, color = Muted, fontSize = 12.sp)
        }
        trailing()
    }
}

/** Lời mời Blend / playlist đang chờ mình trả lời. */
@Composable
internal fun BlendInviteList(
    invites: List<BlendInvite>,
    people: List<FriendProfile>,
    myUid: String,
    onRespond: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        invites.filter { it.toUid == myUid && it.status == "pending" }.forEach { invite ->
            val person = people.firstOrNull { it.id == invite.fromUid } ?: return@forEach
            val note = if (invite.type == "blend") "Mời bạn tạo Blend" else "Mời làm playlist \"${invite.name}\""
            PersonLine(person, note) {
                TextButton(onClick = { onRespond(invite.id, false) }) { Text("Từ chối", color = Muted) }
                TextButton(onClick = { onRespond(invite.id, true) }) { Text("Đồng ý", color = Lime) }
            }
        }
    }
}

@Composable
internal fun BlendPanel(
    myUid: String,
    myAvatarUrl: String,
    friend: FriendProfile?,
    blend: BlendSession?,
    tracks: List<BlendTrack>,
    errorMessage: String?,
    friends: List<FriendProfile>,
    invites: List<BlendInvite>,
    onSelectFriend: (FriendProfile) -> Unit,
    onInviteBlend: (FriendProfile) -> Unit,
    onRespond: (String, Boolean) -> Unit,
    onCreatePlaylist: (String, String) -> Unit,
    onPlay: () -> Unit,
    onPlayFrom: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var page by remember { mutableStateOf(BlendPage.None) }
    val current = blend?.takeIf { friend != null && friend.id in it.memberIds }
    fun blendInvite(id: String) = invites.filter {
        it.type == "blend" && ((it.fromUid == myUid && it.toUid == id) || (it.toUid == myUid && it.fromUid == id))
    }
    val accepted = friends.filter { person -> blendInvite(person.id).any { it.status == "accepted" } }
    val canSave = current != null && current.matchPercent > 50
    val playlistInvite = invites.firstOrNull { it.type == "playlist" && it.fromUid == myUid && it.toUid == friend?.id }

    BlendPageSheet("Blend", onDismiss) {
        BlendInviteList(invites, friends, myUid, onRespond)
        Column(
            Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF2E2344)).padding(20.dp)
        ) {
            if (friend == null) {
                Text("Chưa chọn bạn", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Mời bạn bè, rồi chọn người đã đồng ý để so gu.", color = Muted, fontSize = 13.sp)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                    FriendAvatar(myAvatarUrl, 36.dp)
                    FriendAvatar(friend.avatarUrl, 36.dp)
                }
                Text(
                    current?.let { "${it.matchPercent}%" } ?: if (errorMessage != null) "--" else "…",
                    color = Lime, fontSize = 56.sp, fontWeight = FontWeight.ExtraBold
                )
                Text("Bạn × ${friend.name}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                val common = current?.commonArtists.orEmpty()
                Text(
                    errorMessage?.takeIf { current == null }
                        ?: if (common.isEmpty()) "Độ hợp gu từ lịch sử nghe công khai." else "Cùng nghe: ${common.joinToString()}",
                    color = Muted, fontSize = 12.sp
                )
            }
        }
        if (friend != null) {
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onPlay,
                    enabled = current != null && current.blendedSongIds.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = Lilac, contentColor = Color(0xFF211A31)),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("▶  Phát Blend", fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = { page = BlendPage.Songs },
                    enabled = tracks.isNotEmpty() && current != null,
                    modifier = Modifier.height(48.dp)
                ) { Text("☰", color = Color.White, fontSize = 18.sp) }
            }
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { page = BlendPage.Pick }, modifier = Modifier.weight(1f).height(48.dp)) {
                Text("Chọn bạn bè", color = Color.White)
            }
            OutlinedButton(
                onClick = { page = BlendPage.Playlist },
                enabled = canSave,
                modifier = Modifier.weight(1f).height(48.dp)
            ) { Text("Lưu playlist", color = if (canSave) Lime else Muted) }
        }
        if (current != null && !canSave) {
            Text("Độ hợp gu cần trên 50% để tạo playlist cộng tác.", color = Muted, fontSize = 12.sp)
        }
        Button(
            onClick = { page = BlendPage.Invite },
            colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = BrowseDesign.Background),
            modifier = Modifier.padding(top = 10.dp).fillMaxWidth().height(48.dp)
        ) { Text("+  Tạo Blend với bạn bè", fontWeight = FontWeight.Bold) }
    }

    val close = { page = BlendPage.None }
    when (page) {
        BlendPage.None -> Unit
        BlendPage.Pick -> BlendPageSheet("Chọn bạn bè", close) {
            if (accepted.isEmpty()) Text("Chưa ai đồng ý lời mời Blend.", color = Muted, fontSize = 13.sp)
            LazyColumn {
                itemsIndexed(accepted, key = { _, p -> p.id }) { _, person ->
                    PersonLine(person, if (person.id == friend?.id) "Đang chọn" else "", { onSelectFriend(person); close() })
                }
            }
        }
        BlendPage.Invite -> BlendPageSheet("Mời tạo Blend", close) {
            val others = friends - accepted.toSet()
            if (others.isEmpty()) Text("Không còn bạn nào để mời.", color = Muted, fontSize = 13.sp)
            LazyColumn {
                itemsIndexed(others, key = { _, p -> p.id }) { _, person ->
                    val pending = blendInvite(person.id).any { it.status == "pending" }
                    PersonLine(person, if (pending) "Đang chờ phản hồi" else "") {
                        TextButton(onClick = { onInviteBlend(person) }, enabled = !pending) {
                            Text(if (pending) "Đã mời" else "Mời", color = if (pending) Muted else Lime)
                        }
                    }
                }
            }
        }
        BlendPage.Songs -> BlendPageSheet("Bài hát chung · ${tracks.size}", close) {
            LazyColumn {
                itemsIndexed(tracks) { index, track ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPlayFrom(index) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)).background(Surface),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("♪", color = Lilac)
                            AsyncImage(
                                model = track.coverUrl.ifBlank { null }, contentDescription = null,
                                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(track.title, color = Color.White, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist, color = Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        BlendPage.Playlist -> BlendPageSheet("Playlist cộng tác", close) {
            var name by remember { mutableStateOf("Blend · ${friend?.name.orEmpty()}") }
            var description by remember { mutableStateOf("") }
            val status = playlistInvite?.status
            OutlinedTextField(name, { name = it.take(60) }, label = { Text("Tên playlist") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(description, { description = it.take(200) }, label = { Text("Mô tả") }, modifier = Modifier.padding(top = 8.dp).fillMaxWidth())
            Text(
                "${tracks.size} bài · Riêng tư · Cộng tác với ${friend?.name.orEmpty()}",
                color = Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp)
            )
            Text(
                when (status) {
                    "pending" -> "Đang chờ ${friend?.name.orEmpty()} phản hồi."
                    "accepted" -> if (playlistInvite.playlistId.isBlank()) "Đã đồng ý, đang tạo playlist…" else "Playlist đã được tạo."
                    "declined" -> "Lời mời trước đã bị từ chối."
                    else -> "Playlist chỉ được tạo khi người được mời đồng ý."
                },
                color = Lime, fontSize = 13.sp
            )
            Button(
                onClick = { onCreatePlaylist(name.trim(), description.trim()) },
                enabled = canSave && name.isNotBlank() && status != "pending",
                colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = BrowseDesign.Background),
                modifier = Modifier.padding(top = 12.dp).fillMaxWidth().height(48.dp)
            ) { Text("Gửi lời mời", fontWeight = FontWeight.Bold) }
        }
    }
}
