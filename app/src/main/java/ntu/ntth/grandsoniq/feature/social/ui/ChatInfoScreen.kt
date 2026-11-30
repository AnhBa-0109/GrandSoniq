package ntu.ntth.grandsoniq.feature.social.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.AssetSvgIcon

private val InfoSurface = Color(0xFF191E1B)
private val InfoAction = Color(0xFF242B26)
private val InfoBorder = Color(0xFF343D36)
private val InfoForeground = Color(0xFFF3F5EF)
private val InfoMuted = Color(0xFFB2BBB4)

@Composable
internal fun ChatInfoScreen(
    title: String,
    avatar: String?,
    songs: List<Song>,
    muted: Boolean,
    onBack: () -> Unit,
    onToggleMute: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                ChatBackButton(onBack, Modifier.align(Alignment.Start).padding(start = 8.dp, top = 12.dp))
                ChatAvatar(avatar, 80.dp)
                Text(
                    title, Modifier.padding(top = 16.dp).semantics { heading() },
                    color = InfoForeground, fontSize = 28.sp, lineHeight = 36.sp,
                    letterSpacing = (-0.2).sp, fontWeight = FontWeight.Bold
                )
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, top = 20.dp, end = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    InfoActionButton(
                        label = stringResource(R.string.friends_chat_profile),
                        icon = "social/chat-profile.svg",
                        modifier = Modifier.weight(1f)
                    )
                    InfoActionButton(
                        label = stringResource(
                            if (muted) R.string.friends_chat_unmute else R.string.friends_chat_mute
                        ),
                        icon = "social/chat-mute.svg",
                        modifier = Modifier.weight(1f),
                        onClick = onToggleMute
                    )
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, top = 34.dp, end = 20.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.friends_chat_shared_music), Modifier.semantics { heading() },
                    color = InfoForeground, fontSize = 18.sp, lineHeight = 26.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    stringResource(R.string.friends_chat_track_count, songs.size),
                    color = InfoMuted, fontSize = 14.sp, lineHeight = 20.sp
                )
            }
        }
        if (songs.isEmpty()) {
            item {
                FriendsMessage(
                    stringResource(R.string.friends_chat_no_shared_music),
                    Modifier.padding(horizontal = 20.dp)
                )
            }
        } else {
            item {
                val shape = RoundedCornerShape(16.dp)
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(shape).background(InfoSurface)
                        .border(1.dp, InfoBorder, shape)
                ) {
                    songs.forEachIndexed { index, song ->
                        if (index > 0) HorizontalDivider(color = InfoBorder)
                        SharedMusicRow(song)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChatAvatar(avatar: String?, size: Dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(InfoAction)
            .border(1.dp, InfoBorder.copy(alpha = 0.6f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (avatar == null) {
            AssetSvgIcon("discover/friends.svg", 24.dp)
        } else {
            AsyncImage(
                model = "file:///android_asset/$avatar", contentDescription = null,
                contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize()
            )
        }
    }
}

@Composable
private fun InfoActionButton(label: String, icon: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier.heightIn(min = 48.dp).clip(shape).background(InfoAction)
            .border(1.dp, InfoBorder.copy(alpha = 0.6f), shape)
            .clickable(enabled = onClick != null, role = Role.Button) { onClick?.invoke() }
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AssetSvgIcon(icon, 20.dp)
        Text(label, color = InfoForeground, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SharedMusicRow(song: Song) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = song.coverUrl.ifBlank { "file:///android_asset/social/chat-cover.png" },
            contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(8.dp))
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(song.title, color = InfoForeground, fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artistName, color = InfoMuted, fontSize = 14.sp, lineHeight = 20.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val playLabel = stringResource(R.string.friends_chat_play_track, song.title)
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(InfoAction)
                .border(1.dp, InfoBorder.copy(alpha = 0.6f), CircleShape)
                .clickable(enabled = false, role = Role.Button) {}
                .semantics { contentDescription = playLabel },
            contentAlignment = Alignment.Center
        ) {
            AssetSvgIcon("social/chat-play.svg", 22.dp)
        }
    }
}
