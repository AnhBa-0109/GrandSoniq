package ntu.ntth.grandsoniq.feature.player.service

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.audio.SleepTimerManager
import ntu.ntth.grandsoniq.core.audio.resolveAudioUrl
import ntu.ntth.grandsoniq.core.model.Song
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

data class PlaybackUiSnapshot(
    val currentSong: Song? = null,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isShuffle: Boolean = false,
    val progress: Float = 0f,
    val sourceTitle: String = "",
    val isBuffering: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val audioQuality: AudioQuality = AudioQuality.HIGH,
    val errorMessage: String? = null
)

/**
 * Bộ điều phối phát nhạc toàn ứng dụng: quản lý hàng đợi, trộn bài, lặp lại, tua và đồng bộ Media3.
 */
@Singleton
class PlaybackController internal constructor(
    private val mediaBridge: MediaPlaybackBridge,
    private val sleepTimerManager: SleepTimerManager,
    scope: CoroutineScope
) : MediaPlaybackBridge.Listener {

    @Inject
    constructor(
        mediaBridge: MediaPlaybackBridge,
        sleepTimerManager: SleepTimerManager
    ) : this(
        mediaBridge = mediaBridge,
        sleepTimerManager = sleepTimerManager,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    )

    private val _snapshot = MutableStateFlow(PlaybackUiSnapshot())
    val snapshot: StateFlow<PlaybackUiSnapshot> = _snapshot.asStateFlow()

    private var pendingSeekTargetMs: Long? = null
    private var pendingSeekDeadlineMs: Long = 0L

    init {
        mediaBridge.setListener(this)
        scope.launch {
            sleepTimerManager.timerElapsed.collect {
                pause()
            }
        }
    }

    fun playSong(
        song: Song,
        queue: List<Song> = listOf(song),
        sourceTitle: String = ""
    ) {
        val effectiveQueue = if (queue.any { it.id == song.id }) queue else listOf(song) + queue
        val index = effectiveQueue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        startTrackAt(
            queue = effectiveQueue,
            index = index,
            sourceTitle = sourceTitle.ifBlank { _snapshot.value.sourceTitle }
        )
    }

    fun playList(
        songs: List<Song>,
        shuffle: Boolean = false,
        sourceTitle: String = ""
    ) {
        if (songs.isEmpty()) return
        val playQueue = if (shuffle) songs.shuffled() else songs
        _snapshot.update { it.copy(isShuffle = shuffle) }
        startTrackAt(
            queue = playQueue,
            index = 0,
            sourceTitle = sourceTitle.ifBlank { _snapshot.value.sourceTitle }
        )
    }

    fun playQueueAt(index: Int) {
        val currentQueue = _snapshot.value.queue
        if (index !in currentQueue.indices) return
        startTrackAt(
            queue = currentQueue,
            index = index,
            sourceTitle = _snapshot.value.sourceTitle
        )
    }

    fun addToQueue(song: Song) {
        val current = _snapshot.value
        if (current.currentSong == null) {
            playSong(song)
            return
        }
        val updatedQueue = current.queue + song
        _snapshot.update { it.copy(queue = updatedQueue) }
    }

    fun playNextInQueue(song: Song) {
        val current = _snapshot.value
        if (current.currentSong == null || current.currentIndex !in current.queue.indices) {
            playSong(song)
            return
        }
        val updatedQueue = current.queue.toMutableList()
        val insertIndex = (current.currentIndex + 1).coerceAtMost(updatedQueue.size)
        updatedQueue.add(insertIndex, song)
        _snapshot.update { it.copy(queue = updatedQueue) }
    }

    fun removeFromQueue(index: Int) {
        val current = _snapshot.value
        if (index !in current.queue.indices) return
        val updatedQueue = current.queue.toMutableList().apply { removeAt(index) }
        if (updatedQueue.isEmpty()) {
            pendingSeekTargetMs = null
            mediaBridge.stop()
            _snapshot.value = PlaybackUiSnapshot(
                isShuffle = current.isShuffle,
                repeatMode = current.repeatMode,
                audioQuality = current.audioQuality
            )
            return
        }
        if (index == current.currentIndex) {
            val nextIdx = index.coerceAtMost(updatedQueue.lastIndex)
            startTrackAt(updatedQueue, nextIdx, current.sourceTitle)
        } else {
            val adjustedIndex = if (index < current.currentIndex) {
                current.currentIndex - 1
            } else {
                current.currentIndex
            }
            _snapshot.update { it.copy(queue = updatedQueue, currentIndex = adjustedIndex) }
        }
    }

    fun togglePlayPause() {
        val current = _snapshot.value
        val song = current.currentSong ?: return
        if (current.isPlaying) {
            pause()
            return
        }
        val url = song.resolveAudioUrl(current.audioQuality)
        if (url.isBlank()) {
            _snapshot.update {
                it.copy(
                    isPlaying = false,
                    errorMessage = MISSING_AUDIO_URL_MESSAGE
                )
            }
            return
        }
        _snapshot.update { it.copy(errorMessage = null) }
        if (current.errorMessage != null) {
            mediaBridge.loadAndPlay(song, url, startPositionMs = current.currentPositionMs, playWhenReady = true)
        } else {
            mediaBridge.play()
        }
    }

    fun pause() {
        mediaBridge.pause()
        _snapshot.update { it.copy(isPlaying = false, isBuffering = false) }
    }

    fun seekTo(positionMs: Long) {
        val current = _snapshot.value
        val duration = if (current.durationMs > 0L) {
            current.durationMs
        } else {
            (current.currentSong?.duration ?: 0L).coerceAtLeast(0L)
        }
        val clamped = if (duration > 0L) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
        pendingSeekTargetMs = clamped
        pendingSeekDeadlineMs = System.currentTimeMillis() + SEEK_SETTLE_WINDOW_MS
        _snapshot.update {
            it.copy(
                currentPositionMs = clamped,
                durationMs = duration,
                progress = computeProgress(clamped, duration)
            )
        }
        mediaBridge.seekTo(clamped)
    }

    fun toggleShuffle() {
        _snapshot.update { it.copy(isShuffle = !it.isShuffle) }
    }

    fun cycleRepeatMode() {
        _snapshot.update { current ->
            val nextMode = when (current.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            current.copy(repeatMode = nextMode)
        }
    }

    fun setAudioQuality(quality: AudioQuality) {
        val current = _snapshot.value
        if (current.audioQuality == quality) return
        _snapshot.update { it.copy(audioQuality = quality) }
        val activeSong = current.currentSong ?: return
        val newUrl = activeSong.resolveAudioUrl(quality)
        if (newUrl.isNotBlank()) {
            mediaBridge.loadAndPlay(
                song = activeSong,
                audioUrl = newUrl,
                startPositionMs = current.currentPositionMs,
                playWhenReady = current.isPlaying
            )
        }
    }

    fun skipNext() {
        val current = _snapshot.value
        val q = current.queue
        if (q.isEmpty()) return
        val nextIdx = if (current.isShuffle && q.size > 1) {
            q.indices.filter { it != current.currentIndex }.random()
        } else {
            (current.currentIndex + 1) % q.size
        }
        startTrackAt(q, nextIdx, current.sourceTitle)
    }

    fun skipPrevious() {
        val current = _snapshot.value
        val q = current.queue
        if (q.isEmpty()) return
        if (current.currentPositionMs > RESTART_THRESHOLD_MS) {
            seekTo(0L)
            return
        }
        val prevIdx = if (current.currentIndex - 1 < 0) q.lastIndex else current.currentIndex - 1
        startTrackAt(q, prevIdx, current.sourceTitle)
    }

    fun clearError() {
        _snapshot.update { it.copy(errorMessage = null) }
    }

    override fun onPlaybackStateChanged(
        isPlaying: Boolean,
        isBuffering: Boolean,
        currentPositionMs: Long,
        durationMs: Long
    ) {
        _snapshot.update { current ->
            val effectiveDuration = if (durationMs > 0L) durationMs else current.durationMs
            val effectivePosition = resolveEffectivePosition(currentPositionMs, current.currentPositionMs)
            current.copy(
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                currentPositionMs = effectivePosition,
                durationMs = effectiveDuration,
                progress = computeProgress(effectivePosition, effectiveDuration)
            )
        }
    }

    override fun onPositionTick(currentPositionMs: Long, durationMs: Long) {
        _snapshot.update { current ->
            val effectiveDuration = if (durationMs > 0L) durationMs else current.durationMs
            val effectivePosition = resolveEffectivePosition(currentPositionMs, current.currentPositionMs)
            current.copy(
                currentPositionMs = effectivePosition,
                durationMs = effectiveDuration,
                progress = computeProgress(effectivePosition, effectiveDuration)
            )
        }
    }

    override fun onTrackEnded() {
        pendingSeekTargetMs = null
        val wasStoppedBySleepTimer = sleepTimerManager.state.value.stopAfterCurrentSong
        sleepTimerManager.onSongEnded()
        if (wasStoppedBySleepTimer) {
            _snapshot.update { it.copy(isPlaying = false, isBuffering = false) }
            return
        }

        val current = _snapshot.value
        val q = current.queue
        if (q.isEmpty()) return

        when (current.repeatMode) {
            RepeatMode.ONE -> {
                startTrackAt(q, current.currentIndex.coerceIn(q.indices), current.sourceTitle)
            }
            RepeatMode.ALL -> {
                skipNext()
            }
            RepeatMode.OFF -> {
                if (current.currentIndex in 0 until q.lastIndex) {
                    val nextIdx = if (current.isShuffle && q.size > 1) {
                        q.indices.filter { it != current.currentIndex }.random()
                    } else {
                        current.currentIndex + 1
                    }
                    startTrackAt(q, nextIdx, current.sourceTitle)
                } else {
                    _snapshot.update {
                        it.copy(
                            isPlaying = false,
                            isBuffering = false,
                            currentPositionMs = 0L,
                            progress = 0f
                        )
                    }
                }
            }
        }
    }

    override fun onPlaybackError(message: String) {
        _snapshot.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                errorMessage = message
            )
        }
    }

    private fun startTrackAt(queue: List<Song>, index: Int, sourceTitle: String) {
        if (index !in queue.indices) return
        pendingSeekTargetMs = null
        val song = queue[index]
        val duration = song.duration.coerceAtLeast(0L)
        val url = song.resolveAudioUrl(_snapshot.value.audioQuality)

        if (url.isBlank()) {
            mediaBridge.stop()
            _snapshot.update {
                it.copy(
                    currentSong = song,
                    queue = queue,
                    currentIndex = index,
                    sourceTitle = sourceTitle,
                    isPlaying = false,
                    isBuffering = false,
                    currentPositionMs = 0L,
                    durationMs = duration,
                    progress = 0f,
                    errorMessage = MISSING_AUDIO_URL_MESSAGE
                )
            }
            return
        }

        _snapshot.update {
            it.copy(
                currentSong = song,
                queue = queue,
                currentIndex = index,
                sourceTitle = sourceTitle,
                isPlaying = true,
                isBuffering = true,
                currentPositionMs = 0L,
                durationMs = duration,
                progress = 0f,
                errorMessage = null
            )
        }
        mediaBridge.loadAndPlay(song = song, audioUrl = url, startPositionMs = 0L, playWhenReady = true)
    }

    private fun resolveEffectivePosition(reportedPositionMs: Long, fallbackPositionMs: Long): Long {
        val target = pendingSeekTargetMs ?: return reportedPositionMs
        if (abs(reportedPositionMs - target) <= SEEK_MATCH_TOLERANCE_MS ||
            System.currentTimeMillis() >= pendingSeekDeadlineMs
        ) {
            pendingSeekTargetMs = null
            return reportedPositionMs
        }
        return fallbackPositionMs
    }

    companion object {
        private const val RESTART_THRESHOLD_MS = 3_000L
        private const val SEEK_MATCH_TOLERANCE_MS = 1_500L
        private const val SEEK_SETTLE_WINDOW_MS = 1_200L
        internal const val MISSING_AUDIO_URL_MESSAGE = "Bài hát chưa có đường dẫn âm thanh hợp lệ."

        internal fun computeProgress(positionMs: Long, durationMs: Long): Float {
            if (durationMs <= 0L) return 0f
            return (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        }
    }
}
