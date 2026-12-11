package ntu.ntth.grandsoniq.integration.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.feature.auth.data.AuthRepository
import ntu.ntth.grandsoniq.feature.discover.data.MusicDnaRepository
import ntu.ntth.grandsoniq.feature.library.data.LibraryRepository
import ntu.ntth.grandsoniq.feature.media.data.LyricLine
import ntu.ntth.grandsoniq.feature.media.data.LyricsRepository
import ntu.ntth.grandsoniq.feature.player.data.PlayerRepository
import ntu.ntth.grandsoniq.feature.player.service.PlaybackController
import ntu.ntth.grandsoniq.feature.settings.data.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WidgetSyncManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val playbackController: PlaybackController,
    private val widgetPlaybackCache: WidgetPlaybackCache,
    private val playerRepository: PlayerRepository,
    private val lyricsRepository: LyricsRepository,
    private val libraryRepository: LibraryRepository,
    private val authRepository: AuthRepository,
    private val settingsRepository: SettingsRepository,
    private val musicDnaRepository: MusicDnaRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var started = false

    private var cachedLyricsSongId: String? = null
    private var cachedLyricsLines: List<LyricLine> = emptyList()
    private var cachedIsSyncedLyrics: Boolean = false

    private var lastPlaybackWidgetRefreshMs: Long = 0L
    private var lastRenderedKey: RenderKey? = null
    private var lastQuickAccessSongId: String? = null
    private var lastQuickAccessFavCount: Int = -1
    private var lastLoggedInState: Boolean? = null
    private var activeListeningSongId: String? = null
    private var activeListeningSessionId: Long = -1L
    private var lastPlayingTickElapsedMs: Long = 0L

    private data class RenderKey(
        val songId: String?,
        val isPlaying: Boolean,
        val currentIndex: Int,
        val queueSize: Int,
        val isFavorite: Boolean,
        val currentLyric: String,
        val nextLyric: String
    )

    private data class AccountPrivacyState(
        val isLoggedIn: Boolean,
        val privateListeningEnabled: Boolean,
        val hideFriendsOnLockScreen: Boolean
    )

    fun startObserving() {
        if (started) return
        started = true

        registerLockScreenReceiver()

        scope.launch {
            musicDnaRepository.observeWeeklyMusicDna()
                .catch { /* keep existing widget cache on transient read errors */ }
                .collect { dna ->
                    widgetPlaybackCache.saveWeeklyDna(
                        topArtist = dna.topArtist?.artistName.orEmpty(),
                        totalMinutes = dna.totalMinutes,
                        topGenre = dna.topGenre?.genre.orEmpty()
                    )
                    MusicDnaAppWidget.updateAllWidgets(context)
                }
        }

        scope.launch {
            combine(
                authRepository.observeCurrentUser().catch { emit(null) },
                settingsRepository.privateListeningEnabled.catch { emit(false) },
                settingsRepository.hideFriendsWidgetOnLockScreen.catch { emit(true) }
            ) { user, privateListening, hideFriendsOnLock ->
                AccountPrivacyState(
                    isLoggedIn = user != null,
                    privateListeningEnabled = privateListening,
                    hideFriendsOnLockScreen = hideFriendsOnLock
                )
            }
                .distinctUntilChanged()
                .collect { accountPrivacy ->
                    widgetPlaybackCache.saveAccountAndPrivacy(
                        isLoggedIn = accountPrivacy.isLoggedIn,
                        privateListeningEnabled = accountPrivacy.privateListeningEnabled,
                        hideFriendsOnLockScreen = accountPrivacy.hideFriendsOnLockScreen
                    )

                    val authChanged = lastLoggedInState != accountPrivacy.isLoggedIn
                    lastLoggedInState = accountPrivacy.isLoggedIn
                    if (accountPrivacy.isLoggedIn && authChanged) {
                        refreshQuickAccessCollections()
                    }
                    updateAllWidgets()
                }
        }

        scope.launch {
            combine(
                playbackController.snapshot,
                playerRepository.observeFavoriteSongIds().catch { emit(emptySet()) }
            ) { snap, favoriteIds ->
                snap to favoriteIds
            }
                .distinctUntilChangedBy { (snap, favoriteIds) ->
                    val song = snap.currentSong
                    val isFav = song != null && song.id in favoriteIds
                    val (curLyric, nextLyric) = resolveLyricPair(song, snap.currentPositionMs)
                    val progressBucket = (snap.currentPositionMs / 3_000L).toInt()
                    Triple(
                        RenderKey(
                            songId = song?.id,
                            isPlaying = snap.isPlaying,
                            currentIndex = snap.currentIndex,
                            queueSize = snap.queue.size,
                            isFavorite = isFav,
                            currentLyric = curLyric,
                            nextLyric = nextLyric
                        ),
                        progressBucket,
                        favoriteIds.size
                    )
                }
                .collect { (snap, favoriteIds) ->
                    val song = snap.currentSong
                    val isFav = song != null && song.id in favoriteIds
                    val (curLyric, nextLyric) = resolveLyricPair(song, snap.currentPositionMs)
                    val durationMs = if (snap.durationMs > 0L) snap.durationMs else (song?.duration ?: 0L)

                    if (song != null) {
                        widgetPlaybackCache.save(
                            song = song,
                            queue = snap.queue,
                            isPlaying = snap.isPlaying,
                            currentIndex = snap.currentIndex,
                            isFavorite = isFav,
                            currentPositionMs = snap.currentPositionMs,
                            durationMs = durationMs,
                            progress = snap.progress,
                            currentLyricLine = curLyric,
                            nextLyricLine = nextLyric
                        )
                    } else {
                        widgetPlaybackCache.save(
                            song = null,
                            queue = emptyList(),
                            isPlaying = false,
                            currentIndex = -1,
                            isFavorite = false,
                            currentPositionMs = 0L,
                            durationMs = 0L,
                            progress = 0f,
                            currentLyricLine = "",
                            nextLyricLine = ""
                        )
                    }

                    val currentKey = RenderKey(
                        songId = song?.id,
                        isPlaying = snap.isPlaying,
                        currentIndex = snap.currentIndex,
                        queueSize = snap.queue.size,
                        isFavorite = isFav,
                        currentLyric = curLyric,
                        nextLyric = nextLyric
                    )
                    val now = System.currentTimeMillis()
                    if (song != null && snap.isPlaying) {
                        if (song.id != activeListeningSongId || activeListeningSessionId <= 0L) {
                            activeListeningSongId = song.id
                            activeListeningSessionId = musicDnaRepository.recordTrackStart(song)
                            lastPlayingTickElapsedMs = now
                        } else if (lastPlayingTickElapsedMs > 0L) {
                            val delta = (now - lastPlayingTickElapsedMs).coerceAtLeast(0L)
                            if (delta >= 1_000L) {
                                musicDnaRepository.addListeningDuration(activeListeningSessionId, delta)
                                lastPlayingTickElapsedMs = now
                            }
                        } else {
                            lastPlayingTickElapsedMs = now
                        }
                    } else {
                        if (activeListeningSessionId > 0L && lastPlayingTickElapsedMs > 0L) {
                            val delta = (now - lastPlayingTickElapsedMs).coerceIn(0L, 15_000L)
                            if (delta >= 1_000L) {
                                musicDnaRepository.addListeningDuration(activeListeningSessionId, delta)
                            }
                        }
                        lastPlayingTickElapsedMs = 0L
                        if (song == null) {
                            activeListeningSongId = null
                            activeListeningSessionId = -1L
                        }
                    }
                    val keyChanged = currentKey != lastRenderedKey
                    val lyricsChanged =
                        currentKey.currentLyric != lastRenderedKey?.currentLyric ||
                            currentKey.nextLyric != lastRenderedKey?.nextLyric ||
                            currentKey.songId != lastRenderedKey?.songId

                    if (keyChanged || now - lastPlaybackWidgetRefreshMs >= PROGRESS_REFRESH_INTERVAL_MS) {
                        lastRenderedKey = currentKey
                        lastPlaybackWidgetRefreshMs = now
                        MusicAppWidget.updateAllWidgets(context)
                    }
                    if (keyChanged && lyricsChanged) {
                        LyricsAppWidget.updateAllWidgets(context)
                    }

                    if ((song?.id != lastQuickAccessSongId || favoriteIds.size != lastQuickAccessFavCount) &&
                        widgetPlaybackCache.read().isLoggedIn
                    ) {
                        lastQuickAccessSongId = song?.id
                        lastQuickAccessFavCount = favoriteIds.size
                        refreshQuickAccessCollections()
                    }
                }
        }
    }

    private fun registerLockScreenReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent?) {
                WidgetPlaybackCache.notifyLockStateChanged()
                FriendsListeningAppWidget.updateAllWidgets(ctx)
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
    }

    private fun updateAllWidgets() {
        MusicAppWidget.updateAllWidgets(context)
        RecognizeAppWidget.updateAllWidgets(context)
        QuickAccessAppWidget.updateAllWidgets(context)
        FriendsListeningAppWidget.updateAllWidgets(context)
        LyricsAppWidget.updateAllWidgets(context)
        MusicDnaAppWidget.updateAllWidgets(context)
    }

    private suspend fun refreshQuickAccessCollections() {
        if (!widgetPlaybackCache.read().isLoggedIn) return
        runCatching {
            val overview = libraryRepository.loadLibraryOverview()
            val topPlaylists = overview.playlists.take(4).mapNotNull { playlist ->
                val songs = runCatching {
                    libraryRepository.loadPlaylistDetail(playlist.id).songs
                }.getOrDefault(emptyList())
                if (playlist.id.isBlank() || playlist.name.isBlank()) {
                    null
                } else {
                    WidgetQuickPlaylist(
                        id = playlist.id,
                        name = playlist.name,
                        songs = songs
                    )
                }
            }
            widgetPlaybackCache.saveQuickAccess(
                favoriteSongs = overview.favoriteSongs,
                recentSongs = overview.recentSongs,
                playlists = topPlaylists
            )
            QuickAccessAppWidget.updateAllWidgets(context)
        }
    }

    private fun resolveLyricPair(song: Song?, positionMs: Long): Pair<String, String> {
        if (song == null || song.lyrics.isBlank()) return "" to ""
        if (cachedLyricsSongId != song.id) {
            cachedLyricsSongId = song.id
            cachedLyricsLines = lyricsRepository.parseLyrics(song.lyrics)
            cachedIsSyncedLyrics = lyricsRepository.isSyncedLyrics(cachedLyricsLines)
        }
        val lines = cachedLyricsLines
        if (lines.isEmpty()) return "" to ""
        if (!cachedIsSyncedLyrics) {
            val first = lines.getOrNull(0)?.text.orEmpty()
            val second = lines.getOrNull(1)?.text.orEmpty()
            return first to second
        }
        val activeIndex = lyricsRepository.findActiveLineIndex(lines, positionMs)
        return if (activeIndex < 0) {
            lines.getOrNull(0)?.text.orEmpty() to lines.getOrNull(1)?.text.orEmpty()
        } else {
            val current = lines.getOrNull(activeIndex)?.text.orEmpty()
            val next = lines.getOrNull(activeIndex + 1)?.text.orEmpty()
            current to next
        }
    }

    companion object {
        private const val PROGRESS_REFRESH_INTERVAL_MS = 3_000L
    }
}
