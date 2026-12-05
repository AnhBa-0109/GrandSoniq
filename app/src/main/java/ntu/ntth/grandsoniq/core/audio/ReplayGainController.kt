package ntu.ntth.grandsoniq.core.audio

import android.media.audiofx.LoudnessEnhancer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow

data class ReplayGainAdjustment(
    val sourceGainDb: Float,
    val appliedGainDb: Float,
    val volumeScale: Float,
    val loudnessBoostMb: Int
)

data class ReplayGainState(
    val enabled: Boolean = true,
    val currentTrackGainDb: Float? = null,
    val appliedVolumeScale: Float = 1f,
    val appliedBoostMb: Int = 0
)

/**
 * Bộ tính toán & chuẩn hóa âm lượng ReplayGain nhằm tránh chênh lệch âm lượng đột ngột giữa các bài hát.
 */
object ReplayGainCalculator {
    private const val MIN_GAIN_DB = -18f
    private const val MAX_BOOST_DB = 6f
    private const val MIN_VOLUME_SCALE = 0.1f

    private val dbRegex = Regex("""([+-]?\d+(?:[.,]\d+)?)\s*dB""", RegexOption.IGNORE_CASE)

    fun parseGainDb(rawValue: String?): Float? {
        if (rawValue.isNullOrBlank()) return null
        val match = dbRegex.find(rawValue.trim())?.groupValues?.getOrNull(1)
            ?: rawValue.trim()
        return match.replace(',', '.').toFloatOrNull()?.coerceIn(MIN_GAIN_DB, 18f)
    }

    fun parsePeak(rawValue: String?): Float? {
        if (rawValue.isNullOrBlank()) return null
        val parsed = rawValue.trim().replace(',', '.').toFloatOrNull() ?: return null
        return parsed.takeIf { it > 0f && it <= 2f }
    }

    /**
     * Tính hệ số [volumeScale] (giảm cho bài quá to) và [loudnessBoostMb] (nâng nhẹ bài quá nhỏ, có kẹp peak).
     */
    fun computeAdjustment(
        trackGainDb: Float?,
        trackPeak: Float? = null,
        enabled: Boolean = true
    ): ReplayGainAdjustment {
        if (!enabled || trackGainDb == null) {
            return ReplayGainAdjustment(
                sourceGainDb = trackGainDb ?: 0f,
                appliedGainDb = 0f,
                volumeScale = 1f,
                loudnessBoostMb = 0
            )
        }

        val maxSafeDbByPeak = if (trackPeak != null && trackPeak > 0f) {
            (-20f * log10(trackPeak)).coerceAtLeast(MIN_GAIN_DB)
        } else {
            MAX_BOOST_DB
        }

        val clampedDb = trackGainDb
            .coerceIn(MIN_GAIN_DB, minOf(MAX_BOOST_DB, maxSafeDbByPeak))

        return if (clampedDb <= 0f) {
            val scale = 10f.pow(clampedDb / 20f).coerceIn(MIN_VOLUME_SCALE, 1f)
            ReplayGainAdjustment(
                sourceGainDb = trackGainDb,
                appliedGainDb = clampedDb,
                volumeScale = scale,
                loudnessBoostMb = 0
            )
        } else {
            val boostMb = (clampedDb * 100f).toInt().coerceIn(0, (MAX_BOOST_DB * 100f).toInt())
            ReplayGainAdjustment(
                sourceGainDb = trackGainDb,
                appliedGainDb = clampedDb,
                volumeScale = 1f,
                loudnessBoostMb = boostMb
            )
        }
    }

    /**
     * Chuyển đổi độ lớn dB/Scale sang bước âm lượng mượt cho crossfade.
     */
    @Suppress("unused")
    internal fun dbToLinear(db: Float): Float =
        if (db <= -60f) 0f else kotlin.math.exp(db * ln(10f) / 20f)
}

@Singleton
class ReplayGainController @Inject constructor() {

    private val _state = MutableStateFlow(ReplayGainState())
    val state: StateFlow<ReplayGainState> = _state.asStateFlow()

    private var activeSessionId: Int = 0
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var latestPeak: Float? = null

    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        if (activeSessionId == audioSessionId && loudnessEnhancer != null) {
            recomputeAndApply()
            return
        }
        releaseHardware()
        activeSessionId = audioSessionId
        loudnessEnhancer = runCatching { LoudnessEnhancer(audioSessionId) }.getOrNull()
        recomputeAndApply()
    }

    fun setEnabled(enabled: Boolean) {
        _state.update { it.copy(enabled = enabled) }
        recomputeAndApply()
    }

    fun updateTrackGain(gainDb: Float?, peak: Float? = null) {
        latestPeak = peak
        _state.update { it.copy(currentTrackGainDb = gainDb) }
        recomputeAndApply()
    }

    fun resetTrackMetadata() {
        latestPeak = null
        _state.update { it.copy(currentTrackGainDb = null, appliedVolumeScale = 1f, appliedBoostMb = 0) }
        applyLoudnessMb(0)
    }

    fun currentVolumeScale(): Float = _state.value.appliedVolumeScale

    fun release() {
        releaseHardware()
        activeSessionId = 0
    }

    private fun recomputeAndApply() {
        val current = _state.value
        val adjustment = ReplayGainCalculator.computeAdjustment(
            trackGainDb = current.currentTrackGainDb,
            trackPeak = latestPeak,
            enabled = current.enabled
        )
        _state.update {
            it.copy(
                appliedVolumeScale = adjustment.volumeScale,
                appliedBoostMb = adjustment.loudnessBoostMb
            )
        }
        applyLoudnessMb(adjustment.loudnessBoostMb)
    }

    private fun applyLoudnessMb(boostMb: Int) {
        val enhancer = loudnessEnhancer ?: return
        runCatching {
            if (boostMb > 0 && _state.value.enabled) {
                enhancer.setTargetGain(boostMb)
                enhancer.enabled = true
            } else {
                enhancer.enabled = false
                enhancer.setTargetGain(0)
            }
        }
    }

    private fun releaseHardware() {
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
    }
}
