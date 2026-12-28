package ntu.ntth.grandsoniq.feature.social.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.core.ui.rememberCoverColor
import ntu.ntth.grandsoniq.feature.social.data.FriendProfile
import ntu.ntth.grandsoniq.feature.social.data.LiveJamRoom
import ntu.ntth.grandsoniq.feature.social.data.LiveJamRoomCode
import ntu.ntth.grandsoniq.ui.theme.BrowseDesign
import ntu.ntth.grandsoniq.ui.theme.HomeDesign
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.semantics
import ntu.ntth.grandsoniq.core.common.GrandSoniqQrCode
import ntu.ntth.grandsoniq.core.ui.BrowseSearchField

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
    val extrapolatePosition: Boolean = true,
    val hostDisconnected: Boolean = false,
    val pendingInviteCount: Int = 0,
    val capacity: Int = 6,
    val members: List<LiveJamMember> = emptyList(),
    val inviteLink: String = "",
    val reactionCounts: Map<String, Int> = emptyMap(),
    val lastReaction: String = ""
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
    onCloseRoom: () -> Unit,
    queueContent: (@Composable () -> Unit)? = null,
    onTransferHost: ((String) -> Unit)? = null,
    onResync: () -> Unit = {},
    onKickMember: ((String) -> Unit)? = null,
    isQueueDragging: Boolean = false,
    isBackdropBlurred: Boolean = false
) {
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    var memberToKick by remember { mutableStateOf<LiveJamMember?>(null) }
    val isHost = session.members.any { it.isMe && it.isHost }
    var showInvite by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = showInvite) { showInvite = false }

    val coverTint = rememberCoverColor(session.coverUrl, Color(0xFFD89B4C))
    val topAmbient = remember(coverTint) { lerp(coverTint, Color(0xFF101216), 0.58f) }
    val midAmbient = remember(coverTint) { lerp(coverTint, Color(0xFF0B0C0F), 0.76f) }
    val glowCore = remember(coverTint) { lerp(coverTint, Color.White, 0.14f) }
    val contentScrollState = rememberScrollState()
    val backdropBlurRadius by animateDpAsState(
        targetValue = if (isBackdropBlurred) 12.dp else 0.dp,
        animationSpec = tween(220),
        label = "live_jam_backdrop_blur"
    )

    ModalBottomSheet(
        onDismissRequest = onMinimize,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetGesturesEnabled = !isQueueDragging && contentScrollState.value == 0,
        containerColor = Color.Transparent,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        dragHandle = null,
        shape = RoundedCornerShape(0.dp)
    ) {
        val dialogView = LocalView.current
        LaunchedEffect(dialogView) {
            val window = (dialogView.parent as? DialogWindowProvider)?.window ?: return@LaunchedEffect
            WindowCompat.getInsetsController(window, dialogView).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .background(
                    Brush.verticalGradient(
                        0.00f to topAmbient,
                        0.36f to midAmbient,
                        0.66f to Color(0xFF090A0D),
                        1.00f to Color(0xFF07080A)
                    )
                )
                .then(if (backdropBlurRadius > 0.dp) Modifier.blur(backdropBlurRadius) else Modifier)
                .drawWithCache {
                    val coverGlow = Brush.radialGradient(
                        colors = listOf(
                            glowCore.copy(alpha = 0.44f),
                            coverTint.copy(alpha = 0.20f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.44f, size.height * 0.23f),
                        radius = size.width * 1.05f
                    )
                    val limeGlow = Brush.radialGradient(
                        colors = listOf(JamAccent.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.07f),
                        radius = size.width * 0.55f
                    )
                    onDrawBehind {
                        drawRect(coverGlow)
                        drawRect(limeGlow)
                    }
                }
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .statusBarsPadding()
                    .verticalScroll(contentScrollState, enabled = !isQueueDragging)
                    .padding(horizontal = 18.dp)
                    .padding(top = 8.dp, bottom = 24.dp)
                    .navigationBarsPadding()
            ) {
                if (showInvite) {
                    LiveJamInvitePage(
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
                        onResync = onResync,
                        queueContent = queueContent,
                        onTogglePlay = onTogglePlay,
                        onNextTrack = onNextTrack,
                        canTogglePlay = canTogglePlay,
                        canNextTrack = canNextTrack,
                        queueSongs = queueSongs,
                        currentPlaybackSong = currentPlaybackSong,
                        onSelectQueueSong = onSelectQueueSong,
                        onKickMember = if (isHost && !isSampleMode && onKickMember != null) { member ->
                            memberToKick = member
                        } else null,
                        onExit = {
                            if (isSampleMode) onLeave() else confirmExit = true
                        }
                    )
                }
            }
        }

        memberToKick?.let { target ->
            SocialDialog(
                title = "Mời thành viên ra khỏi phòng?",
                onDismiss = { memberToKick = null }
            ) {
                Text(
                    "${target.name} sẽ bị đưa ra khỏi phòng Live Jam này.",
                    color = JamMuted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JamButton("Hủy", Modifier.weight(1f), onClick = { memberToKick = null })
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFEF4444))
                            .clickable(role = Role.Button) {
                                memberToKick = null
                                onKickMember?.invoke(target.id)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Mời ra", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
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
                if (isHost && onTransferHost != null && session.members.size > 1) {
                    session.members.filterNot { it.isMe }.forEach { member ->
                        JamButton("Giao cho ${member.name} và rời", Modifier.fillMaxWidth(), onClick = {
                            confirmExit = false
                            onTransferHost(member.id)
                        })
                    }
                }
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
    onResync: () -> Unit,
    queueContent: (@Composable () -> Unit)?,
    onTogglePlay: () -> Unit,
    onNextTrack: () -> Unit,
    canTogglePlay: Boolean,
    canNextTrack: Boolean,
    queueSongs: List<Song>,
    currentPlaybackSong: Song?,
    onSelectQueueSong: (Song) -> Unit,
    onKickMember: ((LiveJamMember) -> Unit)? = null,
    onExit: () -> Unit
) {
    var showMembers by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val cardShape = RoundedCornerShape(26.dp)
    var displayPositionSec by remember(session.roomId, session.songTitle, session.positionSeconds) {
        mutableIntStateOf(session.positionSeconds.coerceAtLeast(0))
    }
    LaunchedEffect(session.roomId, session.songTitle, session.isPlaying, session.positionSeconds) {
        displayPositionSec = session.positionSeconds.coerceAtLeast(0)
        while (session.extrapolatePosition && session.isPlaying && session.songTitle.isNotBlank()) {
            delay(1_000L)
            val next = displayPositionSec + 1
            displayPositionSec = if (session.durationSeconds > 0) {
                next.coerceAtMost(session.durationSeconds)
            } else next
        }
    }

    val floatingEmojis = remember { mutableStateListOf<Pair<Long, String>>() }

    // 1. Top Header: Thu nhỏ | Tên phòng | Đóng / Rời phòng
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Thu nhỏ phòng", onClick = onMinimize),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = GrandSoniqIcons.ChevronDown,
                contentDescription = "Thu nhỏ phòng",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (session.hostDisconnected) Color(0xFFFF6B6B) else JamAccent)
                )
                Text(
                    text = session.title,
                    color = Color.White,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (isHost) "Phòng của bạn · Chủ phòng" else "Đang nghe cùng · Thành viên",
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 11.sp,
                maxLines = 1
            )
        }

        Box(
            modifier = Modifier
                .height(34.dp)
                .clip(CircleShape)
                .background(Color(0xFFEF4444).copy(alpha = 0.14f))
                .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.34f), CircleShape)
                .clickable(role = Role.Button, onClick = onExit)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = when {
                    isSampleMode -> "Đóng"
                    isHost -> "Đóng phòng"
                    else -> "Rời phòng"
                },
                color = Color(0xFFFCA5A5),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }

    // 2. Presence Bar: Quan sát thành viên ngay tầm mắt & nút Mời / Sao chép mã
    Row(
        modifier = Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(role = Role.Button) { showMembers = true },
            verticalAlignment = Alignment.CenterVertically
        ) {
            val previewMembers = session.members.take(3)
            Row(horizontalArrangement = Arrangement.spacedBy((-7).dp)) {
                previewMembers.forEach { member ->
                    FriendAvatar(
                        url = member.avatarUrl,
                        size = 28.dp,
                        modifier = Modifier.border(
                            1.5.dp,
                            if (member.isHost) JamAccent else Color(0xFF13161B),
                            CircleShape
                        ),
                        name = member.name
                    )
                }
                val emptySlots = (3 - previewMembers.size).coerceAtLeast(0)
                repeat(emptySlots) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("+", color = Color.White.copy(alpha = 0.45f), fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.width(9.dp))
            Text(
                text = "${session.members.size}/${session.capacity} đang nghe",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isSampleMode) {
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.09f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .clickable(role = Role.Button) {
                            copyTextToClipboard(context, "Live Jam Room ID", session.roomId)
                            Toast.makeText(context, "Đã sao chép mã phòng", Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = formatLiveJamRoomCode(session.roomId),
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            Row(
                modifier = Modifier
                    .height(30.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.13f))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                    .clickable(role = Role.Button, onClick = onInvite)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = GrandSoniqIcons.PersonAdd,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "Mời bạn",
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    // 3. Stage Đang phát kính mờ thoáng & cân đối
    Box(
        modifier = Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.04f))
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.18f), cardShape)
                .padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GrandSoniqArtwork(
                    url = session.coverUrl,
                    modifier = Modifier
                        .size(82.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(18.dp)),
                    shape = RoundedCornerShape(18.dp),
                    fallbackIcon = GrandSoniqIcons.MusicNote
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = when {
                            session.hostDisconnected -> "CHỦ PHÒNG MẤT KẾT NỐI"
                            session.isPlaying -> "ĐANG PHÁT"
                            else -> "TẠM DỪNG"
                        },
                        color = JamAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = session.songTitle.ifBlank { "Chưa phát bài nào" },
                        color = Color.White,
                        fontSize = 18.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (session.songArtist.isNotBlank()) {
                        Text(
                            text = session.songArtist,
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            val fraction = if (session.durationSeconds > 0) {
                (displayPositionSec.toFloat() / session.durationSeconds).coerceIn(0f, 1f)
            } else 0f

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(JamAccent)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(formatJamTime(displayPositionSec), color = Color.White.copy(alpha = 0.56f), fontSize = 10.5.sp)
                        Text(
                            if (session.durationSeconds > 0) formatJamTime(session.durationSeconds) else "--:--",
                            color = Color.White.copy(alpha = 0.56f),
                            fontSize = 10.5.sp
                        )
                    }
                }

                if (isHost) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (canTogglePlay) JamAccent else JamAccent.copy(alpha = 0.45f))
                                .clickable(enabled = canTogglePlay, role = Role.Button, onClick = onTogglePlay),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (session.isPlaying) GrandSoniqIcons.Pause else GrandSoniqIcons.Play,
                                contentDescription = if (session.isPlaying) "Tạm dừng" else "Phát nhạc",
                                tint = Color(0xFF090C08),
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (canNextTrack) 0.12f else 0.05f))
                                .border(1.dp, Color.White.copy(alpha = if (canNextTrack) 0.18f else 0.08f), CircleShape)
                                .clickable(enabled = canNextTrack, role = Role.Button, onClick = onNextTrack),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = GrandSoniqIcons.SkipNext,
                                contentDescription = "Bài kế",
                                tint = Color.White.copy(alpha = if (canNextTrack) 1f else 0.4f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                            .clickable(role = Role.Button, onClick = onResync)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Đồng bộ lại",
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        floatingEmojis.forEach { (id, emoji) ->
            FloatingReactionBubble(
                key = id,
                emoji = emoji,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 26.dp, bottom = 12.dp),
                onDone = { floatingEmojis.removeAll { it.first == id } }
            )
        }
    }

    // 4. Thanh Thả cảm xúc tách riêng gọn gàng
    Row(
        modifier = Modifier
            .padding(top = 10.dp)
            .fillMaxWidth()
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.09f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = session.lastReaction.ifBlank { "Thả cảm xúc" },
            color = Color.White.copy(alpha = 0.64f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp, end = 6.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("💚", "✨", "👏").forEach { emoji ->
                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                        .clickable(role = Role.Button) {
                            floatingEmojis.add(System.nanoTime() to emoji)
                            onSendEmoji(emoji)
                        }
                        .padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(emoji, fontSize = 12.sp)
                    Text(
                        text = "${session.reactionCounts[emoji] ?: 0}",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    // 5. Segmented Tabs kính mờ: Hàng chờ | Thành viên
    Row(
        modifier = Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        JamSegmentTab(
            label = "Hàng chờ",
            selected = !showMembers,
            onClick = { showMembers = false },
            modifier = Modifier.weight(1f)
        )
        JamSegmentTab(
            label = "Thành viên (${session.members.size}/${session.capacity})",
            selected = showMembers,
            onClick = { showMembers = true },
            modifier = Modifier.weight(1f)
        )
    }

    Column(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        if (showMembers) {
            session.members.chunked(3).forEach { rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowItems.forEach { member ->
                        MemberCard(
                            member = member,
                            onKick = onKickMember?.takeIf { !member.isMe && !member.isHost }?.let { kick ->
                                { kick(member) }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    .clickable(role = Role.Button, onClick = onInvite),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
            ) {
                Icon(
                    imageVector = GrandSoniqIcons.PersonAdd,
                    contentDescription = null,
                    tint = JamAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text("Mời bạn bè", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        } else if (queueContent != null) {
            queueContent()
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
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(16.dp))
                            .clickable(enabled = isHost, role = Role.Button) { onSelectQueueSong(song) }
                            .padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GrandSoniqArtwork(
                            url = song.coverUrl,
                            modifier = Modifier.size(42.dp),
                            shape = RoundedCornerShape(10.dp),
                            fallbackIcon = GrandSoniqIcons.MusicNote
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                song.title,
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                song.artistName.ifBlank { "Nghệ sĩ" },
                                color = JamMuted,
                                fontSize = 11.5.sp,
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

    if (isSampleMode) {
        Text("Phiên nghe thử cục bộ", modifier = Modifier.padding(top = 12.dp), color = JamMuted, fontSize = 11.sp)
    }
}

@Composable
private fun JamSegmentTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.Transparent)
            .then(
                if (selected) Modifier.border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                else Modifier
            )
            .clickable(role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else JamMuted,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FloatingReactionBubble(
    key: Long,
    emoji: String,
    modifier: Modifier = Modifier,
    onDone: () -> Unit
) {
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        progress.animateTo(1f, animationSpec = tween(durationMillis = 850))
        onDone()
    }
    Text(
        text = emoji,
        fontSize = 20.sp,
        modifier = modifier
            .graphicsLayer {
                translationY = (-58.dp * progress.value).toPx()
                alpha = 1f - progress.value
                val scale = 0.9f + 0.35f * progress.value
                scaleX = scale
                scaleY = scale
            }
    )
}

@Composable
private fun MemberCard(
    member: LiveJamMember,
    onKick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .clip(cardShape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), cardShape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FriendAvatar(member.avatarUrl, 44.dp, name = member.name)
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
                color = if (member.isHost) JamAccent else JamMuted,
                fontSize = 11.sp,
                maxLines = 1
            )
        }

        if (onKick != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFEF4444).copy(alpha = 0.18f))
                    .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.40f), CircleShape)
                    .clickable(role = Role.Button, onClickLabel = "Mời ${member.name} ra khỏi phòng", onClick = onKick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = GrandSoniqIcons.Close,
                    contentDescription = "Mời ${member.name} ra khỏi phòng",
                    tint = Color(0xFFFCA5A5),
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

/** Groups the underlying room ID for legibility without changing its actual value. */
internal fun formatLiveJamRoomCode(roomId: String): String =
    if (LiveJamRoomCode.isCode(roomId)) roomId else roomId.chunked(4).joinToString(" · ")

internal fun copyTextToClipboard(context: android.content.Context, label: String, text: String) {
    val manager = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        ?: return
    manager.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
}

private fun formatJamTime(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
internal fun MinimizedLiveJamBanner(
    roomTitle: String,
    memberCount: Int,
    trackTitle: String,
    coverUrl: String,
    isHost: Boolean,
    status: LiveJamDockStatus,
    resyncing: Boolean,
    onOpenRoom: () -> Unit,
    onReturnAndSync: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isHostDisconnected = status == LiveJamDockStatus.DISCONNECTED
    val isSoloListening = status == LiveJamDockStatus.SOLO
    val canReturn = !isHost && (isSoloListening || status == LiveJamDockStatus.LOCALLY_PAUSED)
    val coverTint = rememberCoverColor(coverUrl, Color(0xFF3E4A59))
    val animatedCoverTint by animateColorAsState(
        targetValue = coverTint,
        animationSpec = tween(400),
        label = "minimized_jam_cover_tint"
    )
    val bgLeft = remember(animatedCoverTint, isHostDisconnected, isSoloListening) {
        when {
            isHostDisconnected -> Color(0xFF381C20)
            isSoloListening -> lerp(animatedCoverTint, Color(0xFF2A2116), 0.65f)
            else -> lerp(animatedCoverTint, Color(0xFF161A20), 0.54f)
        }
    }
    val bgRight = remember(animatedCoverTint, isHostDisconnected, isSoloListening) {
        when {
            isHostDisconnected -> Color(0xFF1E1215)
            isSoloListening -> lerp(animatedCoverTint, Color(0xFF141210), 0.82f)
            else -> lerp(animatedCoverTint, Color(0xFF0E1116), 0.78f)
        }
    }
    val statusColor by animateColorAsState(
        targetValue = when (status) {
            LiveJamDockStatus.LISTENING -> Color(0xFFD3FF52)
            LiveJamDockStatus.SOLO -> Color(0xFFFBBF24)
            LiveJamDockStatus.DISCONNECTED -> Color(0xFFFF6B6B)
            else -> Color(0xFF8E8C99)
        },
        animationSpec = tween(180),
        label = "live_jam_status"
    )
    val chipLabel = when (status) {
        LiveJamDockStatus.DISCONNECTED -> "Mất kết nối"
        LiveJamDockStatus.SOLO -> "Đang nghe riêng"
        LiveJamDockStatus.LOCALLY_PAUSED, LiveJamDockStatus.HOST_PAUSED -> "Tạm dừng"
        LiveJamDockStatus.SYNCING -> "Đang đồng bộ"
        LiveJamDockStatus.LISTENING -> "Đang nghe cùng"
    }
    val subtitleText = when (status) {
        LiveJamDockStatus.DISCONNECTED -> "Chủ phòng đang mất kết nối · $memberCount người trong phòng"
        LiveJamDockStatus.SOLO -> {
            val playingText = trackTitle.ifBlank { "Chưa phát nhạc" }
            "Bạn đang nghe riêng · Phòng: $playingText"
        }
        LiveJamDockStatus.LOCALLY_PAUSED -> "Đã tạm dừng · bấm phát để nghe tiếp cùng phòng"
        LiveJamDockStatus.HOST_PAUSED -> "Chủ phòng đang tạm dừng · $memberCount người trong phòng"
        LiveJamDockStatus.SYNCING -> "$memberCount người trong phòng"
        LiveJamDockStatus.LISTENING -> if (isHost) "Bạn là chủ phòng · $memberCount người trong phòng" else "$memberCount người trong phòng"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.horizontalGradient(listOf(bgLeft, bgRight)))
            .border(1.dp, statusColor.copy(alpha = 0.34f), RoundedCornerShape(16.dp))
            .semantics {
                contentDescription = if (isHost) "$roomTitle, Chủ phòng" else roomTitle
                stateDescription = "$chipLabel. $subtitleText"
                liveRegion = LiveRegionMode.Polite
            }
            .clickable(role = Role.Button, onClick = onOpenRoom)
            .padding(start = 10.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(modifier = Modifier.size(36.dp)) {
            GrandSoniqArtwork(
                url = coverUrl,
                modifier = Modifier
                    .size(36.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(10.dp)),
                shape = RoundedCornerShape(10.dp),
                fallbackIcon = GrandSoniqIcons.MusicNote
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(statusColor)
                    .border(1.5.dp, Color(0xFF141816), CircleShape)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = roomTitle,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isHost) Text(
                    text = "Chủ phòng",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 9.sp,
                    modifier = Modifier.widthIn(max = 57.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = chipLabel,
                    color = statusColor,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .widthIn(max = 88.dp)
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
            Text(
                text = subtitleText,
                color = Color.White.copy(alpha = 0.68f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        val actionLabel = if (canReturn) "Quay lại phòng" else "Mở lại"
        Box(
            modifier = Modifier
                .height(48.dp)
                .clip(CircleShape)
                .clickable(
                    enabled = !canReturn || !resyncing,
                    role = Role.Button,
                    onClick = if (canReturn) onReturnAndSync else onOpenRoom
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = actionLabel,
                color = if (canReturn) Color(0xFF0B0D0C) else Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 118.dp).clip(CircleShape)
                    .background(if (canReturn) JamAccent else statusColor.copy(alpha = 0.16f))
                    .padding(horizontal = 9.dp, vertical = 6.dp)
            )
        }
    }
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
        inviteLink = inviteLink,
        reactionCounts = reactionCounts,
        lastReaction = lastReactionEmoji?.let { emoji ->
            val who = members.firstOrNull { it.id == lastReactionFrom }?.name ?: "Ai đó"
            "$who vừa thả $emoji"
        }.orEmpty()
    )
}

private val InviteBackground = HomeDesign.Background
private val InvitePanel = BrowseDesign.Surface1
private val InviteAccent = BrowseDesign.Lime
private val InviteMuted = BrowseDesign.Muted
private val InviteLilac = Color(0xFFD9CCFF)
private val InviteSoft = Color(0x1FFFFFFF)

@Composable
internal fun LiveJamInvitePage(
    session: LiveJamSession,
    friends: List<FriendProfile>,
    onBack: () -> Unit,
    onInviteFriend: (String) -> Unit,
    onShare: () -> Unit
) {
    val context = LocalContext.current
    var showQr by rememberSaveable { mutableStateOf(false) }

    fun copy(label: String, value: String, message: String) {
        copyTextToClipboard(context, label, value)
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    JamTopBar("Mời bạn bè", onBack, showMore = false)

    TicketCard(session) { copy("Live Jam Room ID", session.roomId, "Đã sao chép mã phòng") }

    if (session.inviteLink.isNotBlank()) {
        Row(
            Modifier.fillMaxWidth().padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ActionTile("🔗", "Sao chép link", Modifier.weight(1f)) {
                copy("Live Jam Link", session.inviteLink, "Đã sao chép liên kết")
            }
            ActionTile("▦", if (showQr) "Ẩn mã QR" else "Mã QR", Modifier.weight(1f)) { showQr = !showQr }
            ActionTile("↗", "Chia sẻ", Modifier.weight(1f), primary = true, onClick = onShare)
        }
        if (showQr) InviteQr(session.inviteLink)
    }

    FriendList(session, friends, onInviteFriend)
}

/** Thẻ dạng vé: tên phòng, mã phòng từng ô và các chỗ ngồi. */
@Composable
private fun TicketCard(session: LiveJamSession, onCopyCode: () -> Unit) {
    val free = (session.capacity - session.members.size).coerceAtLeast(0)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF4A3580), Color(0xFF2A1F47), Color(0xFF1B1728))))
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WaveformBars(color = InviteAccent)
                Text(
                    "LIVE JAM",
                    color = InviteAccent, fontSize = 12.sp, letterSpacing = 2.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Text(
                session.title,
                modifier = Modifier.padding(top = 10.dp),
                color = Color.White, fontSize = 24.sp, lineHeight = 30.sp,
                fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Text(
                "Nhập mã này để vào phòng",
                modifier = Modifier.padding(top = 16.dp, bottom = 10.dp),
                color = InviteLilac, fontSize = 12.sp
            )
            RoomCodeTiles(session.roomId)
            Text(
                "Sao chép mã",
                modifier = Modifier
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable(role = Role.Button, onClick = onCopyCode)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                color = InviteAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold
            )
        }

        // Đường xé vé: nét đứt và hai khuyết tròn
        Canvas(Modifier.fillMaxWidth().height(24.dp)) {
            val radius = size.height / 2f
            drawLine(
                color = InviteLilac.copy(alpha = 0.35f),
                start = Offset(radius * 2f, radius),
                end = Offset(size.width - radius * 2f, radius),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
            )
            drawCircle(InviteBackground, radius, Offset(0f, radius))
            drawCircle(InviteBackground, radius, Offset(size.width, radius))
        }

        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                repeat(session.capacity) { index ->
                    Seat(session.members.getOrNull(index))
                }
            }
            Text(
                if (free > 0) "${session.members.size}/${session.capacity} người · còn $free chỗ"
                else "Phòng đã đủ ${session.capacity} người",
                modifier = Modifier.fillMaxWidth(),
                color = InviteLilac, fontSize = 12.sp, textAlign = TextAlign.Center
            )
            if (session.pendingInviteCount > 0) {
                Text(
                    "${session.pendingInviteCount} lời mời đang chờ",
                    modifier = Modifier.fillMaxWidth(),
                    color = InviteLilac, fontSize = 12.sp, textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun RoomCodeTiles(roomId: String) {
    if (!LiveJamRoomCode.isCode(roomId)) {
        // Phòng tạo trước khi đổi kiểu mã
        Text(
            formatLiveJamRoomCode(roomId),
            color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        return
    }
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = "Mã phòng " + roomId.toList().joinToString(" ")
        },
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        roomId.forEachIndexed { index, char ->
            val isLetter = index == 0
            Box(
                Modifier
                    .weight(1f)
                    .height(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isLetter) InviteAccent else InviteSoft),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    char.toString(),
                    color = if (isLetter) InviteBackground else Color.White,
                    fontSize = 24.sp, fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun Seat(member: LiveJamMember?) {
    if (member != null) {
        FriendAvatar(
            member.avatarUrl, 40.dp,
            if (member.isHost) Modifier.border(2.dp, InviteAccent, CircleShape) else Modifier,
            name = member.name
        )
    } else {
        Box(
            Modifier.size(40.dp).drawBehind {
                drawCircle(
                    color = InviteLilac.copy(alpha = 0.45f),
                    radius = size.minDimension / 2f - 1.dp.toPx(),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
                    )
                )
            },
            contentAlignment = Alignment.Center
        ) {
            Text("+", color = InviteLilac, fontSize = 16.sp)
        }
    }
}

@Composable
private fun ActionTile(
    symbol: String,
    label: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    onClick: () -> Unit
) {
    val content = if (primary) InviteBackground else Color.White
    Column(
        modifier
            .heightIn(min = 76.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (primary) InviteAccent else InvitePanel)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(symbol, color = content, fontSize = 20.sp)
        Text(label, color = content, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun InviteQr(link: String) {
    val matrix = remember(link) { runCatching { GrandSoniqQrCode.encode(link) }.getOrNull() } ?: return
    Column(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(InvitePanel)
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier.size(200.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(16.dp)
        ) {
            Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
                val cell = size.width / matrix.size
                for (row in 0 until matrix.size) {
                    for (col in 0 until matrix.size) {
                        if (matrix[row, col]) {
                            drawRect(Color(0xFF121214), Offset(col * cell, row * cell), Size(cell, cell))
                        }
                    }
                }
            }
        }
        Text("Bạn bè quét mã để vào phòng", color = InviteMuted, fontSize = 12.sp)
    }
}

@Composable
private fun FriendList(
    session: LiveJamSession,
    friends: List<FriendProfile>,
    onInviteFriend: (String) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var invited by rememberSaveable(session.roomId) { mutableStateOf(ArrayList<String>()) }
    val memberIds = session.members.map { it.id }.toSet()
    val isFull = session.members.size >= session.capacity
    val key = searchKey(query)
    val shown = friends
        .filter { searchKey(it.name).contains(key) }
        .sortedWith(compareBy<FriendProfile> { it.id in memberIds }.thenByDescending { it.isNowPlaying })

    FriendSectionTitle("Mời trực tiếp", Modifier.padding(top = 24.dp, bottom = 12.dp))

    if (friends.isEmpty()) {
        FriendsMessage("Bạn chưa có bạn bè nào. Hãy gửi mã hoặc liên kết phòng nhé.")
        return
    }
    if (friends.size > 4) {
        BrowseSearchField(
            value = query,
            onValueChange = { query = it },
            hint = "Tìm bạn bè...",
            modifier = Modifier.padding(bottom = 12.dp)
        )
    }
    if (shown.isEmpty()) FriendsMessage("Không tìm thấy bạn bè phù hợp.")

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        shown.forEach { friend ->
            val inRoom = friend.id in memberIds
            val sent = friend.id in invited
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(InvitePanel)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FriendAvatar(
                    friend.avatarUrl, 46.dp,
                    if (friend.isNowPlaying) Modifier.border(2.dp, InviteAccent, CircleShape) else Modifier,
                    name = friend.name
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        friend.name,
                        color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        if (friend.isNowPlaying) "♪ ${friend.currentSongTitle.orEmpty()}" else "Bạn bè",
                        color = if (friend.isNowPlaying) InviteAccent else InviteMuted,
                        fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                when {
                    inRoom -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(GrandSoniqIcons.Check, contentDescription = null, tint = InviteLilac, modifier = Modifier.size(14.dp))
                        Text("Trong phòng", color = InviteLilac, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    isFull -> Text("Hết chỗ", color = InviteMuted, fontSize = 12.sp)
                    // Vẫn bấm lại được để gửi lại nếu lời mời trước bị lỗi
                    else -> Box(
                        Modifier
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (sent) InviteSoft else InviteAccent)
                            .clickable(role = Role.Button) {
                                if (!sent) invited = ArrayList(invited + friend.id)
                                onInviteFriend(friend.id)
                            }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (sent) "Gửi lại" else "Mời",
                            color = if (sent) Color.White else InviteBackground,
                            fontSize = 13.sp, fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
