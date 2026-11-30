package ntu.ntth.grandsoniq.feature.player.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import dagger.hilt.android.AndroidEntryPoint
import ntu.ntth.grandsoniq.MainActivity
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.integration.widget.WidgetPlaybackCache
import javax.inject.Inject

@OptIn(UnstableApi::class)
@AndroidEntryPoint
class PlaybackService : MediaSessionService() {

    @Inject
    lateinit var audioAttributes: AudioAttributes

    @Inject
    lateinit var playbackController: PlaybackController

    @Inject
    lateinit var widgetPlaybackCache: WidgetPlaybackCache

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        val forwardingPlayer = object : ForwardingPlayer(player) {
            override fun getAvailableCommands(): Player.Commands {
                val base = super.getAvailableCommands()
                return if (playbackController.snapshot.value.queue.isNotEmpty()) {
                    base.buildUpon()
                        .add(COMMAND_SEEK_TO_NEXT)
                        .add(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                        .add(COMMAND_SEEK_TO_PREVIOUS)
                        .add(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                        .build()
                } else {
                    base
                }
            }

            override fun isCommandAvailable(command: Int): Boolean {
                val hasQueue = playbackController.snapshot.value.queue.isNotEmpty()
                return when (command) {
                    COMMAND_SEEK_TO_NEXT,
                    COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    COMMAND_SEEK_TO_PREVIOUS,
                    COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> hasQueue || super.isCommandAvailable(command)
                    else -> super.isCommandAvailable(command)
                }
            }

            override fun play() {
                if (wrappedPlayer.mediaItemCount == 0 && playbackController.snapshot.value.currentSong == null) {
                    restoreAndPlayCachedSong()
                } else {
                    super.play()
                }
            }

            override fun seekToNext() {
                playbackController.skipNext()
            }

            override fun seekToNextMediaItem() {
                playbackController.skipNext()
            }

            override fun seekToPrevious() {
                playbackController.skipPrevious()
            }

            override fun seekToPreviousMediaItem() {
                playbackController.skipPrevious()
            }
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_PLAYER, true)
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, forwardingPlayer)
            .setId(SESSION_ID)
            .setSessionActivity(sessionActivity)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val result = super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_WIDGET_PLAY_PAUSE -> {
                ensureForegroundIfIdle()
                if (playbackController.snapshot.value.currentSong != null) {
                    playbackController.togglePlayPause()
                } else {
                    restoreAndPlayCachedSong()
                }
            }
            ACTION_WIDGET_NEXT -> {
                ensureForegroundIfIdle()
                if (playbackController.snapshot.value.queue.isNotEmpty()) {
                    playbackController.skipNext()
                } else {
                    restoreAndPlayCachedSong()
                }
            }
            ACTION_WIDGET_PREV -> {
                ensureForegroundIfIdle()
                if (playbackController.snapshot.value.queue.isNotEmpty()) {
                    playbackController.skipPrevious()
                } else {
                    restoreAndPlayCachedSong()
                }
            }
        }
        return result
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    private fun restoreAndPlayCachedSong() {
        val cached = widgetPlaybackCache.read()
        val song = cached.song ?: return
        playbackController.playSong(song, cached.queue)
    }

    private fun ensureForegroundIfIdle() {
        val player = mediaSession?.player
        if (player != null && player.mediaItemCount > 0) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            if (manager != null && manager.getNotificationChannel(FALLBACK_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    FALLBACK_CHANNEL_ID,
                    "Phát nhạc nền GrandSoniq",
                    NotificationManager.IMPORTANCE_LOW
                )
                manager.createNotificationChannel(channel)
            }
            val cachedSong = widgetPlaybackCache.read().song
            val notification = NotificationCompat.Builder(this, FALLBACK_CHANNEL_ID)
                .setSmallIcon(R.drawable.logo)
                .setContentTitle(cachedSong?.title?.ifBlank { getString(R.string.app_name) } ?: getString(R.string.app_name))
                .setContentText(cachedSong?.artistName ?: getString(R.string.widget_subtitle_idle))
                .setOngoing(true)
                .build()
            startForeground(FALLBACK_NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val SESSION_ID = "grandsoniq_media_session"
        private const val FALLBACK_CHANNEL_ID = "grandsoniq_playback_fallback"
        private const val FALLBACK_NOTIFICATION_ID = 2001
        const val EXTRA_OPEN_PLAYER = "extra_open_player"
        const val ACTION_WIDGET_PLAY_PAUSE = "ntu.ntth.grandsoniq.action.WIDGET_PLAY_PAUSE"
        const val ACTION_WIDGET_NEXT = "ntu.ntth.grandsoniq.action.WIDGET_NEXT"
        const val ACTION_WIDGET_PREV = "ntu.ntth.grandsoniq.action.WIDGET_PREV"
    }
}
