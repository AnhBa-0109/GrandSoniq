package ntu.ntth.grandsoniq.feature.social.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.feature.social.data.FriendProfile
import ntu.ntth.grandsoniq.feature.social.data.LiveJamRoom
import ntu.ntth.grandsoniq.ui.theme.BrowseDesign
import ntu.ntth.grandsoniq.ui.theme.HomeDesign

private val JamBackground = HomeDesign.Background
private val JamPanel = BrowseDesign.Surface1
private val JamAccent = BrowseDesign.Lime
private val JamMuted = BrowseDesign.Muted
private val JamSide = 20.dp

/** Thành viên đang ở trong phòng Live Jam. */
internal data class LiveJamMember(
    val id: String,
    val name: String,
    val avatarUrl: String,
    val isHost: Boolean = false,
    val isMe: Boolean = false
)

/** Dữ liệu hiển thị của phòng Live Jam. Map từ model thật của bạn sang class này. */
internal data class LiveJamSession(
    val roomId: String = "",
    val title: String = "Live Jam",
    val songTitle: String = "",
    val songArtist: String = "",
    val coverUrl: String = "",
    val positionSeconds: Int = 0,
    val durationSeconds: Int = 0,
    val isPlaying: Boolean = true,
    val capacity: Int = 6,
    val members: List<LiveJamMember> = emptyList(),
    val inviteLink: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LiveJamPanel(
    session: LiveJamSession,
    friends: List<FriendProfile>,
    onInviteFriend: (String) -> Unit,
    onSendEmoji: (String) -> Unit,
    onLeave: () -> Unit,
    onShare: () -> Unit = {},
    onTogglePlay: () -> Unit = {},
    onNextTrack: () -> Unit = {},
    canTogglePlay: Boolean = false,
    canNextTrack: Boolean = false,
    queueSongs: List<Song> = emptyList(),
    currentPlaybackSong: Song? = null,
    onSelectQueueSong: (Song) -> Unit = {},
    isSampleMode: Boolean = false,
    onMinimize: () -> Unit,
    onCloseRoom: () -> Unit
) {
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    val isHost = session.members.any { it.isMe && it.isHost }
    var showInvite by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = showInvite) { showInvite = false }

    ModalBottomSheet(
        onDismissRequest = onMinimize,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = JamBackground,
        dragHandle = null,
        shape = RoundedCornerShape(0.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = JamSide)
                .padding(top = 8.dp, bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            if (showInvite) {
                InvitePage(
                    session = session,
                    friends = friends,
                    onBack = { showInvite = false },
                    onInviteFriend = onInviteFriend,
                    onShare = onShare
                )
            } else {
                JamPage(
                    session = session,
                    isHost = isHost,
                    isSampleMode = isSampleMode,
                    onMinimize = onMinimize,
                    onInvite = { showInvite = true },
                    onSendEmoji = onSendEmoji,
                    onTogglePlay = onTogglePlay,
                    onNextTrack = onNextTrack,
                    canTogglePlay = canTogglePlay,
                    canNextTrack = canNextTrack,
                    queueSongs = queueSongs,
                    currentPlaybackSong = currentPlaybackSong,
                    onSelectQueueSong = onSelectQueueSong,
                    onExit = {
                        if (isSampleMode) onLeave() else confirmExit = true
                    }
                )
            }
        }

        if (confirmExit) {
            SocialDialog(
                title = if (isHost) "Đóng phòng?" else "Rời phòng?",
                onDismiss = { confirmExit = false }
            ) {
                Text(
                    if (isHost) "Bạn có chắc muốn đóng phòng Live Jam? Mọi người sẽ rời phòng."
                    else "Bạn có chắc muốn rời phòng không?",
                    color = JamMuted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JamButton(if (isHost) "Giữ phòng" else "Ở lại", Modifier.weight(1f), onClick = { confirmExit = false })
                    JamButton(
                        if (isHost) "Đóng phòng" else "Rời phòng",
                        Modifier.weight(1f),
                        primary = true,
                        onClick = {
                            confirmExit = false
                            if (isHost) onCloseRoom() else onLeave()
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun JamTopBar(title: String, onBack: () -> Unit, showMore: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(JamPanel),
            contentAlignment = Alignment.Center
        ) {
            IconButton(onClick = onBack) {
                Icon(GrandSoniqIcons.Back, contentDescription = "Quay lại", tint = Color.White)
            }
        }
        Text(
            title,
            modifier = Modifier.weight(1f),
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        )
        if (showMore) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(JamPanel),
                contentAlignment = Alignment.Center
            ) {
                Text("•••", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private val JamLilacButton = Color(0xFFD9CCFF)

@Composable
private fun JamButton(
    label: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier
            .height(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (primary) JamLilacButton else Color(0xFF2A2438))
            .alpha(if (enabled) 1f else 0.5f)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (primary) Color(0xFF1E1A2E) else Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun JamPage(
    session: LiveJamSession,
    isHost: Boolean,
    isSampleMode: Boolean,
    onMinimize: () -> Unit,
    onInvite: () -> Unit,
    onSendEmoji: (String) -> Unit,
    onTogglePlay: () -> Unit,
    onNextTrack: () -> Unit,
    canTogglePlay: Boolean,
    canNextTrack: Boolean,
    queueSongs: List<Song>,
    currentPlaybackSong: Song?,
    onSelectQueueSong: (Song) -> Unit,
    onExit: () -> Unit
) {
    var showMembers by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val cardShape = RoundedCornerShape(18.dp)
    var displayPositionSec by remember(session.roomId, session.songTitle, session.positionSeconds) {
        mutableIntStateOf(session.positionSeconds.coerceAtLeast(0))
    }
    LaunchedEffect(session.roomId, session.songTitle, session.isPlaying, session.positionSeconds) {
        displayPositionSec = session.positionSeconds.coerceAtLeast(0)
        while (session.isPlaying && session.songTitle.isNotBlank()) {
            delay(1_000L)
            val next = displayPositionSec + 1
            displayPositionSec = if (session.durationSeconds > 0) {
                next.coerceAtMost(session.durationSeconds)
            } else next
        }
    }

    // Đầu trang: tên phòng và nút thu nhỏ
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WaveformBars(color = JamAccent)
                Text("LIVE JAM", color = JamAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            }
            Text(
                session.title,
                color = Color.White,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "Bạn là ${if (isHost) "chủ phòng" else "thành viên"} · ${session.members.size}/${session.capacity} người",
                color = JamMuted,
                fontSize = 13.sp
            )
        }
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(JamPanel)
                .clickable(role = Role.Button, onClick = onMinimize),
            contentAlignment = Alignment.Center
        ) {
            Icon(GrandSoniqIcons.Close, contentDescription = "Thu nhỏ phòng", tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }

    // Trình phát
    Column(
        Modifier.padding(top = 14.dp).fillMaxWidth().clip(cardShape).background(JamPanel).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF2A1F47), Color(0xFF15111F))))
        ) {
            if (session.coverUrl.isNotBlank()) {
                AsyncImage(
                    model = session.coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().fillMaxHeight()
                )
            } else {
                JamArtwork(Modifier.align(Alignment.Center).size(150.dp))
            }
            Row(
                Modifier.padding(10.dp).clip(RoundedCornerShape(50)).background(Color(0xCC15111F))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WaveformBars(color = JamAccent)
                Text(if (session.isPlaying) "ĐANG PHÁT" else "TẠM DỪNG", color = JamAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("ĐANG PHÁT TRONG PHÒNG", color = JamLilacButton, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(
                session.songTitle.ifBlank { "Chưa phát bài nào" },
                color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (session.songArtist.isNotBlank()) Text(session.songArtist, color = JamMuted, fontSize = 13.sp, maxLines = 1)
        }
        val fraction = if (session.durationSeconds > 0) {
            (displayPositionSec.toFloat() / session.durationSeconds).coerceIn(0f, 1f)
        } else 0f
        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)).background(Color(0xFF4A4358))) {
            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(JamAccent))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatJamTime(displayPositionSec), color = JamMuted, fontSize = 12.sp)
            Text(
                if (session.durationSeconds > 0) formatJamTime(session.durationSeconds) else "--:--",
                color = JamMuted, fontSize = 12.sp
            )
        }
        if (isHost) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JamButton(
                    label = if (session.isPlaying) "⏸  Tạm dừng" else "▷  Phát nhạc",
                    modifier = Modifier.weight(2f),
                    primary = true,
                    enabled = canTogglePlay,
                    onClick = onTogglePlay
                )
                JamButton(
                    label = "Bài kế",
                    modifier = Modifier.weight(1f),
                    enabled = canNextTrack,
                    onClick = onNextTrack
                )
            }
        } else {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(JamAccent.copy(alpha = 0.1f))
                    .padding(12.dp)
            ) {
                Text("Theo tiến độ chủ phòng", color = JamAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Chỉ chủ phòng điều khiển phát nhạc.", color = JamMuted, fontSize = 12.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("💚", "✨", "👏").forEach { emoji ->
                JamButton(emoji, Modifier.width(52.dp), onClick = { onSendEmoji(emoji) })
            }
        }
    }

    // Tab Hàng đợi / Thành viên
    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        JamButton("Hàng đợi", Modifier.weight(1f), primary = !showMembers, onClick = { showMembers = false })
        JamButton("Thành viên", Modifier.weight(1f), primary = showMembers, onClick = { showMembers = true })
    }
    Column(
        Modifier.padding(top = 10.dp).fillMaxWidth().clip(cardShape).background(JamPanel).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showMembers) {
            session.members.chunked(3).forEach { rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowItems.forEach { member -> MemberCard(member, Modifier.weight(1f)) }
                    repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            JamButton("+  Mời bạn", Modifier.fillMaxWidth(), onClick = onInvite)
        } else {
            Text("Tiếp theo", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            if (queueSongs.isEmpty()) {
                Text(
                    if (isHost) "Hãy chọn một bài từ trình phát để thêm vào phòng."
                    else "Chủ phòng chưa thêm bài nào vào hàng đợi.",
                    color = JamMuted,
                    fontSize = 12.sp
                )
            } else {
                queueSongs.take(8).forEach { song ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF241E33))
                            .clickable(enabled = isHost, role = Role.Button) { onSelectQueueSong(song) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                song.title,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                song.artistName.ifBlank { "Nghệ sĩ" },
                                color = JamMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isHost) {
                            Text("Phát", color = JamAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            if (isHost && currentPlaybackSong != null) {
                JamButton(
                    label = "+  Phát bài đang mở (${currentPlaybackSong.title})",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onSelectQueueSong(currentPlaybackSong) }
                )
            }
        }
    }

    if (!isSampleMode) {
        JamButton("Sao chép mã phòng", Modifier.padding(top = 10.dp).fillMaxWidth(), onClick = {
            copyTextToClipboard(context, "Live Jam Room ID", session.roomId)
            android.widget.Toast.makeText(context, "Đã sao chép mã phòng", android.widget.Toast.LENGTH_SHORT).show()
        })
    }
    Row(
        Modifier.padding(top = 8.dp).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            if (isSampleMode) "Phiên nghe thử cục bộ" else "Đồng bộ trực tiếp theo thời gian thực",
            modifier = Modifier.weight(1f),
            color = JamMuted,
            fontSize = 11.sp
        )
        Text(
            when {
                isSampleMode -> "Đóng phiên thử"
                isHost -> "Đóng phòng"
                else -> "Rời phòng"
            },
            modifier = Modifier.clickable(role = Role.Button, onClick = onExit).padding(vertical = 14.dp, horizontal = 4.dp),
            color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun MemberCard(member: LiveJamMember, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(JamPanel)
            .padding(vertical = 16.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FriendAvatar(member.avatarUrl, 44.dp)
        Text(
            if (member.isMe) "Bạn" else member.name,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            if (member.isHost) "Chủ phòng" else "Đang nghe",
            color = JamMuted,
            fontSize = 11.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun InvitePage(
    session: LiveJamSession,
    friends: List<FriendProfile>,
    onBack: () -> Unit,
    onInviteFriend: (String) -> Unit,
    onShare: () -> Unit
) {
    val context = LocalContext.current
    val memberIds = session.members.map { it.id }.toSet()
    val free = (session.capacity - session.members.size).coerceAtLeast(0)

    JamTopBar("Mời vào Jam", onBack, showMore = false)

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF3A2D5C), Color(0xFF211A31))))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            "LIVE JAM  /  PHÒNG CỦA BẠN",
            color = JamAccent,
            fontSize = 11.sp,
            letterSpacing = 1.2.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            session.title,
            color = Color.White,
            fontSize = 28.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            "${session.members.size} / ${session.capacity} người · Còn $free chỗ trống",
            color = Color(0xFFCFC8E2),
            fontSize = 13.sp
        )
        RoomIdChip(session.roomId, Modifier.padding(top = 4.dp))
    }

    Column(
        Modifier
            .padding(top = 14.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(JamPanel)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("🔗", fontSize = 16.sp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Chia sẻ liên kết", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Ai có liên kết có thể tham gia khi phòng còn chỗ.",
                    color = JamMuted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(50))
                .background(JamAccent)
                .clickable(role = Role.Button) {
                    copyTextToClipboard(context, "Live Jam Link", session.inviteLink)
                    android.widget.Toast
                        .makeText(context, "Đã sao chép liên kết", android.widget.Toast.LENGTH_SHORT)
                        .show()
                },
            contentAlignment = Alignment.Center
        ) {
            Text("🔗  Sao chép liên kết", color = JamBackground, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0xFF2E2A3A))
                .clickable(role = Role.Button, onClick = onShare),
            contentAlignment = Alignment.Center
        ) {
            Text("Chia sẻ cho bạn bè", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }

    FriendSectionTitle("Mời từ Bạn bè", Modifier.padding(top = 24.dp, bottom = 12.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        friends.forEach { person ->
            val inRoom = person.id in memberIds
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(JamPanel)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FriendAvatar(person.avatarUrl, 40.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        person.name,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val status = (if (person.isNowPlaying) "Đang nghe" else "Đang trực tuyến") +
                        if (inRoom) " · Đã tham gia" else ""
                    Text(status, color = JamMuted, fontSize = 12.sp, maxLines = 1)
                }
                if (inRoom) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF2E2A3A))
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text("Trong phòng", color = Color(0xFFCFC8E2), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(JamAccent)
                            .clickable(role = Role.Button) { onInviteFriend(person.id) }
                            .padding(horizontal = 16.dp, vertical = 7.dp)
                    ) {
                        Text("Mời", color = JamBackground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomIdChip(roomId: String, modifier: Modifier = Modifier) {
    if (roomId.isBlank()) return
    val context = LocalContext.current
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x33FFFFFF))
            .clickable(role = Role.Button) {
                copyTextToClipboard(context, "Live Jam Room ID", roomId)
                android.widget.Toast
                    .makeText(context, "Đã sao chép mã phòng", android.widget.Toast.LENGTH_SHORT)
                    .show()
            }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Mã phòng", color = Color(0xFFCFC8E2), fontSize = 12.sp)
        Text(roomId, color = Color.White, fontSize = 12.sp, letterSpacing = 0.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text("Sao chép", color = JamAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

private fun copyTextToClipboard(context: android.content.Context, label: String, text: String) {
    val manager = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        ?: return
    manager.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
}

private fun formatJamTime(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

/** Map model phòng từ Firestore sang dữ liệu hiển thị của màn Live Jam. */
internal fun LiveJamRoom.toSession(
    myUid: String?,
    myAvatarUrl: String,
    people: List<FriendProfile>
): LiveJamSession {
    val members = memberIds.map { uid ->
        val person = people.firstOrNull { it.id == uid }
        val isMe = uid == myUid
        LiveJamMember(
            id = uid,
            name = if (isMe) "Bạn" else person?.name ?: "Người dùng",
            avatarUrl = if (isMe) myAvatarUrl else person?.avatarUrl.orEmpty(),
            isHost = uid == hostId,
            isMe = isMe
        )
    }
    val otherHostName = members.firstOrNull { it.isHost }?.takeUnless { it.isMe }?.name
    return LiveJamSession(
        roomId = roomId,
        title = title.ifBlank { otherHostName?.let { "Phòng của $it" } ?: "Phòng của bạn" },
        songTitle = trackTitle,
        songArtist = trackArtist,
        coverUrl = people.firstOrNull { trackId.isNotBlank() && it.currentSongId == trackId }
            ?.currentSongCover.orEmpty(),
        positionSeconds = (expectedPositionMs() / 1000L).toInt(),
        isPlaying = isPlaying,
        capacity = maxMembers,
        members = members,
        inviteLink = inviteLink
    )
}
