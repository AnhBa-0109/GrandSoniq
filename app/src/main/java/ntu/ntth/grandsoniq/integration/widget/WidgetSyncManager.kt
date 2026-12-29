package ntu.ntth.grandsoniq.integration.widget

import ntu.ntth.grandsoniq.core.network.traceFirestoreRead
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
import kotlinx.coroutines.isActive
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.feature.auth.data.AuthRepository
import ntu.ntth.grandsoniq.feature.discover.data.CatalogCacheStore
import ntu.ntth.grandsoniq.feature.discover.data.MusicDnaRepository
import ntu.ntth.grandsoniq.feature.discover.domain.HomePersonalization
import ntu.ntth.grandsoniq.feature.discover.domain.HomePersonalizationSignals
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
    private val musicDnaRepository: MusicDnaRepository,
    private val catalogCacheStore: CatalogCacheStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var started = false

    private var cachedLyricsSongId: String? = null
    private var cachedLyricsLines: List<LyricLine> = emptyList()
    private var cachedIsSyncedLyrics: Boolean = false

    private var lastPlaybackWidgetRefreshMs: Long = 0L
    private var lastRenderedKey: RenderKey? = null
    private var lastQuickAccessFavIds: Set<String>? = null
    private var lastQuickAccessRefreshMs: Long = 0L
    private var quickAccessUid = ""
    private var quickAccessJob: kotlinx.coroutines.Job? = null
    private var activeListeningSongId: String? = null
    private var activeListeningSessionId: Long = -1L
    private var lastPlayingTickElapsedMs: Long = 0L

    private data class RenderKey(
        val songId: String?,
        val isPlaying: Boolean,
        val currentIndex: Int,
        val queueSize: Int,
        val upcomingQueueKey: String,
        val userQueuedKey: String,
        val sourceTitle: String,
        val isFavorite: Boolean,
        val currentLyric: String,
        val nextLyric: String
    )

    private data class AccountPrivacyState(
        val uid: String,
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
                    uid = user?.uid.orEmpty(),
                    privateListeningEnabled = privateListening,
                    hideFriendsOnLockScreen = hideFriendsOnLock
                )
            }
                .distinctUntilChanged()
                .collect { accountPrivacy ->
                    val changed = quickAccessUid != accountPrivacy.uid
                    if (changed) {
                        quickAccessJob?.cancel()
                        lastQuickAccessFavIds = null
                        quickAccessUid = accountPrivacy.uid
                    }
                    widgetPlaybackCache.selectQuickAccessAccount(quickAccessUid)
                    widgetPlaybackCache.saveAccountAndPrivacy(
                        isLoggedIn = quickAccessUid.isNotBlank(),
                        privateListeningEnabled = accountPrivacy.privateListeningEnabled,
                        hideFriendsOnLockScreen = accountPrivacy.hideFriendsOnLockScreen
                    )

                    if (changed) requestQuickAccessRefresh()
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
                    val upcomingKey = snap.queue.drop((snap.currentIndex + 1).coerceAtLeast(0))
                        .filter { it.id !in snap.autoplaySongIds }
                        .take(5)
                        .joinToString(",") { it.id }
                    val userQueuedKey = snap.userQueuedSongIds.sorted().joinToString(",")
                    Triple(
                        RenderKey(
                            songId = song?.id,
                            isPlaying = snap.isPlaying,
                            currentIndex = snap.currentIndex,
                            queueSize = snap.queue.size,
                            upcomingQueueKey = upcomingKey,
                            userQueuedKey = userQueuedKey,
                            sourceTitle = snap.sourceTitle,
                            isFavorite = isFav,
                            currentLyric = curLyric,
                            nextLyric = nextLyric
                        ),
                        progressBucket,
                        favoriteIds.size
                    )
                }
                .collect { (snap, favoriteIds) ->
                    // Ignore a queued emission from the previous account.
                    if (snap !== playbackController.snapshot.value || quickAccessUid != libraryRepository.currentUid()) {
                        return@collect
                    }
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
                            nextLyricLine = nextLyric,
                            userQueuedSongIds = snap.userQueuedSongIds,
                            autoplaySongIds = snap.autoplaySongIds,
                            sourceTitle = snap.sourceTitle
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
                            nextLyricLine = "",
                            userQueuedSongIds = emptySet(),
                            autoplaySongIds = emptySet(),
                            sourceTitle = ""
                        )
                    }

                    val upcomingKey = snap.queue.drop((snap.currentIndex + 1).coerceAtLeast(0))
                        .filter { it.id !in snap.autoplaySongIds }
                        .take(5)
                        .joinToString(",") { it.id }
                    val userQueuedKey = snap.userQueuedSongIds.sorted().joinToString(",")
                    val currentKey = RenderKey(
                        songId = song?.id,
                        isPlaying = snap.isPlaying,
                        currentIndex = snap.currentIndex,
                        queueSize = snap.queue.size,
                        upcomingQueueKey = upcomingKey,
                        userQueuedKey = userQueuedKey,
                        sourceTitle = snap.sourceTitle,
                        isFavorite = isFav,
                        currentLyric = curLyric,
                        nextLyric = nextLyric
                    )
                    val now = System.currentTimeMillis()
                    if (song != null && snap.isPlaying) {
                        if (song.id != activeListeningSongId || activeListeningSessionId <= 0L) {
                            if (activeListeningSessionId > 0L && lastPlayingTickElapsedMs > 0L) {
                                val prevDelta = (now - lastPlayingTickElapsedMs).coerceIn(0L, 30_000L)
                                if (prevDelta >= 1_000L) {
                                    musicDnaRepository.addListeningDuration(activeListeningSessionId, prevDelta)
                                }
                            }
                            activeListeningSongId = song.id
                            activeListeningSessionId = musicDnaRepository.recordTrackStart(song)
                            lastPlayingTickElapsedMs = now
                        } else if (lastPlayingTickElapsedMs > 0L) {
                            val delta = (now - lastPlayingTickElapsedMs).coerceAtLeast(0L)
                            if (delta >= LISTENING_FLUSH_INTERVAL_MS) {
                                musicDnaRepository.addListeningDuration(activeListeningSessionId, delta)
                                lastPlayingTickElapsedMs = now
                            }
                        } else {
                            lastPlayingTickElapsedMs = now
                        }
                    } else {
                        if (activeListeningSessionId > 0L && lastPlayingTickElapsedMs > 0L) {
                            val delta = (now - lastPlayingTickElapsedMs).coerceIn(0L, 30_000L)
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

                    val favBaselineInitialized = lastQuickAccessFavIds != null
                    val favoritesChanged = lastQuickAccessFavIds != favoriteIds
                    val canRefreshByFav = favBaselineInitialized &&
                        favoritesChanged &&
                        (now - lastQuickAccessRefreshMs >= QUICK_ACCESS_FAV_COOLDOWN_MS)
                    if (!favBaselineInitialized) {
                        lastQuickAccessFavIds = favoriteIds
                    }
                    if (canRefreshByFav && widgetPlaybackCache.read().isLoggedIn) {
                        lastQuickAccessFavIds = favoriteIds
                        requestQuickAccessRefresh()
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

    fun saveCustomizationAndRefresh(
        config: WidgetCustomizationConfig,
        hideFriendsOnLockScreen: Boolean? = null
    ) {
        widgetPlaybackCache.saveCustomization(config)
        requestQuickAccessRefresh()
        if (hideFriendsOnLockScreen != null) {
            val currentState = widgetPlaybackCache.read()
            widgetPlaybackCache.saveAccountAndPrivacy(
                isLoggedIn = currentState.isLoggedIn,
                privateListeningEnabled = currentState.privateListeningEnabled,
                hideFriendsOnLockScreen = hideFriendsOnLockScreen
            )
            scope.launch {
                settingsRepository.setHideFriendsWidgetOnLockScreen(hideFriendsOnLockScreen)
            }
        }
        updateAllWidgets()
    }

    private fun updateAllWidgets() {
        MusicAppWidget.updateAllWidgets(context)
        RecognizeAppWidget.updateAllWidgets(context)
        QuickAccessAppWidget.updateAllWidgets(context)
        FriendsListeningAppWidget.updateAllWidgets(context)
        LyricsAppWidget.updateAllWidgets(context)
        MusicDnaAppWidget.updateAllWidgets(context)
    }

    fun requestQuickAccessRefresh() {
        scope.launch {
            val uid = quickAccessUid
            if (uid.isBlank() || uid != libraryRepository.currentUid() || quickAccessJob?.isActive == true) return@launch
            lastQuickAccessRefreshMs = widgetPlaybackCache.quickAccessUpdatedAt()
            val type = GrandSoniqWidgetType.QUICK_ACCESS
            val refresh = shouldRefreshQuickAccess(
                context.activeWidgetCount(type), widgetPlaybackCache.readCustomization().isWidgetEnabled(type),
                lastQuickAccessRefreshMs, System.currentTimeMillis()
            )
            if (!refresh) return@launch
            quickAccessJob = scope.launch { refreshQuickAccessCollections(uid) }
        }
    }

    private suspend fun refreshQuickAccessCollections(uid: String) {
        runCatching {
            traceFirestoreRead("widget.quickAccess.overview")
            val overview = libraryRepository.loadLibraryOverview()
            val cachedHome = runCatching {
                catalogCacheStore.readSongs(CatalogCacheStore.KEY_HOME_SONGS)
            }.getOrDefault(emptyList())
            val cachedChart = runCatching {
                catalogCacheStore.readSongs(CatalogCacheStore.KEY_DISCOVER_CHART)
            }.getOrDefault(emptyList())
            val songPool = (cachedHome + cachedChart + overview.favoriteSongs + overview.recentSongs)
                .filter { it.id.isNotBlank() && it.isPubliclyApproved }
                .distinctBy { it.id }
            val localSongs = songPool.associateBy { it.id }
            val summaries = overview.playlists.filter { it.id.isNotBlank() && it.name.isNotBlank() }
                .map { playlist ->
                    // A partial queue would silently skip songs. Let PlaybackService fetch it on tap instead.
                    val local = if (playlist.songIds.size <= 20) {
                        playlist.songIds.mapNotNull(localSongs::get).takeIf { it.size == playlist.songIds.size }
                    } else null
                    WidgetQuickPlaylist(playlist.id, playlist.name, local.orEmpty(), playlist.songIds.size)
                }
            val topPlaylists = summaries.take(4)
            val pinnedPlaylist = summaries.firstOrNull { it.id in overview.pinnedPlaylistIds }
                ?: topPlaylists.firstOrNull { it.songCount > 0 } ?: topPlaylists.firstOrNull()

            val dna = runCatching { musicDnaRepository.loadWeeklyMusicDna() }.getOrNull()
            val signals = HomePersonalizationSignals(
                preferredArtistIds = (overview.followingArtists.map { it.id } + overview.user.preferredArtistIds).toSet(),
                favoriteSongIds = overview.favoriteSongs.map { it.id }.toSet(),
                recentSongIds = overview.recentSongs.map { it.id },
                savedAlbumIds = overview.savedAlbums.map { it.id }.toSet(),
                weeklyArtistPlayCounts = dna?.topArtists.orEmpty()
                    .filter { it.artistId.isNotBlank() && it.playCount > 0 }
                    .associate { it.artistId to it.playCount },
                weeklyGenrePlayCounts = dna?.topGenres.orEmpty()
                    .filter { it.genre.isNotBlank() && it.playCount > 0 }
                    .associate { it.genre to it.playCount },
                weeklySongPlayCounts = dna?.topSongs.orEmpty()
                    .filter { it.song.id.isNotBlank() && it.playCount > 0 }
                    .associate { it.song.id to it.playCount },
                signalReferenceSongs = (overview.recentSongs + overview.favoriteSongs).distinctBy { it.id }
            )
            val dailyMixSongs = HomePersonalization.selectPersonalizedSongs(
                songs = songPool,
                signals = signals,
                limit = 15
            )

            if (!kotlinx.coroutines.currentCoroutineContext().isActive ||
                uid != quickAccessUid || uid != libraryRepository.currentUid()
            ) return
            widgetPlaybackCache.saveQuickAccess(
                favoriteSongs = overview.favoriteSongs,
                recentSongs = overview.recentSongs,
                playlists = topPlaylists,
                dailyMixSongs = dailyMixSongs,
                pinnedPlaylist = pinnedPlaylist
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
        private const val LISTENING_FLUSH_INTERVAL_MS = 15_000L
        private const val QUICK_ACCESS_REFRESH_TTL_MS = 5L * 60_000L

        internal fun shouldRefreshQuickAccess(count: Int, enabled: Boolean, lastSuccess: Long, now: Long): Boolean =
            count > 0 && enabled && (lastSuccess == 0L || now - lastSuccess !in 0 until QUICK_ACCESS_REFRESH_TTL_MS)

        private const val QUICK_ACCESS_FAV_COOLDOWN_MS = 5L * 60_000L
    }
}
