package ntu.ntth.grandsoniq.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.auth.OfflinePlaybackAccess
import ntu.ntth.grandsoniq.core.auth.OfflinePlaybackResult
import ntu.ntth.grandsoniq.core.model.Song

enum class SongPlaybackAvailability {
    AVAILABLE,
    PERMISSION_LOCKED,
    NEEDS_NETWORK
}

data class SongPlaybackEnvironment(
    val isOnline: Boolean = true,
    val downloadedSongIds: Set<String> = emptySet(),
    val offlinePlaybackAccess: OfflinePlaybackAccess? = null
)

data class SongPlaybackActions(
    val onPermissionLocked: () -> Unit = {},
    val onNeedsNetwork: () -> Unit = {}
)

val LocalSongPlaybackEnvironment = staticCompositionLocalOf { SongPlaybackEnvironment() }
val LocalSongPlaybackActions = staticCompositionLocalOf { SongPlaybackActions() }

fun resolveSongPlaybackAvailability(
    isOnline: Boolean,
    isDownloaded: Boolean,
    offlineResult: OfflinePlaybackResult?
): SongPlaybackAvailability = when {
    isOnline -> SongPlaybackAvailability.AVAILABLE
    !isDownloaded -> SongPlaybackAvailability.NEEDS_NETWORK
    offlineResult != OfflinePlaybackResult.Allowed -> SongPlaybackAvailability.PERMISSION_LOCKED
    else -> SongPlaybackAvailability.AVAILABLE
}

fun dispatchSongPlaybackAction(
    availability: SongPlaybackAvailability,
    actions: SongPlaybackActions,
    onPlay: () -> Unit
) {
    when (availability) {
        SongPlaybackAvailability.AVAILABLE -> onPlay()
        SongPlaybackAvailability.PERMISSION_LOCKED -> actions.onPermissionLocked()
        SongPlaybackAvailability.NEEDS_NETWORK -> actions.onNeedsNetwork()
    }
}

@Composable
fun songPlaybackAvailability(song: Song): SongPlaybackAvailability {
    val environment = LocalSongPlaybackEnvironment.current
    return resolveSongPlaybackAvailability(
        isOnline = environment.isOnline,
        isDownloaded = song.id in environment.downloadedSongIds,
        offlineResult = environment.offlinePlaybackAccess?.result
    )
}

@Composable
fun songPlaybackAvailability(song: Song, isDownloaded: Boolean): SongPlaybackAvailability {
    val environment = LocalSongPlaybackEnvironment.current
    return resolveSongPlaybackAvailability(
        isOnline = environment.isOnline,
        isDownloaded = isDownloaded || song.id in environment.downloadedSongIds,
        offlineResult = environment.offlinePlaybackAccess?.result
    )
}

@Composable
fun songPlaybackAvailability(songId: String, isDownloaded: Boolean): SongPlaybackAvailability {
    val environment = LocalSongPlaybackEnvironment.current
    return resolveSongPlaybackAvailability(
        isOnline = environment.isOnline,
        isDownloaded = isDownloaded || songId in environment.downloadedSongIds,
        offlineResult = environment.offlinePlaybackAccess?.result
    )
}

@Composable
fun songPlaybackAvailabilityClick(
    song: Song,
    isDownloaded: Boolean = false,
    onPlay: () -> Unit
): () -> Unit {
    val availability = songPlaybackAvailability(song, isDownloaded)
    val actions = LocalSongPlaybackActions.current
    return { dispatchSongPlaybackAction(availability, actions, onPlay) }
}

@Composable
fun SongPlaybackStatusIcon(
    availability: SongPlaybackAvailability,
    modifier: Modifier = Modifier,
    tint: Color = GrandSoniqTextMuted
) {
    when (availability) {
        SongPlaybackAvailability.AVAILABLE -> Unit
        SongPlaybackAvailability.PERMISSION_LOCKED -> Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = stringResource(R.string.song_availability_premium_locked),
            tint = tint,
            modifier = modifier.size(18.dp)
        )
        SongPlaybackAvailability.NEEDS_NETWORK -> Icon(
            imageVector = Icons.Outlined.CloudOff,
            contentDescription = stringResource(R.string.song_availability_needs_network),
            tint = tint,
            modifier = modifier.size(18.dp)
        )
    }
}
