package ntu.ntth.grandsoniq.feature.player.viewmodel

import kotlinx.coroutines.ensureActive

import ntu.ntth.grandsoniq.core.model.PlaylistAccessChange
import android.content.Context
import android.view.SurfaceView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.feature.social.data.MusicDnaRepository
import ntu.ntth.grandsoniq.core.audio.AudioOutputDeviceInfo
import ntu.ntth.grandsoniq.core.audio.AudioOutputManager
import ntu.ntth.grandsoniq.core.audio.AudioOutputPickerLaunchResult
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.audio.CrossfadeConfig
import ntu.ntth.grandsoniq.core.audio.EqualizerState
import ntu.ntth.grandsoniq.core.audio.ReplayGainState
import ntu.ntth.grandsoniq.core.audio.SleepTimerManager
import ntu.ntth.grandsoniq.core.audio.availableAudioQualities
import ntu.ntth.grandsoniq.core.audio.resolveEffectiveQuality
import ntu.ntth.grandsoniq.core.audio.SleepTimerPreset
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.auth.AppPermission
import ntu.ntth.grandsoniq.core.auth.PermissionCheckResult
import ntu.ntth.grandsoniq.core.auth.hasEffectivePremium
import ntu.ntth.grandsoniq.core.common.GrandSoniqShareLinks
import ntu.ntth.grandsoniq.core.common.PlaylistSyncCoordinator
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Publisher
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.SongArtistCredit
import ntu.ntth.grandsoniq.core.network.NetworkMonitor
import ntu.ntth.grandsoniq.feature.media.data.LyricLine
import ntu.ntth.grandsoniq.feature.media.data.LyricsRepository
import ntu.ntth.grandsoniq.feature.offline.data.OfflineRepository
import ntu.ntth.grandsoniq.feature.auth.data.BillingRepository
import ntu.ntth.grandsoniq.feature.player.data.PlayerRepository
import ntu.ntth.grandsoniq.feature.player.data.PlayerRepositoryImpl
import ntu.ntth.grandsoniq.feature.player.service.AudioEngineHost
import ntu.ntth.grandsoniq.feature.player.service.PlaybackController
import ntu.ntth.grandsoniq.feature.player.service.QueueAddResult
import ntu.ntth.grandsoniq.feature.settings.data.SettingsRepository
import javax.inject.Inject

private const val EARLY_SKIP_THRESHOLD_MS = 20_000L

@HiltViewModel
class PlayerViewModel private constructor(
    private val playbackController: PlaybackController,
    private val playerRepository: PlayerRepository,
    private val lyricsRepository: LyricsRepository,
    private val sleepTimerManager: SleepTimerManager,
    private val offlineRepository: OfflineRepository,
    private val billingRepository: BillingRepository,
    private val settingsRepository: SettingsRepository,
    private val networkMonitor: NetworkMonitor,
    private val accessControlManager: AccessControlManager,
    private val audioEngineHost: AudioEngineHost,
    private val audioOutputManager: AudioOutputManager,
    private val appLocaleManager: AppLocaleManager,
    private val playlistSyncCoordinator: PlaylistSyncCoordinator?,
    @Suppress("UNUSED_PARAMETER") internalMarker: Unit
) : ViewModel() {

    @Inject
    constructor(
        playbackController: PlaybackController,
        playerRepository: PlayerRepository,
        lyricsRepository: LyricsRepository,
        sleepTimerManager: SleepTimerManager,
        offlineRepository: OfflineRepository,
        billingRepository: BillingRepository,
        settingsRepository: SettingsRepository,
        networkMonitor: NetworkMonitor,
        accessControlManager: AccessControlManager,
        audioEngineHost: AudioEngineHost,
        audioOutputManager: AudioOutputManager,
        appLocaleManager: AppLocaleManager,
        playlistSyncCoordinator: PlaylistSyncCoordinator
    ) : this(
        playbackController = playbackController,
        playerRepository = playerRepository,
        lyricsRepository = lyricsRepository,
        sleepTimerManager = sleepTimerManager,
        offlineRepository = offlineRepository,
        billingRepository = billingRepository,
        settingsRepository = settingsRepository,
        networkMonitor = networkMonitor,
        accessControlManager = accessControlManager,
        audioEngineHost = audioEngineHost,
        audioOutputManager = audioOutputManager,
        appLocaleManager = appLocaleManager,
        playlistSyncCoordinator = playlistSyncCoordinator,
        internalMarker = Unit
    )

    internal constructor(
        playbackController: PlaybackController,
        playerRepository: PlayerRepository,
        lyricsRepository: LyricsRepository,
        sleepTimerManager: SleepTimerManager,
        offlineRepository: OfflineRepository,
        billingRepository: BillingRepository,
        settingsRepository: SettingsRepository,
        networkMonitor: NetworkMonitor,
        accessControlManager: AccessControlManager,
        audioEngineHost: AudioEngineHost,
        audioOutputManager: AudioOutputManager,
        appLocaleManager: AppLocaleManager
    ) : this(
        playbackController = playbackController,
        playerRepository = playerRepository,
        lyricsRepository = lyricsRepository,
        sleepTimerManager = sleepTimerManager,
        offlineRepository = offlineRepository,
        billingRepository = billingRepository,
        settingsRepository = settingsRepository,
        networkMonitor = networkMonitor,
        accessControlManager = accessControlManager,
        audioEngineHost = audioEngineHost,
        audioOutputManager = audioOutputManager,
        appLocaleManager = appLocaleManager,
        playlistSyncCoordinator = null,
        internalMarker = Unit
    )

    private val musicDnaRepository by lazy { MusicDnaRepository() }
    private var lastRecordedPlayKey: String? = null
    private var hasPublishedPlayingPresence = false
    val offlinePlaybackAccess = billingRepository.offlinePlaybackAccess

    internal data class ListeningPresenceKey(
        val uid: String,
        val songId: String?,
        val songTitle: String?,
        val artistName: String?,
        val isPrivate: Boolean
    )

    private data class ValidPlayMilestone(
        val playKey: String,
        val song: Song,
        val positionMs: Long,
        val isPrivate: Boolean
    )

    private data class AudioDspUiBundle(
        val eqState: EqualizerState = EqualizerState(),
        val crossfadeConfig: CrossfadeConfig = CrossfadeConfig(),
        val replayGainState: ReplayGainState = ReplayGainState(),
        val outputDevice: AudioOutputDeviceInfo = AudioOutputDeviceInfo()
    )

    private data class PlayerAuxState(
        val playlists: List<Playlist> = emptyList(),
        val isLoadingPlaylists: Boolean = false,
        val downloadedIds: Set<String> = emptySet(),
        val downloadingIds: Set<String> = emptySet(),
        val isOnline: Boolean = true,
        val dsp: AudioDspUiBundle = AudioDspUiBundle(),
        val followingArtistIds: Set<String> = emptySet(),
        val followingPublisherIds: Set<String> = emptySet(),
        val songArtists: SongArtistsCache = SongArtistsCache(),
        val canReorderQueue: Boolean = false
    )

    private data class SongArtistsCache(
        val songId: String = "",
        val artists: List<Artist> = emptyList(),
        val artistCredits: List<SongArtistCredit> = emptyList(),
        val publisher: Publisher? = null,
        val isLoading: Boolean = false,
        val isLoaded: Boolean = false
    )

    private data class ParsedLyricsCache(
        val songId: String = "",
        val rawLyrics: String = "",
        val lines: List<LyricLine> = emptyList(),
        val hasSyncedLyrics: Boolean = false
    )

    private val localFavoriteOverrides = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val localFollowOverrides = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val localPublisherFollowOverrides = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val userPlaylistsState = MutableStateFlow<List<Playlist>>(emptyList())
    private val isLoadingPlaylistsState = MutableStateFlow(false)
    private val parsedLyricsState = MutableStateFlow(ParsedLyricsCache())
    private val songArtistsState = MutableStateFlow(SongArtistsCache())
    private val _inspectedCredits = MutableStateFlow(InspectedSongCreditsState())
    val inspectedCredits: StateFlow<InspectedSongCreditsState> = _inspectedCredits.asStateFlow()
    private val _inspectedSongInfo = MutableStateFlow(InspectedSongCreditsState())
    val inspectedSongInfo: StateFlow<InspectedSongCreditsState> = _inspectedSongInfo.asStateFlow()
    private var loadArtistsJob: Job? = null
    private var loadInspectedCreditsJob: Job? = null
    private var loadInspectedSongInfoJob: Job? = null
    private val savingQueue = MutableStateFlow(false)
    val isSavingQueuePlaylist = savingQueue.asStateFlow()

    private val _events = MutableSharedFlow<PlayerUiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<PlayerUiEvent> = _events.asSharedFlow()

    // combine waits for every input. Playback must work even if a Firestore
    // listener never delivers its first snapshot.
    private val remoteFavoriteIdsFlow = playerRepository.observeFavoriteSongIds()
        .onStart { emit(emptySet()) }
        .catch { emit(emptySet()) }

    private val remoteFollowingArtistIdsFlow = playerRepository.observeFollowingArtistIds()
        .onStart { emit(emptySet()) }
        .catch { emit(emptySet()) }

    private val remoteFollowingPublisherIdsFlow = playerRepository.observeFollowingPublisherIds()
        .onStart { emit(emptySet()) }
        .catch { emit(emptySet()) }

    private val canReorderQueueFlow = accessControlManager.currentUser
        .map { user -> user.hasEffectivePremium() }
        .distinctUntilChanged()

    private val effectiveFavoriteIdsFlow = combine(
        remoteFavoriteIdsFlow,
        localFavoriteOverrides
    ) { remoteIds, overrides ->
        val merged = remoteIds.toMutableSet()
        overrides.forEach { (songId, isFav) ->
            if (isFav) merged += songId else merged -= songId
        }
        merged.toSet()
    }

    private val effectiveFollowingArtistIdsFlow = combine(
        remoteFollowingArtistIdsFlow,
        localFollowOverrides
    ) { remoteIds, overrides ->
        val merged = remoteIds.toMutableSet()
        overrides.forEach { (artistId, isFollowing) ->
            if (isFollowing) merged += artistId else merged -= artistId
        }
        merged.toSet()
    }

    private val effectiveFollowingPublisherIdsFlow = combine(
        remoteFollowingPublisherIdsFlow,
        localPublisherFollowOverrides
    ) { remoteIds, overrides ->
        val merged = remoteIds.toMutableSet()
        overrides.forEach { (publisherId, isFollowing) ->
            if (isFollowing) merged += publisherId else merged -= publisherId
        }
        merged.toSet()
    }

    private val combinedFollowingIdsFlow = combine(
        effectiveFollowingArtistIdsFlow,
        effectiveFollowingPublisherIdsFlow
    ) { artistIds, publisherIds -> artistIds to publisherIds }

    private val dspBundleFlow = combine(
        audioEngineHost.equalizerController.state,
        audioEngineHost.crossfadeController.config,
        audioEngineHost.replayGainController.state,
        audioOutputManager.currentDevice
    ) { eqState, cfConfig, rgState, outputDevice ->
        AudioDspUiBundle(
            eqState = eqState,
            crossfadeConfig = cfConfig,
            replayGainState = rgState,
            outputDevice = outputDevice
        )
    }

    private val baseUiState: StateFlow<PlayerUiState> = combine(
        playbackController.snapshot,
        sleepTimerManager.state,
        effectiveFavoriteIdsFlow,
        parsedLyricsState,
        combine(
            combine(
                userPlaylistsState,
                isLoadingPlaylistsState,
                offlineRepository.observeDownloadedSongIds().catch { emit(emptySet()) },
                offlineRepository.downloadingSongIds,
                networkMonitor.status.map { it.isOnline }.distinctUntilChanged()
            ) { playlists, loading, downloadedIds, downloadingIds, isOnline ->
                PlayerAuxState(
                    playlists = playlists,
                    isLoadingPlaylists = loading,
                    downloadedIds = downloadedIds,
                    downloadingIds = downloadingIds,
                    isOnline = isOnline
                )
            },
            dspBundleFlow,
            combinedFollowingIdsFlow,
            songArtistsState,
            canReorderQueueFlow
        ) { aux, dsp, followingPair, artistsCache, canReorderQueue ->
            aux.copy(
                dsp = dsp,
                followingArtistIds = followingPair.first,
                followingPublisherIds = followingPair.second,
                songArtists = artistsCache,
                canReorderQueue = canReorderQueue
            )
        }
    ) { snapshot, sleepTimer, favoriteIds, lyricsCache, aux ->
        val currentSong = snapshot.currentSong
        val lines = if (currentSong != null && lyricsCache.songId == currentSong.id) {
            lyricsCache.lines
        } else {
            emptyList()
        }
        val hasSynced = if (currentSong != null && lyricsCache.songId == currentSong.id) {
            lyricsCache.hasSyncedLyrics
        } else {
            false
        }
        val activeLyricIndex = if (lines.isNotEmpty() && hasSynced) {
            lyricsRepository.findActiveLineIndex(lines, snapshot.currentPositionMs)
        } else {
            -1
        }
        PlayerUiState(
            currentSong = currentSong,
            queue = snapshot.queue,
            currentIndex = snapshot.currentIndex,
            userQueuedSongIds = snapshot.userQueuedSongIds,
            autoplaySongIds = snapshot.autoplaySongIds,
            isPlaying = snapshot.isPlaying,
            isBuffering = snapshot.isBuffering,
            isShuffle = snapshot.isShuffle,
            repeatMode = snapshot.repeatMode,
            autoplayEnabled = snapshot.autoplayEnabled,
            canReorderQueue = aux.canReorderQueue,
            currentPositionMs = snapshot.currentPositionMs,
            durationMs = snapshot.durationMs,
            progress = snapshot.progress,
            sourceTitle = snapshot.sourceTitle,
            audioQuality = snapshot.audioQuality,
            effectiveQuality = snapshot.actualCurrentQuality,
            dataSaverEnabled = snapshot.dataSaverEnabled,
            isFavorite = currentSong != null && currentSong.id in favoriteIds,
            favoriteSongIds = favoriteIds,
            downloadedSongIds = aux.downloadedIds,
            downloadingSongIds = aux.downloadingIds,
            isOnline = aux.isOnline,
            sleepTimer = sleepTimer,
            lyrics = lines,
            hasSyncedLyrics = hasSynced,
            activeLyricIndex = activeLyricIndex,
            userPlaylists = aux.playlists,
            isLoadingPlaylists = aux.isLoadingPlaylists,
            songArtists = if (currentSong != null && aux.songArtists.songId == currentSong.id) {
                aux.songArtists.artists
            } else {
                emptyList()
            },
            songArtistCredits = if (currentSong != null && aux.songArtists.songId == currentSong.id) {
                aux.songArtists.artistCredits
            } else {
                emptyList()
            },
            songPublisher = if (currentSong != null && aux.songArtists.songId == currentSong.id) {
                aux.songArtists.publisher ?: currentSong.publisher
            } else {
                currentSong?.publisher
            },
            songArtistsSongId = if (currentSong != null) aux.songArtists.songId else "",
            isLoadingSongArtists = currentSong != null &&
                aux.songArtists.songId == currentSong.id &&
                aux.songArtists.isLoading,
            followingArtistIds = aux.followingArtistIds,
            followingPublisherIds = aux.followingPublisherIds,
            equalizerState = aux.dsp.eqState,
            crossfadeSeconds = aux.dsp.crossfadeConfig.crossfadeSeconds,
            gaplessEnabled = aux.dsp.crossfadeConfig.gaplessEnabled,
            replayGainState = aux.dsp.replayGainState,
            outputDeviceLabel = aux.dsp.outputDevice.label,
            isExternalOutputDevice = aux.dsp.outputDevice.isExternal,
            isBluetoothOutputDevice = aux.dsp.outputDevice.isBluetooth,
            errorMessage = snapshot.errorMessage,
            offlinePlaybackNotice = snapshot.offlinePlaybackNotice
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L, replayExpirationMillis = 0),
        initialValue = PlayerUiState()
    )

    val uiState: StateFlow<PlayerUiState> = combine(
        baseUiState,
        billingRepository.offlinePlaybackAccess
    ) { state, access ->
        state.copy(offlinePlaybackAccess = access)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L, replayExpirationMillis = 0),
        initialValue = PlayerUiState()
    )

    val playbackSnapshot = playbackController.snapshot
    val isDemoAdPlaying = playbackSnapshot
        .map { it.isDemoAdPlaying }
        .stateIn(viewModelScope, SharingStarted.Eagerly, playbackSnapshot.value.isDemoAdPlaying)

    fun setNowPlayingVisible(visible: Boolean) = playbackController.setNowPlayingVisible(visible)

    fun attachDemoAdVideo(view: SurfaceView) = playbackController.attachDemoAdVideo(view)

    fun detachDemoAdVideo(view: SurfaceView) = playbackController.detachDemoAdVideo(view)

    init {
        observeCurrentSongChanges()
        playlistSyncCoordinator?.let { coordinator ->
            viewModelScope.launch {
                coordinator.mutationVersion
                    .drop(1)
                    .collect {
                        songArtistsState.value = SongArtistsCache()
                        uiState.value.currentSong?.id?.takeIf { it.isNotBlank() }?.let { songId ->
                            refreshCurrentSongDetails(songId)
                        }
                    }
            }
        }
    }

    private fun observeCurrentSongChanges() {
        viewModelScope.launch {
            playbackController.snapshot
                .map { it.currentSong }
                .distinctUntilChangedBy { song -> song?.id to song?.lyrics }
                .collect { song ->
                    if (song == null) {
                        parsedLyricsState.value = ParsedLyricsCache()
                        return@collect
                    }
                    val parsedLines = lyricsRepository.parseLyrics(song.lyrics)
                    parsedLyricsState.value = ParsedLyricsCache(
                        songId = song.id,
                        rawLyrics = song.lyrics,
                        lines = parsedLines,
                        hasSyncedLyrics = lyricsRepository.isSyncedLyrics(parsedLines)
                    )
                }
        }

        viewModelScope.launch {
            playbackController.snapshot
                .map { it.currentSong?.id }
                .distinctUntilChanged()
                .filterNotNull()
                .collect { songId ->
                    val isPrivate = runCatching {
                        settingsRepository.privateListeningEnabled.first()
                    }.getOrDefault(false)
                    if (!isPrivate) {
                        playerRepository.recordRecentSong(songId)
                    }
                }
        }
        // 3. Đồng bộ trạng thái "Đang nghe" lên Tab Bạn bè (chỉ ghi khi đổi bài / play-pause / private, không ghi theo tick 350ms)
        @OptIn(FlowPreview::class)
        viewModelScope.launch {
            val uidFlow = accessControlManager.currentUser.map { it?.uid }.distinctUntilChanged()
            val privateFlow = settingsRepository.privateListeningEnabled.distinctUntilChanged()
            combine(playbackController.snapshot, privateFlow, uidFlow) { snap, isPrivate, uid ->
                if (uid.isNullOrBlank()) {
                    null
                } else {
                    val song = snap.currentSong
                    if (song != null && snap.isPlaying && !snap.isDemoAdPlaying && !isPrivate) {
                        ListeningPresenceKey(
                            uid = uid,
                            songId = song.id,
                            songTitle = song.title,
                            artistName = song.artistName.ifBlank { appLocaleManager.getString(R.string.common_artist) },
                            isPrivate = false
                        )
                    } else {
                        ListeningPresenceKey(
                            uid = uid,
                            songId = null,
                            songTitle = null,
                            artistName = null,
                            isPrivate = isPrivate
                        )
                    }
                }
            }
                .distinctUntilChanged()
                .debounce(400L)
                .filterNotNull()
                .collect { presence ->
                    // Tránh ghi bản ghi rỗng thừa mỗi lần vừa mở app nếu chưa hề phát bài nào trong phiên.
                    if (presence.songId == null && !hasPublishedPlayingPresence) {
                        return@collect
                    }
                    hasPublishedPlayingPresence = presence.songId != null
                    playerRepository.syncListeningPresence(
                        isPrivateListening = presence.isPrivate,
                        songId = presence.songId,
                        songTitle = presence.songTitle,
                        artistName = presence.artistName
                    )
                }
        }

        // 4. Ghi nhận Music DNA khi nghe thực tế >= 30 giây (mỗi lượt nghe ghi 1 lần, tái sử dụng cờ isPrivate)
        viewModelScope.launch {
            val privateFlow = settingsRepository.privateListeningEnabled.distinctUntilChanged()
            combine(playbackController.snapshot, privateFlow) { snap, isPrivate ->
                val song = snap.currentSong
                val playKey = if (song != null) "${song.id}_${snap.currentIndex}" else null
                if (song != null &&
                    playKey != null &&
                    snap.isPlaying &&
                    !snap.isDemoAdPlaying &&
                    !isPrivate &&
                    snap.currentPositionMs >= 30_000L
                ) {
                    ValidPlayMilestone(
                        playKey = playKey,
                        song = song,
                        positionMs = snap.currentPositionMs,
                        isPrivate = false
                    )
                } else {
                    null
                }
            }
                .filterNotNull()
                .distinctUntilChangedBy { it.playKey }
                .collect { milestone ->
                    if (lastRecordedPlayKey == milestone.playKey) return@collect
                    lastRecordedPlayKey = milestone.playKey
                    musicDnaRepository.recordValidPlayIfEligible(
                        songId = milestone.song.id,
                        artistName = milestone.song.artistName.ifBlank { appLocaleManager.getString(R.string.common_artist) },
                        genre = milestone.song.genre.ifBlank { "V-Pop" },
                        actualPlayedMs = milestone.positionMs,
                        knownPrivateListening = milestone.isPrivate
                    )
                }
        }
    }

    fun playSong(
        song: Song,
        queue: List<Song> = listOf(song),
        sourceTitle: String = ""
    ) {
        playbackController.playSong(song = song, queue = queue, sourceTitle = sourceTitle)
    }

    fun playQueue(
        songs: List<Song>,
        startSong: Song? = null,
        sourceTitle: String = ""
    ) {
        if (songs.isEmpty()) return
        val targetSong = startSong ?: songs.first()
        playbackController.playSong(song = targetSong, queue = songs, sourceTitle = sourceTitle)
    }

    suspend fun resolveSongsByIds(songIds: List<String>): List<Song> =
        songIds.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .mapNotNull { id -> playerRepository.getSongById(id).getOrNull() }

    fun playSongById(
        songId: String,
        sourceTitle: String = "",
        startPositionMs: Long = 0L,
        autoPlay: Boolean = true
    ) {
        val cleanId = songId.trim()
        if (cleanId.isEmpty()) return
        viewModelScope.launch {
            playerRepository.getSongById(cleanId)
                .onSuccess { song ->
                    playbackController.playSong(song = song, queue = listOf(song), sourceTitle = sourceTitle)
                    if (startPositionMs > 0L) {
                        playbackController.seekTo(startPositionMs)
                    }
                    if (!autoPlay && playbackController.snapshot.value.isPlaying) {
                        playbackController.togglePlayPause()
                    }
                }
                .onFailure { err ->
                    _events.tryEmit(
                        PlayerUiEvent.ShowMessage(
                            err.localizedMessage ?: "Không thể phát bài hát này lúc này."
                        )
                    )
                }
        }
    }

    internal suspend fun getLiveJamCover(id: String): String =
        playerRepository.getSongById(id).getOrNull()?.coverUrl.orEmpty()

    internal suspend fun loadLiveJamSong(id: String, title: String, position: () -> Long): Boolean {
        val song = playerRepository.getSongById(id).getOrNull()
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        if (song == null) return false
        playbackController.loadLiveJamSong(song, title, position(), play = true)
        return true
    }

    fun playSongIds(
        songIds: List<String>,
        sourceTitle: String = ""
    ) {
        viewModelScope.launch {
            val songs = resolveSongsByIds(songIds)
            if (songs.isEmpty()) {
                _events.tryEmit(PlayerUiEvent.ShowMessage("Không tìm thấy bài hát khả dụng để phát."))
                return@launch
            }
            playbackController.playSong(song = songs.first(), queue = songs, sourceTitle = sourceTitle)
        }
    }

    fun savePlaylistFromSongIds(
        name: String,
        description: String,
        songIds: List<String>,
        accessChoice: PlaylistAccessChange
    ) {
        val cleanIds = songIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanIds.isEmpty()) {
            _events.tryEmit(PlayerUiEvent.ShowMessage("Chưa có bài hát nào để lưu thành playlist."))
            return
        }
        viewModelScope.launch {
            val resolved = resolveSongsByIds(cleanIds)
            val fallbackCover = resolved.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl.orEmpty()
            playerRepository.createPlaylistFromQueue(
                name = name.ifBlank { "Blend Playlist" },
                description = description,
                accessChoice = accessChoice,
                songIds = cleanIds,
                fallbackCoverUrl = fallbackCover
            ).onSuccess { playlist ->
                _events.tryEmit(
                    PlayerUiEvent.ShowMessage(
                        appLocaleManager.getString(
                            R.string.player_queue_saved_msg,
                            playlist.songIds.size,
                            playlist.name
                        )
                    )
                )
                loadUserPlaylists()
            }.onFailure { err ->
                _events.tryEmit(
                    PlayerUiEvent.ShowMessage(
                        appLocaleManager.getString(R.string.player_queue_save_err)
                    )
                )
            }
        }
    }

    fun togglePlayPause() {
        playbackController.togglePlayPause()
    }

    fun refreshAudioOutputDevice() {
        audioOutputManager.refreshCurrentDevice()
    }

    fun openAudioOutputPicker(context: Context) {
        val result = audioOutputManager.openSystemOutputPicker(context)
        if (result is AudioOutputPickerLaunchResult.Failed) {
            _events.tryEmit(PlayerUiEvent.ShowMessage(result.message))
        }
    }

    fun seekTo(positionMs: Long) {
        playbackController.seekTo(positionMs)
    }

    fun skipNext() {
        val current = uiState.value
        val activeSong = current.currentSong
        if (activeSong != null && current.currentPositionMs in 1L..EARLY_SKIP_THRESHOLD_MS) {
            playlistSyncCoordinator?.notifySongSkippedEarly(activeSong.id)
        }
        playbackController.skipNext()
    }

    fun skipPrevious() {
        playbackController.skipPrevious()
    }

    fun toggleShuffle() {
        playbackController.toggleShuffle()
    }

    fun cycleRepeatMode() {
        playbackController.cycleRepeatMode()
    }

    fun setAudioQuality(quality: AudioQuality) {
        val currentSong = uiState.value.currentSong
        if (currentSong != null && quality !in currentSong.availableAudioQualities()) {
            _events.tryEmit(
                PlayerUiEvent.ShowMessage(
                    appLocaleManager.getString(
                        R.string.player_quality_unavailable,
                        appLocaleManager.getString(quality.labelRes)
                    )
                )
            )
            return
        }
        val permission = accessControlManager.checkAudioQuality(quality, emitDenialEvent = true)
        if (permission is PermissionCheckResult.Denied) {
            _events.tryEmit(PlayerUiEvent.ShowMessage(permission.localizedWith(appLocaleManager).message))
            return
        }
        playbackController.setAudioQuality(quality)
        viewModelScope.launch {
            settingsRepository.setAudioQuality(quality)
        }
        val resolvedQuality = currentSong?.resolveEffectiveQuality(quality, uiState.value.dataSaverEnabled)
            ?: AudioQuality.effectiveStreamQuality(quality, uiState.value.dataSaverEnabled)
        val suffix = if (uiState.value.dataSaverEnabled && quality != AudioQuality.NORMAL) {
            appLocaleManager.getString(
                R.string.player_data_saver_limit_suffix,
                appLocaleManager.getString(resolvedQuality.labelRes)
            )
        } else {
            ""
        }
        _events.tryEmit(
            PlayerUiEvent.ShowMessage(
                appLocaleManager.getString(
                    R.string.player_quality_changed,
                    appLocaleManager.getString(quality.labelRes),
                    suffix
                )
            )
        )
    }

    fun selectSleepTimerPreset(preset: SleepTimerPreset) {
        sleepTimerManager.selectPreset(preset)
        playbackController.refreshPreparedNextTrack()
        val persistedEndMs = when (preset) {
            SleepTimerPreset.FIFTEEN_MINUTES -> System.currentTimeMillis() + 15 * 60_000L
            SleepTimerPreset.THIRTY_MINUTES -> System.currentTimeMillis() + 30 * 60_000L
            SleepTimerPreset.FORTY_FIVE_MINUTES -> System.currentTimeMillis() + 45 * 60_000L
            SleepTimerPreset.SIXTY_MINUTES -> System.currentTimeMillis() + 60 * 60_000L
            SleepTimerPreset.END_OF_SONG,
            SleepTimerPreset.OFF -> null
        }
        viewModelScope.launch {
            settingsRepository.updatePlayerPreferences { it.copy(sleepTimerEndMs = persistedEndMs) }
        }
        val message = when (preset) {
            SleepTimerPreset.OFF -> appLocaleManager.getString(R.string.player_timer_off_msg)
            SleepTimerPreset.END_OF_SONG -> appLocaleManager.getString(R.string.player_timer_end_of_song_msg)
            else -> appLocaleManager.getString(
                R.string.player_timer_set_msg,
                appLocaleManager.getString(preset.labelRes)
            )
        }
        _events.tryEmit(PlayerUiEvent.ShowMessage(message))
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        audioEngineHost.equalizerController.setEnabled(enabled)
        viewModelScope.launch {
            settingsRepository.updatePlayerPreferences { it.copy(equalizerEnabled = enabled) }
        }
    }

    fun selectEqualizerPreset(presetName: String) {
        audioEngineHost.equalizerController.selectPreset(presetName)
        val encoded = audioEngineHost.equalizerController.encodeCurrentBandsJson()
        val enabled = audioEngineHost.equalizerController.state.value.enabled
        viewModelScope.launch {
            settingsRepository.updatePlayerPreferences {
                it.copy(equalizerEnabled = enabled, eqPreset = presetName, eqBandsJson = encoded)
            }
        }
    }

    fun setEqualizerBandLevel(bandIndex: Int, levelMb: Int) {
        audioEngineHost.equalizerController.setBandLevel(bandIndex, levelMb)
        val state = audioEngineHost.equalizerController.state.value
        val encoded = audioEngineHost.equalizerController.encodeCurrentBandsJson()
        viewModelScope.launch {
            settingsRepository.updatePlayerPreferences {
                it.copy(equalizerEnabled = state.enabled, eqPreset = state.presetName, eqBandsJson = encoded)
            }
        }
    }

    fun resetEqualizerFlat() {
        audioEngineHost.equalizerController.resetToFlat()
        val encoded = audioEngineHost.equalizerController.encodeCurrentBandsJson()
        viewModelScope.launch {
            settingsRepository.updatePlayerPreferences {
                it.copy(eqPreset = ntu.ntth.grandsoniq.core.audio.EqualizerController.PRESET_FLAT, eqBandsJson = encoded)
            }
        }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, 12)
        val gapless = audioEngineHost.crossfadeController.config.value.gaplessEnabled
        audioEngineHost.crossfadeController.updateSettings(clamped, gapless)
        playbackController.refreshPreparedNextTrack()
        viewModelScope.launch {
            settingsRepository.updatePlayerPreferences { it.copy(crossfadeSeconds = clamped) }
        }
    }

    fun setGaplessEnabled(enabled: Boolean) {
        val cfSeconds = audioEngineHost.crossfadeController.config.value.crossfadeSeconds
        audioEngineHost.crossfadeController.updateSettings(cfSeconds, enabled)
        playbackController.refreshPreparedNextTrack()
        viewModelScope.launch {
            settingsRepository.updatePlayerPreferences { it.copy(gaplessEnabled = enabled) }
        }
    }

    fun setReplayGainEnabled(enabled: Boolean) {
        audioEngineHost.replayGainController.setEnabled(enabled)
        audioEngineHost.refreshVolumeScale()
        viewModelScope.launch {
            settingsRepository.updatePlayerPreferences { it.copy(replayGainEnabled = enabled) }
        }
    }

    fun toggleFavorite(targetSong: Song? = null) {
        val permission = accessControlManager.check(AppPermission.MANAGE_PERSONAL_LIBRARY, emitDenialEvent = true)
        if (permission is PermissionCheckResult.Denied) {
            _events.tryEmit(PlayerUiEvent.ShowMessage(permission.localizedWith(appLocaleManager).message))
            return
        }
        val song = targetSong ?: uiState.value.currentSong ?: return
        val currentlyFavorite = song.id in uiState.value.favoriteSongIds
        val optimisticNext = !currentlyFavorite

        localFavoriteOverrides.update { it + (song.id to optimisticNext) }

        viewModelScope.launch {
            playerRepository.toggleFavoriteSong(song.id)
                .onSuccess { confirmed ->
                    localFavoriteOverrides.update { it - song.id }
                    val msg = if (confirmed) {
                        appLocaleManager.getString(R.string.player_fav_added, song.title)
                    } else {
                        appLocaleManager.getString(R.string.player_fav_removed, song.title)
                    }
                    _events.tryEmit(PlayerUiEvent.ShowMessage(msg))
                }
                .onFailure {
                    // Giữ trải nghiệm mượt nếu thiết bị offline / chưa mở quyền ghi Firestore, vẫn báo nhẹ cho user
                    _events.tryEmit(
                        PlayerUiEvent.ShowMessage(
                            appLocaleManager.getString(
                                if (optimisticNext) R.string.player_local_fav_added else R.string.player_local_fav_removed
                            )
                        )
                    )
                }
        }
    }

    fun loadArtistsForSong(song: Song, forceRefresh: Boolean = false) {
        val currentCache = songArtistsState.value
        if (!forceRefresh && currentCache.songId == song.id && (currentCache.isLoading || (currentCache.isLoaded && currentCache.artistCredits.isNotEmpty()))) {
            return
        }
        val fallbackArtists = if (currentCache.songId == song.id && currentCache.artists.isNotEmpty()) {
            currentCache.artists
        } else {
            PlayerRepositoryImpl.mergeResolvedArtists(song, emptyMap())
        }
        val fallbackCredits = if (currentCache.songId == song.id && currentCache.artistCredits.isNotEmpty()) {
            currentCache.artistCredits
        } else {
            song.resolvedArtistCredits()
        }
        songArtistsState.value = SongArtistsCache(
            songId = song.id,
            artists = fallbackArtists,
            artistCredits = fallbackCredits,
            publisher = currentCache.takeIf { it.songId == song.id }?.publisher ?: song.publisher,
            isLoading = true,
            isLoaded = false
        )
        loadArtistsJob?.cancel()
        loadArtistsJob = viewModelScope.launch {
            playerRepository.getCreditsForSong(song, forceRefresh = forceRefresh)
                .onSuccess { credits ->
                    if (songArtistsState.value.songId == song.id) {
                        songArtistsState.value = SongArtistsCache(
                            songId = song.id,
                            artists = credits.artists,
                            artistCredits = credits.artistCredits,
                            publisher = credits.publisher ?: song.publisher,
                            isLoading = false,
                            isLoaded = true
                        )
                    }
                }
                .onFailure {
                    if (songArtistsState.value.songId == song.id) {
                        songArtistsState.value = songArtistsState.value.copy(
                            isLoading = false,
                            isLoaded = false
                        )
                    }
                }
        }
    }

    fun openCreditsSheetForSong(song: Song) {
        val existingCurrent = songArtistsState.value
        val fallbackArtists = if (existingCurrent.songId == song.id && existingCurrent.artists.isNotEmpty()) {
            existingCurrent.artists
        } else {
            PlayerRepositoryImpl.mergeResolvedArtists(song, emptyMap())
        }
        val fallbackCredits = if (existingCurrent.songId == song.id && existingCurrent.artistCredits.isNotEmpty()) {
            existingCurrent.artistCredits
        } else {
            song.resolvedArtistCredits()
        }
        _inspectedCredits.value = InspectedSongCreditsState(
            song = song,
            artists = fallbackArtists,
            artistCredits = fallbackCredits,
            publisher = existingCurrent.takeIf { it.songId == song.id }?.publisher ?: song.publisher,
            isLoading = true
        )
        loadInspectedCreditsJob?.cancel()
        loadInspectedCreditsJob = viewModelScope.launch {
            playerRepository.getCreditsForSong(song)
                .onSuccess { credits ->
                    if (_inspectedCredits.value.song?.id == song.id) {
                        _inspectedCredits.value = InspectedSongCreditsState(
                            song = song,
                            artists = credits.artists,
                            artistCredits = credits.artistCredits,
                            publisher = credits.publisher ?: song.publisher,
                            isLoading = false
                        )
                    }
                }
                .onFailure {
                    if (_inspectedCredits.value.song?.id == song.id) {
                        _inspectedCredits.value = _inspectedCredits.value.copy(isLoading = false)
                    }
                }
        }
    }

    fun openSongInfo(song: Song) {
        val existingCurrent = songArtistsState.value
        val fallbackArtists = if (existingCurrent.songId == song.id && existingCurrent.artists.isNotEmpty()) {
            existingCurrent.artists
        } else {
            PlayerRepositoryImpl.mergeResolvedArtists(song, emptyMap())
        }
        val fallbackCredits = if (existingCurrent.songId == song.id && existingCurrent.artistCredits.isNotEmpty()) {
            existingCurrent.artistCredits
        } else {
            song.resolvedArtistCredits()
        }
        _inspectedSongInfo.value = InspectedSongCreditsState(
            song = song,
            artists = fallbackArtists,
            artistCredits = fallbackCredits,
            publisher = existingCurrent.takeIf { it.songId == song.id }?.publisher ?: song.publisher,
            isLoading = true
        )
        loadInspectedSongInfoJob?.cancel()
        loadInspectedSongInfoJob = viewModelScope.launch {
            playerRepository.getCreditsForSong(song)
                .onSuccess { credits ->
                    if (_inspectedSongInfo.value.song?.id == song.id) {
                        _inspectedSongInfo.value = InspectedSongCreditsState(
                            song = song,
                            artists = credits.artists,
                            artistCredits = credits.artistCredits,
                            publisher = credits.publisher ?: song.publisher,
                            isLoading = false
                        )
                    }
                }
                .onFailure {
                    if (_inspectedSongInfo.value.song?.id == song.id) {
                        _inspectedSongInfo.value = _inspectedSongInfo.value.copy(isLoading = false)
                    }
                }
        }
    }

    fun closeSongInfo() {
        loadInspectedSongInfoJob?.cancel()
        _inspectedSongInfo.value = InspectedSongCreditsState()
    }

    fun closeCreditsSheetForSong() {
        loadInspectedCreditsJob?.cancel()
        _inspectedCredits.value = InspectedSongCreditsState()
    }

    fun toggleFollowArtist(artist: Artist) {
        if (artist.id.isBlank()) {
            _events.tryEmit(PlayerUiEvent.ShowMessage(appLocaleManager.getString(R.string.player_artist_no_profile)))
            return
        }
        val permission = accessControlManager.check(AppPermission.SOCIAL_INTERACT, emitDenialEvent = true)
        if (permission is PermissionCheckResult.Denied) {
            _events.tryEmit(PlayerUiEvent.ShowMessage(permission.localizedWith(appLocaleManager).message))
            return
        }
        val currentlyFollowing = artist.id in uiState.value.followingArtistIds
        val optimisticNext = !currentlyFollowing
        localFollowOverrides.update { it + (artist.id to optimisticNext) }

        viewModelScope.launch {
            playerRepository.toggleFollowArtist(artist.id)
                .onSuccess { confirmed ->
                    localFollowOverrides.update { it - artist.id }
                    val msg = if (confirmed) {
                        appLocaleManager.getString(R.string.artist_followed_msg, artist.name)
                    } else {
                        appLocaleManager.getString(R.string.artist_unfollowed_msg, artist.name)
                    }
                    _events.tryEmit(PlayerUiEvent.ShowMessage(msg))
                }
                .onFailure { error ->
                    localFollowOverrides.update { it - artist.id }
                    _events.tryEmit(
                        PlayerUiEvent.ShowMessage(
                            error.message ?: appLocaleManager.getString(R.string.artist_follow_failed_msg)
                        )
                    )
                }
        }
    }

    fun toggleFollowPublisher(publisher: Publisher) {
        if (publisher.id.isBlank()) return
        val permission = accessControlManager.check(AppPermission.SOCIAL_INTERACT, emitDenialEvent = true)
        if (permission is PermissionCheckResult.Denied) {
            _events.tryEmit(PlayerUiEvent.ShowMessage(permission.localizedWith(appLocaleManager).message))
            return
        }
        val currentlyFollowing = publisher.id in uiState.value.followingPublisherIds
        val optimisticNext = !currentlyFollowing
        localPublisherFollowOverrides.update { it + (publisher.id to optimisticNext) }

        viewModelScope.launch {
            playerRepository.toggleFollowPublisher(publisher.id)
                .onSuccess { confirmed ->
                    localPublisherFollowOverrides.update { it - publisher.id }
                    val msg = if (confirmed) {
                        appLocaleManager.getString(R.string.publisher_followed_msg, publisher.name)
                    } else {
                        appLocaleManager.getString(R.string.publisher_unfollowed_msg, publisher.name)
                    }
                    _events.tryEmit(PlayerUiEvent.ShowMessage(msg))
                }
                .onFailure { error ->
                    localPublisherFollowOverrides.update { it - publisher.id }
                    _events.tryEmit(
                        PlayerUiEvent.ShowMessage(
                            error.message ?: appLocaleManager.getString(R.string.publisher_follow_failed_msg)
                        )
                    )
                }
        }
    }

    fun addToQueue(song: Song) {
        when (playbackController.enqueueSong(song)) {
            QueueAddResult.ADDED_TO_QUEUE ->
                _events.tryEmit(PlayerUiEvent.ShowMessage(appLocaleManager.getString(R.string.queue_added)))
            QueueAddResult.STARTED_PLAYBACK ->
                _events.tryEmit(PlayerUiEvent.ShowMessage(appLocaleManager.getString(R.string.queue_started_playback, song.title)))
            QueueAddResult.ALREADY_IN_QUEUE ->
                _events.tryEmit(PlayerUiEvent.ShowMessage(appLocaleManager.getString(R.string.queue_already_in_queue, song.title)))
        }
    }

    fun playNextInQueue(song: Song) {
        playbackController.playNextInQueue(song)
        _events.tryEmit(PlayerUiEvent.ShowMessage(appLocaleManager.getString(R.string.player_play_next_msg, song.title)))
    }

    fun downloadSong(targetSong: Song? = null) {
        val song = targetSong ?: uiState.value.currentSong ?: return
        if (song.id in offlineRepository.downloadingSongIds.value) {
            _events.tryEmit(PlayerUiEvent.ShowMessage(appLocaleManager.getString(R.string.player_song_downloading_msg, song.title)))
            return
        }
        viewModelScope.launch {
            _events.tryEmit(PlayerUiEvent.ShowMessage(appLocaleManager.getString(R.string.player_song_downloading_start, song.title)))
            offlineRepository.downloadSong(song)
                .onSuccess {
                    _events.tryEmit(PlayerUiEvent.ShowMessage(appLocaleManager.getString(R.string.player_song_download_done, song.title)))
                }
                .onFailure { error ->
                    _events.tryEmit(
                        PlayerUiEvent.ShowMessage(
                            error.message ?: appLocaleManager.getString(R.string.player_song_download_err)
                        )
                    )
                }
        }
    }

    fun deleteDownloadedSong(targetSong: Song? = null) {
        val song = targetSong ?: uiState.value.currentSong ?: return
        viewModelScope.launch {
            runCatching {
                offlineRepository.deleteDownloadedSong(song.id)
            }
                .onSuccess {
                    _events.tryEmit(PlayerUiEvent.ShowMessage(appLocaleManager.getString(R.string.player_song_download_deleted, song.title)))
                }
                .onFailure { error ->
                    _events.tryEmit(
                        PlayerUiEvent.ShowMessage(
                            error.message ?: appLocaleManager.getString(R.string.player_song_download_delete_err)
                        )
                    )
                }
        }
    }

    fun removeFromQueue(index: Int) {
        playbackController.removeFromQueue(index)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val permission = accessControlManager.check(AppPermission.REORDER_QUEUE, emitDenialEvent = true)
        if (permission is PermissionCheckResult.Denied) return
        playbackController.moveQueueItem(fromIndex, toIndex)
    }

    fun requestQueueReorderAccess() {
        accessControlManager.check(AppPermission.REORDER_QUEUE, emitDenialEvent = true)
    }

    fun setAutoplayEnabled(enabled: Boolean) {
        playbackController.setAutoplayEnabled(enabled)
        viewModelScope.launch {
            settingsRepository.updatePlayerPreferences { it.copy(autoplayEnabled = enabled) }
        }
        _events.tryEmit(
            PlayerUiEvent.ShowMessage(
                appLocaleManager.getString(
                    if (enabled) R.string.player_autoplay_on else R.string.player_autoplay_off
                )
            )
        )
    }

    fun saveQueueAsPlaylist(name: String, description: String, accessChoice: PlaylistAccessChange, onSaved: () -> Unit) {
        if (savingQueue.value) return
        val currentQueue = uiState.value.queue.filter { it.id !in uiState.value.autoplaySongIds }
        if (currentQueue.isEmpty()) {
            _events.tryEmit(PlayerUiEvent.ShowMessage(appLocaleManager.getString(R.string.player_queue_empty_msg)))
            return
        }
        val coverUrl = uiState.value.currentSong?.coverUrl?.takeIf { it.isNotBlank() }
            ?: currentQueue.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl.orEmpty()
        savingQueue.value = true
        viewModelScope.launch {
            try {
                playerRepository.createPlaylistFromQueue(
                    name = name,
                    description = description,
                    accessChoice = accessChoice,
                    songIds = currentQueue.map { it.id },
                    fallbackCoverUrl = coverUrl
                ).onSuccess { playlist ->
                    onSaved()
                    _events.tryEmit(
                        PlayerUiEvent.ShowMessage(
                            appLocaleManager.getString(
                                R.string.player_queue_saved_msg,
                                playlist.songIds.size,
                                playlist.name
                            )
                        )
                    )
                    loadUserPlaylists()
                }.onFailure { err ->
                    _events.tryEmit(
                        PlayerUiEvent.ShowMessage(
                            appLocaleManager.getString(R.string.player_queue_save_err)
                        )
                    )
                }
            } finally {
                savingQueue.value = false
            }
        }
    }

    fun playQueueAt(index: Int) {
        playbackController.playQueueAt(index)
    }

    fun loadUserPlaylists() {
        viewModelScope.launch {
            isLoadingPlaylistsState.value = true
            playerRepository.loadEditablePlaylists()
                .onSuccess { playlists ->
                    userPlaylistsState.value = playlists
                }
                .onFailure { error ->
                    _events.tryEmit(
                        PlayerUiEvent.ShowMessage(
                            error.message ?: appLocaleManager.getString(R.string.player_err_load_playlists)
                        )
                    )
                }
            isLoadingPlaylistsState.value = false
        }
    }

    fun addSongToPlaylist(playlist: Playlist, song: Song) {
        viewModelScope.launch {
            playerRepository.addSongToPlaylist(playlist.id, song.id)
                .onSuccess { added ->
                    val message = if (added) {
                        appLocaleManager.getString(R.string.player_playlist_song_added, song.title, playlist.name)
                    } else {
                        appLocaleManager.getString(R.string.player_playlist_song_exists, song.title, playlist.name)
                    }
                    _events.tryEmit(PlayerUiEvent.ShowMessage(message))
                }
                .onFailure { error ->
                    _events.tryEmit(
                        PlayerUiEvent.ShowMessage(
                            error.message ?: appLocaleManager.getString(R.string.player_err_add_to_playlist)
                        )
                    )
                }
        }
    }

    fun shareSong(song: Song? = null) {
        val target = song ?: uiState.value.currentSong ?: return
        val shareText = GrandSoniqShareLinks.songShareText(
            context = appLocaleManager.localizedContext(),
            title = target.title,
            artistName = target.artistName,
            songId = target.id
        )
        _events.tryEmit(PlayerUiEvent.ShareSong(shareText))
    }

    fun playSongById(songId: String) {
        val cleanId = songId.trim()
        if (cleanId.isBlank()) return
        if (playbackController.continueIfCurrentSong(cleanId)) {
            refreshCurrentSongDetails(cleanId)
            return
        }
        viewModelScope.launch {
            playerRepository.getSongById(cleanId)
                .onSuccess { song -> playSong(song) }
                .onFailure { err ->
                    _events.tryEmit(
                        PlayerUiEvent.ShowMessage(
                            err.localizedMessage ?: appLocaleManager.getString(R.string.player_err_song_missing)
                        )
                    )
                }
        }
    }

    fun refreshCurrentSongDetails(songId: String) {
        viewModelScope.launch {
            playerRepository.getSongById(songId).onSuccess { freshSong ->
                if (freshSong.lyrics.isNotBlank()) {
                    val parsed = lyricsRepository.parseLyrics(freshSong.lyrics)
                    if (uiState.value.currentSong?.id == freshSong.id) {
                        parsedLyricsState.value = ParsedLyricsCache(
                            songId = freshSong.id,
                            rawLyrics = freshSong.lyrics,
                            lines = parsed,
                            hasSyncedLyrics = lyricsRepository.isSyncedLyrics(parsed)
                        )
                    }
                }
                if (uiState.value.currentSong?.id == freshSong.id &&
                    (freshSong.publisher != null || freshSong.resolvedArtistIds().isNotEmpty())
                ) {
                    val existing = songArtistsState.value
                    val needsRefresh = existing.songId != freshSong.id ||
                        (existing.publisher == null && freshSong.publisher != null) ||
                        existing.artists.size != freshSong.resolvedArtistIds().size ||
                        (existing.artists.all { it.id.isBlank() } && freshSong.resolvedArtistIds().isNotEmpty())
                    if (needsRefresh) {
                        songArtistsState.value = SongArtistsCache()
                        loadArtistsForSong(freshSong, forceRefresh = true)
                    }
                }
            }
        }
    }

    fun clearError() {
        playbackController.clearError()
    }
}
