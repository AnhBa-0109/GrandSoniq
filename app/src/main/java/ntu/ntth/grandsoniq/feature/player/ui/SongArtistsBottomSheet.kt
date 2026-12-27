package ntu.ntth.grandsoniq.feature.player.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.Publisher
import ntu.ntth.grandsoniq.core.model.PublisherStatus
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.SongArtistCredit
import ntu.ntth.grandsoniq.core.model.SongArtistRole
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme

/**
 * BottomSheet hiển thị danh sách nghệ sĩ biểu diễn của bài hát (`song_artists` -> `artists`),
 * hỗ trợ Follow/Following và điều hướng tới [ArtistDetailScreen].
 */
@Composable
fun SongArtistsBottomSheet(
    song: Song,
    artists: List<Artist>,
    isLoading: Boolean,
    followingArtistIds: Set<String>,
    onSelectArtist: (String) -> Unit,
    onToggleFollow: ((Artist) -> Unit)?,
    onDismiss: () -> Unit,
    publisher: Publisher? = song.publisher,
    showPublisher: Boolean = publisher != null,
    followingPublisherIds: Set<String> = emptySet(),
    onSelectPublisherProfile: ((String) -> Unit)? = null,
    onToggleFollowPublisher: ((Publisher) -> Unit)? = null,
    ownArtistIds: Set<String> = emptySet(),
    ownPublisherIds: Set<String> = emptySet(),
    artistCredits: List<SongArtistCredit> = emptyList()
) {
    var selectedPublisherForInfo by remember(song.id, publisher?.id) {
        mutableStateOf<Publisher?>(null)
    }
    val validPublisher = publisher?.takeIf { it.name.isNotBlank() || it.id.isNotBlank() }

    SongGlassSheet(song.title, onDismiss) {
        SongArtistsBottomSheetContent(
            song = song,
            artists = artists,
            isLoading = isLoading,
            followingArtistIds = followingArtistIds,
            followingPublisherIds = followingPublisherIds,
            validPublisher = validPublisher,
            showPublisher = showPublisher,
            onSelectArtist = onSelectArtist,
            onToggleFollow = onToggleFollow,
            onSelectPublisher = { pub ->
                if (pub.id.isNotBlank() && onSelectPublisherProfile != null) {
                    onSelectPublisherProfile(pub.id)
                } else {
                    selectedPublisherForInfo = pub
                }
            },
            onToggleFollowPublisher = onToggleFollowPublisher,
            ownArtistIds = ownArtistIds,
            ownPublisherIds = ownPublisherIds,
            artistCredits = artistCredits
        )
    }

    selectedPublisherForInfo?.let { pub ->
        PublisherInfoDialog(
            publisher = pub,
            onDismiss = { selectedPublisherForInfo = null }
        )
    }
}

@Composable
internal fun SongArtistsBottomSheetContent(
    song: Song,
    artists: List<Artist>,
    isLoading: Boolean,
    followingArtistIds: Set<String>,
    followingPublisherIds: Set<String> = emptySet(),
    validPublisher: Publisher? = null,
    showPublisher: Boolean = validPublisher != null,
    onSelectArtist: (String) -> Unit = {},
    onToggleFollow: ((Artist) -> Unit)? = null,
    onSelectPublisher: (Publisher) -> Unit = {},
    onToggleFollowPublisher: ((Publisher) -> Unit)? = null,
    ownArtistIds: Set<String> = emptySet(),
    ownPublisherIds: Set<String> = emptySet(),
    artistCredits: List<SongArtistCredit> = emptyList()
) {
    Column(Modifier.fillMaxWidth().testTag("song_artists_sheet")) {
        SongSheetHeader(song, stringResource(R.string.song_artists_sheet_title))
        if (isLoading) {
            LinearProgressIndicator(
                color = GrandSoniqAccent, trackColor = SongSheetDivider,
                modifier = Modifier.fillMaxWidth().height(2.dp)
            )
        }
        val creditsByArtistId = remember(song.id, song.artistCredits, artistCredits) {
            artistCredits.ifEmpty { song.resolvedArtistCredits() }.associateBy { it.artistId.trim() }
        }
        LazyColumn(
            contentPadding = PaddingValues(top = 8.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp)
        ) {
            if (artists.isEmpty()) {
                if (!isLoading) {
                    item(key = "artists_empty") {
                        Text(
                            text = stringResource(R.string.song_artists_empty),
                            color = SongSheetMuted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = artists,
                    key = { index, artist -> "artist_${artist.id}_${artist.name}_$index" }
                ) { _, artist ->
                    val canNavigate = artist.id.isNotBlank()
                    val isFollowing = canNavigate && artist.id in followingArtistIds
                    val artistRole = artist.id.trim().takeIf { it.isNotBlank() }?.let { creditsByArtistId[it]?.role }
                    SongArtistSheetRow(
                        artist = artist,
                        role = artistRole,
                        canNavigate = canNavigate,
                        canFollow = canNavigate && artist.id.trim() !in ownArtistIds && onToggleFollow != null,
                        isFollowing = isFollowing,
                        onClick = {
                            if (canNavigate) {
                                onSelectArtist(artist.id)
                            }
                        },
                        onToggleFollow = { onToggleFollow?.invoke(artist) }
                    )
                }
            }

            if (showPublisher && validPublisher != null) {
                item(key = "publisher_header") {
                    Text(
                        text = stringResource(R.string.song_credits_publisher_section).uppercase(),
                        color = SongSheetMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = 0.04.em,
                        modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 8.dp)
                    )
                }
                item(key = "publisher_row") {
                    SongPublisherSheetRow(
                        publisher = validPublisher,
                        canFollow = validPublisher.id.isNotBlank() &&
                            validPublisher.id.trim() !in ownPublisherIds &&
                            onToggleFollowPublisher != null,
                        isFollowing = validPublisher.id in followingPublisherIds,
                        onClick = { onSelectPublisher(validPublisher) },
                        onToggleFollow = { onToggleFollowPublisher?.invoke(validPublisher) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SongArtistSheetRow(
    artist: Artist,
    role: SongArtistRole? = null,
    canNavigate: Boolean,
    canFollow: Boolean = canNavigate,
    isFollowing: Boolean,
    onClick: () -> Unit,
    onToggleFollow: () -> Unit
) {
    val displayName = artist.name.ifBlank { stringResource(R.string.common_artist) }
    val roleLabelRes = when (role) {
        SongArtistRole.MAIN -> R.string.gov_artist_role_primary
        SongArtistRole.FEATURED -> R.string.gov_artist_role_featured
        SongArtistRole.COMPOSER -> R.string.gov_artist_role_composer
        SongArtistRole.PRODUCER -> R.string.gov_artist_role_producer
        null -> null
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (canNavigate) {
                    Modifier.songSheetClick(onClick)
                } else {
                    Modifier
                }
            )
            .heightIn(min = 72.dp)
            .padding(horizontal = 20.dp)
            .testTag("song_artist_row_${artist.id.ifBlank { displayName }}")
    ) {
        ntu.ntth.grandsoniq.core.ui.ArtistInitialAvatar(
            name = displayName,
            avatarUrl = artist.avatarUrl,
            size = 56.dp
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = displayName,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (artist.isVerified) {
                    Icon(
                        imageVector = GrandSoniqIcons.Verified,
                        contentDescription = stringResource(R.string.album_verified_artist_desc),
                        tint = GrandSoniqAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (roleLabelRes != null) {
                Text(
                    text = stringResource(roleLabelRes),
                    color = if (role == SongArtistRole.MAIN) GrandSoniqAccent else SongSheetMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (canFollow) {
            Spacer(modifier = Modifier.width(10.dp))
            OutlinedButton(
                onClick = onToggleFollow,
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isFollowing) GrandSoniqAccent.copy(alpha = 0.50f) else Color.White.copy(alpha = 0.28f)
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (isFollowing) GrandSoniqAccent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f),
                    contentColor = if (isFollowing) GrandSoniqAccent else Color.White
                ),
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier.heightIn(min = 48.dp).padding(vertical = 2.dp).height(44.dp)
            ) {
                Icon(
                    imageVector = if (isFollowing) GrandSoniqIcons.Check else GrandSoniqIcons.PersonAdd,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(
                        if (isFollowing) R.string.now_playing_following else R.string.now_playing_follow
                    ),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun SongPublisherSheetRow(
    publisher: Publisher,
    canFollow: Boolean = false,
    isFollowing: Boolean = false,
    onClick: () -> Unit,
    onToggleFollow: () -> Unit = {}
) {
    val displayName = publisher.name.ifBlank { publisher.id }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .songSheetClick(onClick).padding(horizontal = 20.dp)
            .testTag("song_publisher_row_${publisher.id.ifBlank { displayName }}")
    ) {
        ntu.ntth.grandsoniq.core.ui.PublisherAvatar(
            name = displayName,
            logoUrl = publisher.logoUrl,
            size = 40.dp
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                displayName, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.song_credits_publisher_role),
                color = SongSheetMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (canFollow) {
            Spacer(modifier = Modifier.width(10.dp))
            OutlinedButton(
                onClick = onToggleFollow,
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isFollowing) GrandSoniqAccent.copy(alpha = 0.50f) else Color.White.copy(alpha = 0.28f)
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (isFollowing) GrandSoniqAccent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f),
                    contentColor = if (isFollowing) GrandSoniqAccent else Color.White
                ),
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier.heightIn(min = 48.dp).padding(vertical = 2.dp).height(44.dp)
            ) {
                Icon(
                    imageVector = if (isFollowing) GrandSoniqIcons.Check else GrandSoniqIcons.PersonAdd,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(
                        if (isFollowing) R.string.now_playing_following else R.string.now_playing_follow
                    ),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun PublisherInfoDialog(
    publisher: Publisher,
    onDismiss: () -> Unit
) {
    val displayName = publisher.name.ifBlank { publisher.id }
    val isActive = publisher.status == PublisherStatus.ACTIVE
    val formattedCreatedDate = remember(publisher.createdAt) {
        if (publisher.createdAt > 0L) {
            SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(publisher.createdAt))
        } else {
            ""
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GrandSoniqPanel,
        titleContentColor = GrandSoniqTextPrimary,
        textContentColor = GrandSoniqTextMuted,
        title = {
            Text(
                text = stringResource(R.string.song_credits_publisher_dialog_title),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ntu.ntth.grandsoniq.core.ui.PublisherAvatar(
                        name = displayName,
                        logoUrl = publisher.logoUrl,
                        size = 54.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            color = GrandSoniqTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.song_credits_publisher_role),
                            color = GrandSoniqTextMuted,
                            fontSize = 12.sp
                        )
                    }
                }

                HorizontalDivider(color = GrandSoniqDivider)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.song_credits_publisher_status_label),
                        color = GrandSoniqTextMuted,
                        fontSize = 13.sp
                    )
                    Surface(
                        color = (if (isActive) GrandSoniqAccent else GrandSoniqError).copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = stringResource(
                                if (isActive) R.string.song_credits_publisher_status_active
                                else R.string.song_credits_publisher_suspended
                            ),
                            color = if (isActive) GrandSoniqAccent else GrandSoniqError,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                if (formattedCreatedDate.isNotBlank()) {
                    PublisherDetailRow(
                        label = stringResource(R.string.song_credits_publisher_created_label),
                        value = formattedCreatedDate,
                        valueColor = GrandSoniqTextPrimary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.common_close),
                    color = GrandSoniqAccent,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}

@Composable
private fun PublisherDetailRow(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, color = GrandSoniqTextMuted, fontSize = 13.sp)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Preview(name = "Danh sách nghệ sĩ", showBackground = true, backgroundColor = 0xFF111514, widthDp = 390)
@Composable
private fun SongArtistsBottomSheetPreview() {
    val song = Song(
        id = "s_preview",
        title = "Đừng Làm Trái Tim Anh Đau",
        artistIds = listOf("art_1", "art_2"),
        artistNames = listOf("Sơn Tùng M-TP", "HIEUTHUHAI")
    )
    val artists = listOf(
        Artist(id = "art_1", name = "Sơn Tùng M-TP", followerCount = 2_400_000L, isVerified = true),
        Artist(id = "art_2", name = "HIEUTHUHAI", followerCount = 890_000L, isVerified = true),
        Artist(id = "art_3", name = "Onionn.", followerCount = 0L, isVerified = false)
    )
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(GrandSoniqBackground)
                .padding(top = 16.dp)
        ) {
            Surface(
                color = SongSheetFallback,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            ) {
                SongArtistsBottomSheetContent(
                    song = song,
                    artists = artists,
                    isLoading = false,
                    followingArtistIds = setOf("art_1")
                )
            }
        }
    }
}

@Preview(name = "Thông tin Publisher", showBackground = true, backgroundColor = 0xFF111514, widthDp = 390, heightDp = 360)
@Composable
private fun PublisherInfoDialogPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        PublisherInfoDialog(
            publisher = Publisher(
                id = "pub_1",
                name = "M-TP Entertainment",
                isVerified = true,
                status = PublisherStatus.ACTIVE,
                createdAt = 1_700_000_000_000L
            ),
            onDismiss = {}
        )
    }
}
