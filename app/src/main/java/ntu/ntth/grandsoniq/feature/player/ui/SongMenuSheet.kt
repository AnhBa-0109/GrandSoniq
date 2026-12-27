package ntu.ntth.grandsoniq.feature.player.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.audio.availableAudioQualities
import ntu.ntth.grandsoniq.core.common.DateTimeUtils
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.SongArtistCredit
import ntu.ntth.grandsoniq.core.model.SongArtistRole
import ntu.ntth.grandsoniq.core.ui.GrandSoniqArtwork
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons
import ntu.ntth.grandsoniq.feature.auth.ui.InWindowBottomSheet
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary

internal val LocalSongSheetOverlay = staticCompositionLocalOf<SongSheetOverlay?> { null }

internal class SongSheetOverlay(val hazeState: HazeState) {
    val sheets = mutableStateListOf<@Composable () -> Unit>()

    @Composable
    fun Content() {
        val sheet = sheets.lastOrNull() ?: return
        key(sheet) { sheet() }
    }
}

internal val SongSheetMuted = Color(0xFFC9C7D3)
internal val SongSheetDivider = Color.White.copy(alpha = 0.10f)
private val SheetGlass = Color(0xFF201D2E)
internal val SongSheetFallback = SheetGlass.copy(alpha = 0.92f)
private val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
private val SheetBlur = HazeStyle(
    backgroundColor = SheetGlass,
    tint = HazeTint(SheetGlass.copy(alpha = 0.58f)),
    blurRadius = 32.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(SongSheetFallback)
)
private val SheetSaturation = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.6f) })

@Composable
internal fun SongGlassSheet(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val overlay = LocalSongSheetOverlay.current
    if (overlay == null) {
        SongGlassSheetContent(title, onDismiss, hazeState = null, content = content)
    } else {
        val sheetContent by rememberUpdatedState<@Composable () -> Unit> {
            SongGlassSheetContent(title, onDismiss, overlay.hazeState, content)
        }
        DisposableEffect(overlay) {
            val sheet: @Composable () -> Unit = { sheetContent() }
            overlay.sheets.add(sheet)
            onDispose { overlay.sheets.remove(sheet) }
        }
    }
}

@OptIn(ExperimentalHazeApi::class)
@Composable
private fun SongGlassSheetContent(
    title: String,
    onDismiss: () -> Unit,
    hazeState: HazeState?,
    content: @Composable () -> Unit
) {
    InWindowBottomSheet(
        onDismiss = onDismiss,
        shape = SheetShape,
        scrim = Color(0xFF08070C).copy(alpha = 0.40f)
    ) { dismissModifier ->
        Box(
            Modifier.fillMaxWidth()
                .layout { measurable, constraints ->
                    val child = measurable.measure(
                        constraints.copy(maxHeight = (constraints.maxHeight * 0.8f).toInt())
                    )
                    layout(child.width, child.height) { child.place(0, 0) }
                }
                .semantics { paneTitle = title }
                .then(dismissModifier)
        ) {
            if (hazeState != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                LocalView.current.isHardwareAccelerated
            ) {
                Box(
                    Modifier.matchParentSize()
                        .graphicsLayer { colorFilter = SheetSaturation }
                        .hazeEffect(hazeState, SheetBlur) {
                            inputScale = HazeInputScale.Fixed(0.5f)
                            forceInvalidateOnPreDraw = Build.VERSION.SDK_INT == Build.VERSION_CODES.S
                        }
                )
            } else {
                Box(Modifier.matchParentSize().background(SongSheetFallback))
            }
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 10.dp, bottom = 16.dp)) {
                Box(
                    Modifier.align(Alignment.CenterHorizontally).size(40.dp, 4.dp)
                        .background(Color.White.copy(alpha = 0.40f), RoundedCornerShape(2.dp))
                )
                content()
            }
            Box(Modifier.matchParentSize().drawBehind {
                clipRect(bottom = 28.dp.toPx()) {
                    drawRoundRect(
                        Color.White.copy(alpha = 0.16f),
                        cornerRadius = CornerRadius(28.dp.toPx()),
                        style = Stroke(2.dp.toPx())
                    )
                }
            })
        }
    }
}

@Composable
internal fun SongSheetHeader(song: Song, subtitle: String) {
    SongSheetHeader(
        coverUrl = song.coverUrl,
        title = song.title.ifBlank { stringResource(R.string.song_artists_fallback_title) },
        subtitle = subtitle,
        fallbackIcon = GrandSoniqIcons.MusicNote
    )
}

@Composable
internal fun SongSheetHeader(
    coverUrl: String,
    title: String,
    subtitle: String,
    fallbackIcon: ImageVector
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GrandSoniqArtwork(
            url = coverUrl, modifier = Modifier.size(56.dp),
            shape = RoundedCornerShape(12.dp), fallbackIcon = fallbackIcon
        )
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(subtitle, color = SongSheetMuted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    HorizontalDivider(color = SongSheetDivider)
}

@Composable
internal fun Modifier.songSheetClick(onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    return background(if (pressed) Color.White.copy(alpha = 0.14f) else Color.Transparent)
        .clickable(interactionSource = interaction, indication = ripple(), onClick = onClick)
}

internal data class SongMenuRequest(
    val song: Song,
    val onPlay: (() -> Unit)? = null,
    val onToggleFavorite: (() -> Unit)? = null,
    val onToggleDownload: (() -> Unit)? = null,
    val onRemoveFromPlaylist: (() -> Unit)? = null
)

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
    onDownloadClick: (() -> Unit)? = null,
    onPlay: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null
) {
    SongGlassSheet(song.title, onDismiss) {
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
            onDownloadClick = onDownloadClick,
            onPlay = onPlay,
            onRemoveFromPlaylist = onRemoveFromPlaylist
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
    onDownloadClick: (() -> Unit)? = null,
    onPlay: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null
) {
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        SongSheetHeader(song, song.artistName.ifBlank { stringResource(R.string.common_artist) })
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SongQuickAction(
                icon = if (isFavorite) GrandSoniqIcons.FavoriteFilled else GrandSoniqIcons.FavoriteOutline,
                shortLabel = stringResource(R.string.player_action_favorite),
                label = stringResource(if (isFavorite) R.string.song_action_unfavorite else R.string.song_action_favorite),
                onClick = onToggleFavorite
            )
            SongQuickAction(
                icon = GrandSoniqIcons.PlaylistAdd,
                shortLabel = stringResource(R.string.profile_playlists_title),
                label = stringResource(R.string.song_menu_add_to_playlist),
                onClick = onAddToPlaylist
            )
            SongQuickAction(
                icon = GrandSoniqIcons.PlaylistPlay,
                shortLabel = stringResource(R.string.song_quick_next),
                label = stringResource(R.string.song_menu_play_next),
                onClick = onPlayNext
            )
            SongQuickAction(
                icon = GrandSoniqIcons.QueueMusic,
                shortLabel = stringResource(R.string.song_quick_queue),
                label = stringResource(R.string.song_menu_add_to_queue),
                onClick = onAddToQueue
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 24.dp).padding(top = 16.dp, bottom = 4.dp),
            color = SongSheetDivider
        )
        if (onPlay != null) {
            SongMenuActionItem(
                icon = GrandSoniqIcons.Play,
                label = stringResource(R.string.song_action_play),
                onClick = onPlay
            )
        }
        if (onDownloadClick != null) {
            SongMenuActionItem(
                icon = if (isDownloaded) GrandSoniqIcons.DownloadDone else GrandSoniqIcons.Download,
                label = when {
                    isDownloading -> stringResource(R.string.song_menu_downloading)
                    isDownloaded -> stringResource(R.string.song_menu_downloaded_remove)
                    else -> stringResource(R.string.song_menu_offline_label)
                },
                tint = if (isDownloaded || isDownloading) GrandSoniqAccent else Color.White,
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
                chevron = true,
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
        if (onRemoveFromPlaylist != null) {
            SongMenuActionItem(
                icon = GrandSoniqIcons.Delete,
                label = stringResource(R.string.playlist_remove_from_playlist),
                tint = GrandSoniqError,
                onClick = onRemoveFromPlaylist
            )
        }
    }
}

@Composable
private fun RowScope.SongQuickAction(
    icon: ImageVector,
    shortLabel: String,
    label: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.weight(1f).height(84.dp).clip(shape)
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, SongSheetDivider, shape)
            .songSheetClick(onClick)
            .semantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
    ) {
        Icon(icon, null, Modifier.size(24.dp), tint = GrandSoniqAccent)
        Box(
            modifier = Modifier.heightIn(min = 30.dp).padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = shortLabel,
                modifier = Modifier.clearAndSetSemantics {},
                color = Color.White,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun SongMenuActionItem(
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    chevron: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .then(
                if (enabled) Modifier.songSheetClick(onClick)
                else Modifier.alpha(0.38f).clickable(enabled = false, onClick = onClick)
            )
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(24.dp), tint = tint)
        Spacer(Modifier.width(18.dp))
        Text(label, Modifier.weight(1f), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        if (chevron) {
            Icon(GrandSoniqIcons.ChevronRight, null, Modifier.size(20.dp), tint = SongSheetMuted)
        }
    }
}

@Composable
internal fun PlaylistPickerSheet(
    title: String,
    playlists: List<Playlist>,
    isLoading: Boolean,
    onSelectPlaylist: (Playlist) -> Unit,
    onDismiss: () -> Unit,
    songId: String? = null,
    error: String? = null,
    onRetry: (() -> Unit)? = null
) {
    SongGlassSheet(title, onDismiss) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
        )
        HorizontalDivider(color = SongSheetDivider)
        when {
            isLoading -> {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = GrandSoniqAccent)
                }
            }
            else -> {
                LazyColumn {
                    if (error != null) {
                        item {
                            Text(error, color = SongSheetMuted, modifier = Modifier.padding(20.dp))
                            if (playlists.isEmpty() && onRetry != null) {
                                TextButton(onClick = onRetry, modifier = Modifier.padding(horizontal = 12.dp)) {
                                    Text(stringResource(R.string.common_retry))
                                }
                            }
                        }
                    }
                    if (playlists.isEmpty() && error == null) {
                        item {
                            Text(
                                stringResource(R.string.song_menu_no_editable_playlists),
                                color = SongSheetMuted,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                    items(playlists, key = { it.id }) { playlist ->
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
                                .songSheetClick { onSelectPlaylist(playlist) }
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            GrandSoniqArtwork(
                                url = playlist.coverUrl,
                                modifier = Modifier.size(44.dp),
                                shape = RoundedCornerShape(10.dp),
                                fallbackIcon = GrandSoniqIcons.QueueMusic
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = playlist.name,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.home_album_tracks_count, playlist.songIds.size),
                                    color = SongSheetMuted,
                                    fontSize = 12.sp
                                )
                            }
                            if (songId != null && songId in playlist.songIds) {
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
    resolvedArtists: List<Artist> = emptyList(),
    resolvedCredits: List<SongArtistCredit> = emptyList(),
    onDismiss: () -> Unit
) {
    val resources = LocalResources.current
    val availableQualities = song.availableAudioQualities().joinToString(" · ") { resources.getString(it.labelRes) }
    val creditsById = remember(song.id, song.artistCredits, resolvedCredits) {
        resolvedCredits.ifEmpty { song.resolvedArtistCredits() }.associateBy { it.artistId.trim() }
    }
    val performingNames = remember(song, resolvedArtists, creditsById) {
        val performing = resolvedArtists.filter { artist ->
            val role = artist.id.trim().takeIf { it.isNotBlank() }?.let { creditsById[it]?.role }
            role == null || role.isPerforming
        }
        performing.mapNotNull { it.name.trim().takeIf(String::isNotBlank) }
            .ifEmpty { resolvedArtists.mapNotNull { it.name.trim().takeIf(String::isNotBlank) } }
            .ifEmpty { song.resolvedArtistNames() }
            .distinct()
            .joinToString(", ")
            .ifBlank { song.artistName }
    }
    val composerNames = remember(resolvedArtists, creditsById) {
        resolvedArtists
            .filter { creditsById[it.id.trim()]?.role == SongArtistRole.COMPOSER }
            .mapNotNull { it.name.trim().takeIf(String::isNotBlank) }
            .distinct()
            .joinToString(", ")
    }
    val producerNames = remember(resolvedArtists, creditsById) {
        resolvedArtists
            .filter { creditsById[it.id.trim()]?.role == SongArtistRole.PRODUCER }
            .mapNotNull { it.name.trim().takeIf(String::isNotBlank) }
            .distinct()
            .joinToString(", ")
    }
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
                InfoRow(stringResource(R.string.song_info_artist), performingNames.ifBlank { stringResource(R.string.song_info_updating) })
                if (composerNames.isNotBlank()) InfoRow(stringResource(SongArtistRole.COMPOSER.displayNameRes), composerNames)
                if (producerNames.isNotBlank()) InfoRow(stringResource(SongArtistRole.PRODUCER.displayNameRes), producerNames)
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
            textAlign = TextAlign.End,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
