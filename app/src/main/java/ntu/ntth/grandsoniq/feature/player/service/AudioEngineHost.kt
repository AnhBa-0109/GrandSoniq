package ntu.ntth.grandsoniq.feature.player.service

import androidx.annotation.OptIn
import androidx.media3.common.Metadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import ntu.ntth.grandsoniq.core.audio.CrossfadeController
import ntu.ntth.grandsoniq.core.audio.EqualizerController
import ntu.ntth.grandsoniq.core.audio.ReplayGainCalculator
import ntu.ntth.grandsoniq.core.audio.ReplayGainController
import ntu.ntth.grandsoniq.core.model.Song
import javax.inject.Inject
import javax.inject.Singleton

data class PreparedCrossfadeTrack(
    val song: Song,
    val audioUrl: String
)

/**
 * Điều phối kết nối giữa [PlaybackService] (sở hữu ExoPlayer thật), [Media3PlaybackBridge] và các bộ xử lý DSP
 * ([EqualizerController], [ReplayGainController], [CrossfadeController]).
 */
@Singleton
class AudioEngineHost @Inject constructor(
    val equalizerController: EqualizerController,
    val replayGainController: ReplayGainController,
    val crossfadeController: CrossfadeController
) {
    interface ServiceCallbacks {
        fun onApplyVolumeScale(volumeScale: Float)
        fun onStartCrossfade(prepared: PreparedCrossfadeTrack)
        fun onCancelCrossfade()
    }

    private var callbacks: ServiceCallbacks? = null
    private var preparedCrossfadeTrack: PreparedCrossfadeTrack? = null
    private var crossfadeAttemptedForSongId: String? = null
    private var transitionListener: ((songId: String, positionMs: Long, durationMs: Long) -> Unit)? = null

    fun attachService(serviceCallbacks: ServiceCallbacks) {
        callbacks = serviceCallbacks
        serviceCallbacks.onApplyVolumeScale(replayGainController.currentVolumeScale())
    }

    fun detachService() {
        callbacks = null
        crossfadeController.setCrossfading(false)
    }

    fun setAutoTransitionListener(listener: ((songId: String, positionMs: Long, durationMs: Long) -> Unit)?) {
        transitionListener = listener
    }

    fun onTrackStarted(song: Song) {
        preparedCrossfadeTrack = null
        crossfadeAttemptedForSongId = null
        replayGainController.resetTrackMetadata()
        song.replayGainDb?.let { db ->
            replayGainController.updateTrackGain(gainDb = db, peak = null)
        }
        callbacks?.onApplyVolumeScale(replayGainController.currentVolumeScale())
    }

    fun onAudioSessionIdReady(audioSessionId: Int) {
        equalizerController.attachToAudioSession(audioSessionId)
        replayGainController.attachToAudioSession(audioSessionId)
        callbacks?.onApplyVolumeScale(replayGainController.currentVolumeScale())
    }

    @OptIn(UnstableApi::class)
    fun onTrackMetadata(metadata: Metadata) {
        var gainDb: Float? = null
        var peak: Float? = null

        for (i in 0 until metadata.length()) {
            val entry = metadata.get(i)
            when (entry) {
                is TextInformationFrame -> {
                    val key = (entry.description ?: entry.id).trim().uppercase()
                    val rawVal = entry.values.firstOrNull()
                    when {
                        key.contains("REPLAYGAIN_TRACK_GAIN") ||
                            (gainDb == null && key.contains("REPLAYGAIN_ALBUM_GAIN")) -> {
                            gainDb = ReplayGainCalculator.parseGainDb(rawVal) ?: gainDb
                        }
                        key.contains("REPLAYGAIN_TRACK_PEAK") ||
                            (peak == null && key.contains("REPLAYGAIN_ALBUM_PEAK")) -> {
                            peak = ReplayGainCalculator.parsePeak(rawVal) ?: peak
                        }
                    }
                }
                is VorbisComment -> {
                    val key = entry.key.trim().uppercase()
                    when {
                        key == "REPLAYGAIN_TRACK_GAIN" ||
                            (gainDb == null && key == "REPLAYGAIN_ALBUM_GAIN") -> {
                            gainDb = ReplayGainCalculator.parseGainDb(entry.value) ?: gainDb
                        }
                        key == "REPLAYGAIN_TRACK_PEAK" ||
                            (peak == null && key == "REPLAYGAIN_ALBUM_PEAK") -> {
                            peak = ReplayGainCalculator.parsePeak(entry.value) ?: peak
                        }
                    }
                }
            }
        }

        if (gainDb != null || peak != null) {
            replayGainController.updateTrackGain(gainDb = gainDb, peak = peak)
            if (!crossfadeController.config.value.isCrossfading) {
                callbacks?.onApplyVolumeScale(replayGainController.currentVolumeScale())
            }
        }
    }

    fun refreshVolumeScale() {
        if (!crossfadeController.config.value.isCrossfading) {
            callbacks?.onApplyVolumeScale(replayGainController.currentVolumeScale())
        }
    }

    fun setPreparedNextForCrossfade(song: Song, audioUrl: String) {
        preparedCrossfadeTrack = PreparedCrossfadeTrack(song, audioUrl)
    }

    fun clearPreparedNext() {
        preparedCrossfadeTrack = null
        cancelCrossfade()
    }

    fun onPlaybackProgress(activeSongId: String?, positionMs: Long, durationMs: Long) {
        val next = preparedCrossfadeTrack ?: return
        val cfg = crossfadeController.config.value
        if (cfg.crossfadeSeconds <= 0 || cfg.isCrossfading) return
        if (activeSongId.isNullOrBlank() || crossfadeAttemptedForSongId == activeSongId) return
        if (next.song.id == activeSongId) return

        val triggerMs = ntu.ntth.grandsoniq.core.audio.CrossfadeCurve.triggerPositionMs(
            durationMs = durationMs,
            crossfadeSeconds = cfg.crossfadeSeconds
        ) ?: return

        if (positionMs >= triggerMs) {
            crossfadeAttemptedForSongId = activeSongId
            callbacks?.onStartCrossfade(next)
        }
    }

    fun notifyCrossfadeCompleted(nextSongId: String, positionMs: Long, durationMs: Long) {
        preparedCrossfadeTrack = null
        crossfadeAttemptedForSongId = null
        transitionListener?.invoke(nextSongId, positionMs, durationMs)
    }

    fun cancelCrossfade() {
        callbacks?.onCancelCrossfade()
    }
}
