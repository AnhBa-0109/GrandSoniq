package ntu.ntth.grandsoniq.feature.player.ui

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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.common.DateTimeUtils
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.Publisher
import ntu.ntth.grandsoniq.core.model.PublisherStatus
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqElevated
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * BottomSheet hiển thị danh sách nghệ sĩ biểu diễn của bài hát (`song_artists` -> `artists`),
 * hỗ trợ Follow/Following và điều hướng tới [ArtistDetailScreen].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongArtistsBottomSheet(
    song: Song,
    artists: List<Artist>,
    isLoading: Boolean,
    followingArtistIds: Set<String>,
    onSelectArtist: (String) -> Unit,
    onToggleFollow: (Artist) -> Unit,
    onDismiss: () -> Unit,
    publisher: Publisher? = song.publisher,
    showPublisher: Boolean = false
) {
    var selectedPublisherForInfo by remember(song.id, publisher?.id) {
        mutableStateOf<Publisher?>(null)
    }
    val validPublisher = publisher?.takeIf { it.name.isNotBlank() || it.id.isNotBlank() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = GrandSoniqPanel,
        contentColor = GrandSoniqTextPrimary
    ) {
        SongArtistsBottomSheetContent(
            song = song,
            artists = artists,
            isLoading = isLoading,
            followingArtistIds = followingArtistIds,
            validPublisher = validPublisher,
            showPublisher = showPublisher,
            onSelectArtist = onSelectArtist,
            onToggleFollow = onToggleFollow,
            onSelectPublisher = { selectedPublisherForInfo = it }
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
    validPublisher: Publisher? = null,
    showPublisher: Boolean = false,
    onSelectArtist: (String) -> Unit = {},
    onToggleFollow: (Artist) -> Unit = {},
    onSelectPublisher: (Publisher) -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp)
            .testTag("song_artists_sheet")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            GrandSoniqArtwork(
                url = song.coverUrl,
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(8.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title.ifBlank { stringResource(R.string.song_artists_fallback_title) },
                    color = GrandSoniqTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showPublisher) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.song_artists_sheet_title),
                        color = GrandSoniqTextMuted,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (isLoading) {
            LinearProgressIndicator(
                color = GrandSoniqAccent,
                trackColor = GrandSoniqElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            )
        } else {
            HorizontalDivider(color = GrandSoniqDivider)
        }

        LazyColumn(
            contentPadding = PaddingValues(vertical = 8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = if (showPublisher) 460.dp else 380.dp)
        ) {
            if (showPublisher) {
                item(key = "artists_header") {
                    SongCreditsSectionHeader(
                        title = stringResource(R.string.song_credits_artists_section),
                        count = artists.size.takeIf { it > 0 }
                    )
                }
            }

            if (artists.isEmpty()) {
                if (!isLoading) {
                    item(key = "artists_empty") {
                        Text(
                            text = stringResource(R.string.song_artists_empty),
                            color = GrandSoniqTextMuted,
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
                    SongArtistSheetRow(
                        artist = artist,
                        canNavigate = canNavigate,
                        isFollowing = isFollowing,
                        onClick = {
                            if (canNavigate) {
                                onSelectArtist(artist.id)
                            }
                        },
                        onToggleFollow = { onToggleFollow(artist) }
                    )
                }
            }

            if (showPublisher) {
                item(key = "credits_divider") {
                    HorizontalDivider(
                        color = GrandSoniqDivider,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                    )
                }

                item(key = "publisher_header") {
                    SongCreditsSectionHeader(
                        title = stringResource(R.string.song_credits_publisher_section)
                    )
                }

                if (validPublisher != null) {
                    item(key = "publisher_row") {
                        SongPublisherSheetRow(
                            publisher = validPublisher,
                            onClick = { onSelectPublisher(validPublisher) }
                        )
                    }
                } else if (!isLoading) {
                    item(key = "publisher_empty") {
                        Text(
                            text = stringResource(R.string.song_credits_publisher_empty),
                            color = GrandSoniqTextMuted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SongCreditsSectionHeader(
    title: String,
    count: Int? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
    ) {
        Text(
            text = title,
            color = GrandSoniqAccent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        if (count != null) {
            Text(
                text = "($count)",
                color = GrandSoniqTextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun SongArtistSheetRow(
    artist: Artist,
    canNavigate: Boolean,
    isFollowing: Boolean,
    onClick: () -> Unit,
    onToggleFollow: () -> Unit
) {
    val context = LocalContext.current
    val displayName = artist.name.ifBlank { stringResource(R.string.common_artist) }
    val subtitle = when {
        canNavigate && artist.followerCount > 0L -> stringResource(
            R.string.artist_followers_count,
            DateTimeUtils.formatFollowerCount(context, artist.followerCount)
        )
        else -> ""
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (canNavigate) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .testTag("song_artist_row_${artist.id.ifBlank { displayName }}")
    ) {
        GrandSoniqArtwork(
            url = artist.avatarUrl,
            modifier = Modifier.size(48.dp),
            shape = CircleShape,
            fallbackIcon = GrandSoniqIcons.Person,
            iconSizeFraction = 0.5f
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = displayName,
                    color = GrandSoniqTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (artist.isVerified) {
                    Icon(
                        imageVector = GrandSoniqIcons.Verified,
                        contentDescription = stringResource(R.string.album_verified_artist_desc),
                        tint = GrandSoniqAccent,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = GrandSoniqTextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (canNavigate) {
            Spacer(modifier = Modifier.width(10.dp))
            OutlinedButton(
                onClick = onToggleFollow,
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isFollowing) GrandSoniqAccent else GrandSoniqDivider
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (isFollowing) GrandSoniqElevated else Color.Transparent,
                    contentColor = if (isFollowing) GrandSoniqAccent else GrandSoniqTextPrimary
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Icon(
                    imageVector = if (isFollowing) GrandSoniqIcons.Check else GrandSoniqIcons.PersonAdd,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(
                        if (isFollowing) R.string.now_playing_following else R.string.now_playing_follow
                    ),
                    fontSize = 12.sp,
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
    onClick: () -> Unit
) {
    val displayName = publisher.name.ifBlank { publisher.id }
    val isSuspended = publisher.status == PublisherStatus.SUSPENDED
    val subtitle = if (isSuspended) {
        stringResource(R.string.song_credits_publisher_suspended)
    } else {
        stringResource(R.string.song_credits_publisher_tap_info)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(GrandSoniqElevated)
            .border(1.dp, GrandSoniqDivider, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("song_publisher_row_${publisher.id.ifBlank { displayName }}")
    ) {
        GrandSoniqArtwork(
            url = publisher.logoUrl,
            modifier = Modifier
                .size(46.dp)
                .border(1.dp, GrandSoniqDivider, RoundedCornerShape(10.dp)),
            shape = RoundedCornerShape(10.dp),
            fallbackIcon = GrandSoniqIcons.Album,
            iconSizeFraction = 0.52f
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = displayName,
                    color = GrandSoniqTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (publisher.isVerified) {
                    Icon(
                        imageVector = GrandSoniqIcons.Verified,
                        contentDescription = stringResource(R.string.album_verified_publisher_desc),
                        tint = GrandSoniqAccent,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = if (isSuspended) GrandSoniqError else GrandSoniqTextMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = GrandSoniqIcons.ChevronRight,
            contentDescription = null,
            tint = GrandSoniqTextMuted,
            modifier = Modifier.size(18.dp)
        )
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
                    GrandSoniqArtwork(
                        url = publisher.logoUrl,
                        modifier = Modifier
                            .size(54.dp)
                            .border(1.dp, GrandSoniqDivider, RoundedCornerShape(12.dp)),
                        shape = RoundedCornerShape(12.dp),
                        fallbackIcon = GrandSoniqIcons.Album,
                        iconSizeFraction = 0.52f
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = displayName,
                                color = GrandSoniqTextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (publisher.isVerified) {
                                Icon(
                                    imageVector = GrandSoniqIcons.Verified,
                                    contentDescription = stringResource(R.string.album_verified_publisher_desc),
                                    tint = GrandSoniqAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.song_credits_publisher_role),
                            color = GrandSoniqTextMuted,
                            fontSize = 12.sp
                        )
                    }
                }

                HorizontalDivider(color = GrandSoniqDivider)

                PublisherDetailRow(
                    label = stringResource(R.string.song_credits_publisher_verified_label),
                    value = stringResource(
                        if (publisher.isVerified) R.string.song_credits_publisher_verified_yes
                        else R.string.song_credits_publisher_verified_no
                    ),
                    valueColor = if (publisher.isVerified) GrandSoniqAccent else GrandSoniqTextPrimary
                )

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
                color = GrandSoniqPanel,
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
