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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.MainActivity
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.feature.library.data.LibraryRepository
import ntu.ntth.grandsoniq.feature.player.data.PlayerRepository
import ntu.ntth.grandsoniq.integration.widget.MusicAppWidget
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

    @Inject
    lateinit var playerRepository: PlayerRepository

    @Inject
    lateinit var libraryRepository: LibraryRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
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

            override fun pause() {
                super.pause()
                if (playbackController.snapshot.value.isPlaying) {
                    playbackController.pause()
                }
            }

            override fun stop() {
                super.stop()
                if (playbackController.snapshot.value.isPlaying) {
                    playbackController.pause()
                }
                widgetPlaybackCache.setPlaying(false)
                MusicAppWidget.updateAllWidgets(applicationContext)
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
            ACTION_WIDGET_TOGGLE_FAVORITE -> {
                val songId = playbackController.snapshot.value.currentSong?.id
                    ?: widgetPlaybackCache.read().song?.id
                if (!songId.isNullOrBlank()) {
                    serviceScope.launch {
                        playerRepository.toggleFavoriteSong(songId)
                            .onSuccess { nowFav ->
                                widgetPlaybackCache.updateFavorite(nowFav)
                                MusicAppWidget.updateAllWidgets(applicationContext)
                            }
                    }
                }
            }
            ACTION_WIDGET_PLAY_QUEUE_INDEX -> {
                val targetIndex = intent.getIntExtra(EXTRA_QUEUE_INDEX, -1)
                if (targetIndex >= 0) {
                    ensureForegroundIfIdle()
                    val queue = playbackController.snapshot.value.queue
                    if (targetIndex in queue.indices) {
                        playbackController.playQueueAt(targetIndex)
                    } else {
                        val cached = widgetPlaybackCache.read()
                        if (targetIndex in cached.queue.indices) {
                            playbackController.playSong(cached.queue[targetIndex], cached.queue)
                        }
                    }
                }
            }
            ACTION_WIDGET_PLAY_QUICK_COLLECTION -> {
                val kind = intent.getStringExtra(EXTRA_QUICK_KIND).orEmpty()
                val playlistId = intent.getStringExtra(EXTRA_PLAYLIST_ID).orEmpty()
                ensureForegroundIfIdle()
                serviceScope.launch {
                    playQuickCollection(kind, playlistId)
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
            markPlaybackStoppedForWidget()
            stopSelf()
        }
    }

    override fun onDestroy() {
        markPlaybackStoppedForWidget()
        serviceScope.cancel()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    private fun markPlaybackStoppedForWidget() {
        if (playbackController.snapshot.value.isPlaying) {
            playbackController.pause()
        }
        if (widgetPlaybackCache.read().isPlaying) {
            widgetPlaybackCache.setPlaying(false)
            MusicAppWidget.updateAllWidgets(applicationContext)
        }
    }

    private suspend fun playQuickCollection(kind: String, playlistId: String) {
        val cached = widgetPlaybackCache.read()
        when (kind) {
            QUICK_KIND_FAVORITES -> {
                val songs = cached.favoriteSongs.ifEmpty {
                    runCatching { libraryRepository.loadLibraryOverview().favoriteSongs }.getOrDefault(emptyList())
                }
                if (songs.isNotEmpty()) {
                    playbackController.playList(songs, sourceTitle = "Yêu thích")
                }
            }
            QUICK_KIND_RECENTS -> {
                val songs = cached.recentSongs.ifEmpty {
                    runCatching { libraryRepository.loadLibraryOverview().recentSongs }.getOrDefault(emptyList())
                }
                if (songs.isNotEmpty()) {
                    playbackController.playList(songs, sourceTitle = "Phát gần đây")
                }
            }
            QUICK_KIND_PLAYLIST -> {
                if (playlistId.isBlank()) return
                val cachedPlaylist = cached.libraryPlaylists.firstOrNull { it.id == playlistId }
                val songs = cachedPlaylist?.songs?.takeIf { it.isNotEmpty() }
                    ?: runCatching { libraryRepository.loadPlaylistDetail(playlistId).songs }.getOrDefault(emptyList())
                if (songs.isNotEmpty()) {
                    playbackController.playList(
                        songs = songs,
                        sourceTitle = cachedPlaylist?.name ?: "Playlist"
                    )
                }
            }
        }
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
        const val EXTRA_WIDGET_DESTINATION = "extra_widget_destination"
        const val EXTRA_WIDGET_NOTICE = "extra_widget_notice"
        const val EXTRA_QUEUE_INDEX = "extra_queue_index"
        const val EXTRA_QUICK_KIND = "extra_quick_kind"
        const val EXTRA_PLAYLIST_ID = "extra_playlist_id"
        const val QUICK_KIND_FAVORITES = "favorites"
        const val QUICK_KIND_RECENTS = "recents"
        const val QUICK_KIND_PLAYLIST = "playlist"
        const val ACTION_WIDGET_PLAY_PAUSE = "ntu.ntth.grandsoniq.action.WIDGET_PLAY_PAUSE"
        const val ACTION_WIDGET_NEXT = "ntu.ntth.grandsoniq.action.WIDGET_NEXT"
        const val ACTION_WIDGET_PREV = "ntu.ntth.grandsoniq.action.WIDGET_PREV"
        const val ACTION_WIDGET_TOGGLE_FAVORITE = "ntu.ntth.grandsoniq.action.WIDGET_TOGGLE_FAVORITE"
        const val ACTION_WIDGET_PLAY_QUEUE_INDEX = "ntu.ntth.grandsoniq.action.WIDGET_PLAY_QUEUE_INDEX"
        const val ACTION_WIDGET_PLAY_QUICK_COLLECTION = "ntu.ntth.grandsoniq.action.WIDGET_PLAY_QUICK_COLLECTION"
    }
}
