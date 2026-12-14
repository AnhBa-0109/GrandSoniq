package ntu.ntth.grandsoniq.feature.player.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.audio.availableAudioQualities
import ntu.ntth.grandsoniq.core.common.DateTimeUtils
import ntu.ntth.grandsoniq.core.model.Playlist
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongMenuSheet(
    song: Song,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onOpenLyrics: (() -> Unit)? = null,
    onOpenSleepTimer: (() -> Unit)? = null,
    onOpenArtist: (() -> Unit)? = null,
    onOpenArtistById: ((String) -> Unit)? = null,
    onOpenCredits: (() -> Unit)? = null,
    onOpenAlbum: (() -> Unit)? = null,
    onShare: () -> Unit,
    onShowSongInfo: () -> Unit,
    isDownloaded: Boolean = false,
    isDownloading: Boolean = false,
    onDownloadClick: (() -> Unit)? = null
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = GrandSoniqPanel,
        contentColor = GrandSoniqTextPrimary
    ) {
        SongMenuSheetContent(
            song = song,
            isFavorite = isFavorite,
            onToggleFavorite = onToggleFavorite,
            onAddToPlaylist = onAddToPlaylist,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onOpenLyrics = onOpenLyrics,
            onOpenSleepTimer = onOpenSleepTimer,
            onOpenArtist = onOpenArtist,
            onOpenArtistById = onOpenArtistById,
            onOpenCredits = onOpenCredits,
            onOpenAlbum = onOpenAlbum,
            onShare = onShare,
            onShowSongInfo = onShowSongInfo,
            isDownloaded = isDownloaded,
            isDownloading = isDownloading,
            onDownloadClick = onDownloadClick
        )
    }
}

@Composable
internal fun SongMenuSheetContent(
    song: Song,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onShare: () -> Unit,
    onShowSongInfo: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenLyrics: (() -> Unit)? = null,
    onOpenSleepTimer: (() -> Unit)? = null,
    onOpenArtist: (() -> Unit)? = null,
    onOpenArtistById: ((String) -> Unit)? = null,
    onOpenCredits: (() -> Unit)? = null,
    onOpenAlbum: (() -> Unit)? = null,
    isDownloaded: Boolean = false,
    isDownloading: Boolean = false,
    onDownloadClick: (() -> Unit)? = null
) {
    Column(modifier = modifier.padding(bottom = 24.dp)) {
        ListItem(
            headlineContent = {
                Text(
                    text = song.title,
                    color = GrandSoniqTextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            supportingContent = {
                Text(
                    text = song.artistName.ifBlank { stringResource(R.string.common_artist) },
                    color = if (onOpenCredits != null) GrandSoniqAccent else GrandSoniqTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (onOpenCredits != null) {
                        Modifier.clickable(onClick = onOpenCredits)
                    } else {
                        Modifier
                    }
                )
            },
            leadingContent = {
                GrandSoniqArtwork(
                    url = song.coverUrl,
                    modifier = Modifier.size(50.dp),
                    shape = RoundedCornerShape(8.dp),
                    fallbackIcon = GrandSoniqIcons.MusicNote
                )
            },
            colors = ListItemDefaults.colors(containerColor = GrandSoniqPanel)
        )

        HorizontalDivider(color = GrandSoniqDivider, modifier = Modifier.padding(vertical = 4.dp))

        SongMenuActionItem(
            icon = if (isFavorite) GrandSoniqIcons.FavoriteFilled else GrandSoniqIcons.FavoriteOutline,
            label = stringResource(if (isFavorite) R.string.song_action_unfavorite else R.string.song_action_favorite),
            tint = if (isFavorite) GrandSoniqAccent else GrandSoniqTextPrimary,
            onClick = onToggleFavorite
        )
        SongMenuActionItem(
            icon = GrandSoniqIcons.PlaylistAdd,
            label = stringResource(R.string.song_menu_add_to_playlist),
            onClick = onAddToPlaylist
        )
        SongMenuActionItem(
            icon = GrandSoniqIcons.PlaylistPlay,
            label = stringResource(R.string.song_menu_play_next),
            onClick = onPlayNext
        )
        SongMenuActionItem(
            icon = GrandSoniqIcons.QueueMusic,
            label = stringResource(R.string.song_menu_add_to_queue),
            onClick = onAddToQueue
        )
        if (onDownloadClick != null) {
            SongMenuActionItem(
                icon = if (isDownloaded) GrandSoniqIcons.DownloadDone else GrandSoniqIcons.Download,
                label = when {
                    isDownloading -> stringResource(R.string.song_menu_downloading)
                    isDownloaded -> stringResource(R.string.song_menu_downloaded_remove)
                    else -> stringResource(R.string.song_action_download_offline)
                },
                tint = if (isDownloaded || isDownloading) GrandSoniqAccent else GrandSoniqTextPrimary,
                onClick = onDownloadClick
            )
        }
        if (onOpenLyrics != null) {
            SongMenuActionItem(
                icon = GrandSoniqIcons.Lyrics,
                label = stringResource(R.string.song_menu_view_lyrics),
                onClick = onOpenLyrics
            )
        }
        if (onOpenSleepTimer != null) {
            SongMenuActionItem(
                icon = GrandSoniqIcons.SleepTimer,
                label = stringResource(R.string.song_menu_timer_quality),
                onClick = onOpenSleepTimer
            )
        }
        val artists = song.resolvedArtists()
        if (onOpenCredits != null) {
            SongMenuActionItem(
                icon = GrandSoniqIcons.Group,
                label = stringResource(R.string.song_credits_open_menu_item),
                onClick = onOpenCredits
            )
        } else if (onOpenArtistById != null && artists.isNotEmpty()) {
            artists.forEach { (artistId, artistName) ->
                SongMenuActionItem(
                    icon = GrandSoniqIcons.Person,
                    label = stringResource(R.string.album_view_artist_named, artistName),
                    onClick = { onOpenArtistById(artistId) }
                )
            }
        } else if (onOpenArtist != null && song.artistId.isNotBlank()) {
            SongMenuActionItem(
                icon = GrandSoniqIcons.Person,
                label = stringResource(R.string.album_view_artist_named, song.artistName),
                onClick = onOpenArtist
            )
        }
        if (onOpenAlbum != null && song.albumId.isNotBlank()) {
            SongMenuActionItem(
                icon = GrandSoniqIcons.Album,
                label = stringResource(R.string.artist_view_album),
                onClick = onOpenAlbum
            )
        }
        SongMenuActionItem(
            icon = GrandSoniqIcons.Share,
            label = stringResource(R.string.share_song_chooser),
            onClick = onShare
        )
        SongMenuActionItem(
            icon = GrandSoniqIcons.Info,
            label = stringResource(R.string.song_menu_song_info),
            onClick = onShowSongInfo
        )
    }
}

@Composable
private fun SongMenuActionItem(
    icon: ImageVector,
    label: String,
    tint: Color = GrandSoniqTextPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            color = GrandSoniqTextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun AddToPlaylistDialog(
    song: Song,
    playlists: List<Playlist>,
    isLoading: Boolean,
    onSelectPlaylist: (Playlist) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GrandSoniqPanel,
        titleContentColor = GrandSoniqTextPrimary,
        textContentColor = GrandSoniqTextPrimary,
        title = {
            Text(
                text = stringResource(R.string.song_menu_add_to_playlist),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = GrandSoniqAccent)
                    }
                }
                playlists.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.song_menu_no_editable_playlists),
                        color = GrandSoniqTextMuted,
                        fontSize = 14.sp
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(playlists, key = { it.id }) { playlist ->
                            val alreadyInside = song.id in playlist.songIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectPlaylist(playlist) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = playlist.name,
                                        color = GrandSoniqTextPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = stringResource(R.string.home_album_tracks_count, playlist.songIds.size),
                                        color = GrandSoniqTextMuted,
                                        fontSize = 12.sp
                                    )
                                }
                                if (alreadyInside) {
                                    Text(
                                        text = stringResource(R.string.song_menu_already_in_playlist),
                                        color = GrandSoniqAccent,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_close), color = GrandSoniqAccent, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
fun SongInfoDialog(
    song: Song,
    currentQuality: AudioQuality,
    onDismiss: () -> Unit
) {
    val resources = LocalResources.current
    val availableQualities = song.availableAudioQualities().joinToString(" · ") { resources.getString(it.labelRes) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GrandSoniqPanel,
        titleContentColor = GrandSoniqTextPrimary,
        textContentColor = GrandSoniqTextMuted,
        title = {
            Text(
                text = stringResource(R.string.song_menu_song_info),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            val publisherName = song.publisher?.name?.takeIf { it.isNotBlank() }
                ?: song.publisherId.takeIf { it.isNotBlank() }.orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoRow(stringResource(R.string.song_info_title), song.title)
                InfoRow(stringResource(R.string.song_info_artist), song.artistName.ifBlank { stringResource(R.string.song_info_updating) })
                if (publisherName.isNotBlank()) InfoRow(stringResource(R.string.song_info_publisher), publisherName)
                if (song.genre.isNotBlank()) InfoRow(stringResource(R.string.song_info_genre), song.genre)
                if (song.mood.isNotBlank()) InfoRow(stringResource(R.string.song_info_mood), song.mood)
                InfoRow(stringResource(R.string.song_info_duration), DateTimeUtils.formatTrackDuration(song.duration))
                InfoRow(stringResource(R.string.song_info_plays), song.playCount.toString())
                InfoRow(stringResource(R.string.song_info_playing_quality), stringResource(currentQuality.labelRes))
                InfoRow(stringResource(R.string.song_info_available_qualities), availableQualities)
                if (song.isPremium) InfoRow(stringResource(R.string.song_info_tier_label), stringResource(R.string.song_info_tier_premium))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_close), color = GrandSoniqAccent, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = GrandSoniqTextMuted, fontSize = 13.sp)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            color = GrandSoniqTextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
