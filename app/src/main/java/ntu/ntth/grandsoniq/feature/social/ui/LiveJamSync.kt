package ntu.ntth.grandsoniq.feature.social.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import ntu.ntth.grandsoniq.feature.player.service.PlaybackController
import ntu.ntth.grandsoniq.feature.player.viewmodel.PlayerViewModel
import ntu.ntth.grandsoniq.feature.social.viewmodel.SocialViewModel
import ntu.ntth.grandsoniq.feature.social.data.LiveJamRoom
import ntu.ntth.grandsoniq.feature.social.data.LIVE_JAM_HOST_TIMEOUT_MS

internal enum class LiveJamDockStatus {
    LISTENING, LOCALLY_PAUSED, SOLO, HOST_PAUSED, DISCONNECTED, SYNCING
}

internal fun LiveJamRoom.dockStatus(
    isHost: Boolean,
    disconnected: Boolean,
    locallyPaused: Boolean,
    solo: Boolean,
    songId: String?,
    playing: Boolean,
    buffering: Boolean
): LiveJamDockStatus = when {
    disconnected -> LiveJamDockStatus.DISCONNECTED
    !isHost && solo && (songId != trackId || !playing || buffering) -> LiveJamDockStatus.SOLO
    playRequested -> LiveJamDockStatus.SYNCING
    !isPlaying -> LiveJamDockStatus.HOST_PAUSED
    !isHost && locallyPaused -> LiveJamDockStatus.LOCALLY_PAUSED
    trackId.isNotBlank() && songId == trackId && playing && !buffering -> LiveJamDockStatus.LISTENING
    else -> LiveJamDockStatus.SYNCING
}

/** Apply room commands once, and publish actual host playback after the player responds. */
@Composable
internal fun LiveJamSync(
    viewModel: SocialViewModel,
    controller: PlaybackController,
    playerViewModel: PlayerViewModel
) {
    val room by viewModel.activeLiveJamRoom.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(viewModel, context) {
        viewModel.messages.collect {
            android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    val player by controller.snapshot.collectAsStateWithLifecycle()
    val active = room
    val isHost = active != null && active.hostId == viewModel.myUid
    val lastRoom by rememberUpdatedState(active)
    var previousRoomTrack by remember { mutableStateOf<String?>(null) }
    var previousRoomId by remember { mutableStateOf<String?>(null) }
    var previousHostId by remember { mutableStateOf<String?>(null) }
    var disconnected by remember(active?.roomId, active?.hostId) { mutableStateOf(false) }
    var localHold by remember(active?.roomId, active?.hostId) { mutableStateOf(false) }
    var handledEnd by remember(active?.roomId, active?.trackId) { mutableStateOf(false) }
    var guestWasPlaying by remember(active?.roomId, active?.trackId) { mutableStateOf(false) }
    val track = active?.trackId.orEmpty()

    LaunchedEffect(active?.roomId, active?.hostLastSeenMs) {
        disconnected = active?.isHostDisconnected() == true
        val lastSeen = active?.hostLastSeenMs ?: return@LaunchedEffect
        if (!disconnected) {
            delay((lastSeen + LIVE_JAM_HOST_TIMEOUT_MS - System.currentTimeMillis()).coerceAtLeast(0L))
            disconnected = true
        }
    }
    LaunchedEffect(disconnected, active?.roomId) {
        viewModel.liveJamHostDisconnected = disconnected
        if (!disconnected || active == null) return@LaunchedEffect
        localHold = true
        viewModel.finishLiveJamResync(false)
        if ((isHost || !viewModel.isLiveJamListeningSolo) && controller.snapshot.value.currentSong?.id == track) {
            controller.pause()
        }
        viewModel.expireLiveJam(active.roomId)
    }

    DisposableEffect(controller, isHost, active?.roomId, track) {
        controller.onLiveJamSongSelection = { id ->
            val current = lastRoom
            if (current != null && id != current.trackId) {
                if (isHost) viewModel.showLiveJamNotice("Hãy chọn bài từ hàng chờ Live Jam")
                else viewModel.listenToLiveJamSolo()
                !isHost
            } else true
        }
        controller.onLiveJamTrackEnded = { id ->
            val current = lastRoom
            if (current == null || current.trackId != id || !isHost && viewModel.isLiveJamListeningSolo) {
                false
            } else {
                if (isHost && current.queue.isNotEmpty()) {
                    handledEnd = true
                    viewModel.advanceLiveJamOnEnd(current)
                }
                true
            }
        }
        onDispose {
            controller.onLiveJamTrackEnded = null
            controller.onLiveJamSongSelection = null
        }
    }

    LaunchedEffect(active?.roomId, track, isHost, active?.playRequested, active?.isPlaying,
        disconnected, viewModel.isLiveJamListeningSolo, viewModel.isLiveJamResyncing, viewModel.liveJamResyncTick) {
        if (active == null) {
            if (controller.snapshot.value.currentSong?.id == previousRoomTrack && previousRoomTrack != null &&
                !viewModel.isLiveJamListeningSolo
            ) {
                controller.pause()
            }
            previousRoomTrack = null
            previousRoomId = null
            previousHostId = null
            controller.endLiveJamPlayback()
            return@LaunchedEffect
        }
        if (track.isBlank()) return@LaunchedEffect
        val previousTrack = previousRoomTrack
        val changedTrack = previousTrack != track
        val enteringRoom = previousRoomId != active.roomId
        val hostChanged = previousHostId != null && previousHostId != active.hostId
        previousRoomId = active.roomId
        previousHostId = active.hostId
        previousRoomTrack = track
        if (active.isHostDisconnected()) return@LaunchedEffect
        val current = controller.snapshot.value
        val shouldPlay = if (isHost) active.playRequested || active.isPlaying else active.isPlaying
        if (!shouldPlay) {
            if (viewModel.isLiveJamResyncing && !active.playRequested) {
                viewModel.finishLiveJamResync(false)
                viewModel.showLiveJamNotice("Chủ phòng đang tạm dừng")
            }
            if (isHost && (localHold || hostChanged) || !isHost && !viewModel.isLiveJamListeningSolo) {
                if (current.currentSong?.id == track || current.currentSong?.id == previousTrack && previousTrack != null) {
                    controller.pause()
                }
            }
            localHold = false
            return@LaunchedEffect
        }
        if (localHold && !active.playRequested) {
            if (viewModel.isLiveJamResyncing) {
                viewModel.finishLiveJamResync(false)
                viewModel.showLiveJamNotice("Chủ phòng đang tạm dừng")
            }
            return@LaunchedEffect
        }
        if (!isHost && viewModel.isLiveJamResyncing) {
            var loadStarted = false
            var success = false
            try {
                success = withTimeoutOrNull(15_000L) {
                    loadStarted = playerViewModel.loadLiveJamSong(track, active.title) { active.expectedPositionMs() }
                    loadStarted && controller.snapshot.first {
                        it.currentSong?.id == track && !it.isBuffering &&
                            (it.isPlaying || it.errorMessage != null || it.downloadPlaybackBlock != null)
                    }.isPlaying
                } == true
            } finally {
                if (loadStarted && !success) controller.cancelLiveJamLoad(track)
            }
            if (success) {
                val latest = lastRoom
                if (latest?.trackId == track && latest.needsResync(controller.snapshot.value.currentPositionMs)) {
                    controller.seekTo(latest.expectedPositionMs())
                }
            }
            viewModel.finishLiveJamResync(success)
            if (!success) viewModel.reportLiveJamPlaybackError()
            return@LaunchedEffect
        }
        // A host's is_playing update acknowledges the player. Only a request starts it again.
        if (isHost && !active.playRequested && !enteringRoom && !hostChanged) return@LaunchedEffect
        if (!isHost && (viewModel.isLiveJamLocallyPaused || viewModel.isLiveJamListeningSolo)) return@LaunchedEffect
        localHold = false
        if (current.currentSong?.id != track || enteringRoom || changedTrack) {
            if (changedTrack && current.currentSong != null) controller.pause()
            if (!playerViewModel.loadLiveJamSong(track, active.title) { active.expectedPositionMs() }) {
                viewModel.reportLiveJamPlaybackError()
                if (isHost) viewModel.publishLiveJamPlayback(active, false, active.positionMs)
            }
        } else if (!current.isPlaying && !current.isBuffering) {
            controller.seekTo(active.expectedPositionMs())
            controller.togglePlayPause()
        }
    }

    LaunchedEffect(active?.roomId, track, active?.playRequested, active?.isPlaying, disconnected,
        player.currentSong?.id, player.isPlaying, player.isBuffering, player.errorMessage, player.downloadPlaybackBlock, localHold) {
        if (active == null || !isHost || disconnected || handledEnd || player.isBuffering) return@LaunchedEffect
        val sameTrack = player.currentSong?.id == track
        val playing = sameTrack && player.isPlaying && !localHold
        val failed = sameTrack && (player.errorMessage != null || player.downloadPlaybackBlock != null)
        if (active.playRequested && !playing && !failed && !localHold) {
            return@LaunchedEffect
        }
        if (failed && active.playRequested) viewModel.reportLiveJamPlaybackError()
        if (active.isPlaying != playing || active.playRequested && (sameTrack || localHold)) {
            viewModel.publishLiveJamPlayback(active, playing, if (sameTrack) player.currentPositionMs else active.positionMs)
        }
    }

    LaunchedEffect(active?.roomId, track, active?.updatedAtMs, isHost, disconnected, player.isPlaying) {
        if (isHost || active?.isPlaying != true || disconnected || viewModel.isLiveJamListeningSolo ||
            viewModel.isLiveJamResyncing
        ) {
            guestWasPlaying = false
            return@LaunchedEffect
        }
        val current = controller.snapshot.value
        if (current.currentSong?.id != track || current.isBuffering) return@LaunchedEffect
        if (!current.isPlaying) {
            if (guestWasPlaying) viewModel.setLiveJamLocalPaused(true)
            guestWasPlaying = false
            return@LaunchedEffect
        }
        guestWasPlaying = true
        if (active.needsResync(current.currentPositionMs)) {
            controller.seekTo(active.expectedPositionMs())
        }
    }

    LaunchedEffect(active?.roomId, isHost) {
        if (!isHost) return@LaunchedEffect
        while (true) {
            delay(3_000L)
            val current = lastRoom ?: break
            val actual = controller.snapshot.value
            if (current.isPlaying && !current.isHostDisconnected() && actual.isPlaying &&
                actual.currentSong?.id == current.trackId &&
                kotlin.math.abs(actual.currentPositionMs - current.expectedPositionMs()) > 3_000L
            ) {
                viewModel.publishLiveJamPlayback(current, true, actual.currentPositionMs)
            }
        }
    }
}
