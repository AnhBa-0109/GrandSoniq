package ntu.ntth.grandsoniq.core.audio

import android.media.audiofx.Equalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ntu.ntth.grandsoniq.core.database.mapper.SimpleJson
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class EqBand(
    val index: Int,
    val centerFreqHz: Int,
    val levelMb: Int,
    val minMb: Int,
    val maxMb: Int
)

data class EqualizerState(
    val enabled: Boolean = false,
    val presetName: String = EqualizerController.PRESET_FLAT,
    val bands: List<EqBand> = EqualizerController.defaultBandsForPreset(EqualizerController.PRESET_FLAT),
    val hardwareAttached: Boolean = false
)

/**
 * Bộ điều khiển Equalizer 5 dải tần gắn với `audioSessionId` của ExoPlayer.
 */
@Singleton
class EqualizerController @Inject constructor() {

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    private var activeSessionId: Int = 0
    private var equalizer: Equalizer? = null

    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        if (activeSessionId == audioSessionId && equalizer != null) {
            applyToHardware()
            return
        }
        releaseHardware()
        activeSessionId = audioSessionId

        val created = runCatching {
            Equalizer(0, audioSessionId)
        }.getOrNull() ?: run {
            _state.update { it.copy(hardwareAttached = false) }
            return
        }

        equalizer = created
        syncHardwareMetadata(created)
        applyToHardware()
    }

    fun restorePreferences(enabled: Boolean, presetName: String, bandsJson: String) {
        val cleanPreset = presetName.takeIf { it.isNotBlank() } ?: PRESET_FLAT
        val parsedLevels = decodeBandLevels(bandsJson)
        val nextBands = buildBands(
            presetName = cleanPreset,
            customLevelsMb = if (parsedLevels.isNotEmpty()) parsedLevels else null,
            existing = _state.value.bands
        )
        _state.update {
            it.copy(
                enabled = enabled,
                presetName = cleanPreset,
                bands = nextBands
            )
        }
        applyToHardware()
    }

    fun setEnabled(enabled: Boolean) {
        _state.update { it.copy(enabled = enabled) }
        applyToHardware()
    }

    fun selectPreset(presetName: String) {
        val nextBands = buildBands(
            presetName = presetName,
            customLevelsMb = null,
            existing = _state.value.bands
        )
        _state.update {
            it.copy(
                enabled = presetName != PRESET_FLAT || it.enabled,
                presetName = presetName,
                bands = nextBands
            )
        }
        applyToHardware()
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        _state.update { current ->
            val updatedBands = current.bands.map { band ->
                if (band.index == bandIndex) {
                    band.copy(levelMb = levelMb.coerceIn(band.minMb, band.maxMb))
                } else {
                    band
                }
            }
            current.copy(
                enabled = true,
                presetName = PRESET_CUSTOM,
                bands = updatedBands
            )
        }
        applyToHardware()
    }

    fun resetToFlat() {
        val flatBands = buildBands(
            presetName = PRESET_FLAT,
            customLevelsMb = null,
            existing = _state.value.bands
        )
        _state.update {
            it.copy(
                presetName = PRESET_FLAT,
                bands = flatBands
            )
        }
        applyToHardware()
    }

    fun encodeCurrentBandsJson(): String = encodeBandLevels(_state.value.bands.map { it.levelMb })

    fun release() {
        releaseHardware()
        activeSessionId = 0
    }

    private fun syncHardwareMetadata(hw: Equalizer) {
        runCatching {
            val count = hw.numberOfBands.toInt().coerceAtLeast(1)
            val range = hw.bandLevelRange
            val minMb = range.getOrNull(0)?.toInt() ?: DEFAULT_MIN_MB
            val maxMb = range.getOrNull(1)?.toInt() ?: DEFAULT_MAX_MB
            val currentBands = _state.value.bands
            val hwBands = (0 until count).map { idx ->
                val centerHz = runCatching { hw.getCenterFreq(idx.toShort()) / 1000 }
                    .getOrDefault(DEFAULT_CENTER_FREQS_HZ.getOrElse(idx) { 1000 })
                val preservedLevel = currentBands.getOrNull(idx)?.levelMb
                    ?: defaultLevelsForPreset(_state.value.presetName).getOrElse(idx) { 0 }
                EqBand(
                    index = idx,
                    centerFreqHz = centerHz,
                    levelMb = preservedLevel.coerceIn(minMb, maxMb),
                    minMb = minMb,
                    maxMb = maxMb
                )
            }
            _state.update { it.copy(bands = hwBands, hardwareAttached = true) }
        }.onFailure {
            _state.update { it.copy(hardwareAttached = false) }
        }
    }

    private fun applyToHardware() {
        val hw = equalizer ?: return
        val snapshot = _state.value
        runCatching {
            hw.enabled = snapshot.enabled
            val hwCount = hw.numberOfBands.toInt()
            snapshot.bands.take(hwCount).forEach { band ->
                hw.setBandLevel(
                    band.index.toShort(),
                    band.levelMb.coerceIn(band.minMb, band.maxMb).toShort()
                )
            }
        }
    }

    private fun releaseHardware() {
        runCatching { equalizer?.release() }
        equalizer = null
        _state.update { it.copy(hardwareAttached = false) }
    }

    companion object {
        const val PRESET_FLAT = "Flat"
        const val PRESET_BASS_BOOST = "Bass Boost"
        const val PRESET_VOCAL = "Vocal"
        const val PRESET_ACOUSTIC = "Acoustic"
        const val PRESET_POP = "Pop"
        const val PRESET_ROCK = "Rock"
        const val PRESET_CUSTOM = "Tùy chỉnh"

        const val DEFAULT_MIN_MB = -1200
        const val DEFAULT_MAX_MB = 1200

        val STANDARD_PRESETS = listOf(
            PRESET_FLAT,
            PRESET_BASS_BOOST,
            PRESET_VOCAL,
            PRESET_ACOUSTIC,
            PRESET_POP,
            PRESET_ROCK
        )

        private val DEFAULT_CENTER_FREQS_HZ = listOf(60, 230, 910, 3600, 14000)

        internal fun defaultLevelsForPreset(presetName: String): List<Int> = when (presetName) {
            PRESET_BASS_BOOST -> listOf(750, 450, 0, -100, -150)
            PRESET_VOCAL -> listOf(-250, 100, 500, 450, 150)
            PRESET_ACOUSTIC -> listOf(300, 150, 100, 250, 350)
            PRESET_POP -> listOf(-100, 250, 450, 200, -150)
            PRESET_ROCK -> listOf(550, 250, -150, 350, 600)
            else -> listOf(0, 0, 0, 0, 0)
        }

        internal fun defaultBandsForPreset(presetName: String): List<EqBand> {
            val levels = defaultLevelsForPreset(presetName)
            return DEFAULT_CENTER_FREQS_HZ.mapIndexed { idx, freqHz ->
                EqBand(
                    index = idx,
                    centerFreqHz = freqHz,
                    levelMb = levels.getOrElse(idx) { 0 },
                    minMb = DEFAULT_MIN_MB,
                    maxMb = DEFAULT_MAX_MB
                )
            }
        }

        internal fun buildBands(
            presetName: String,
            customLevelsMb: List<Int>?,
            existing: List<EqBand>
        ): List<EqBand> {
            val sourceBands = existing.ifEmpty { defaultBandsForPreset(presetName) }
            val targetLevels = if (presetName == PRESET_CUSTOM && !customLevelsMb.isNullOrEmpty()) {
                customLevelsMb
            } else {
                defaultLevelsForPreset(presetName)
            }
            return sourceBands.mapIndexed { idx, band ->
                val rawLevel = targetLevels.getOrElse(idx) { band.levelMb }
                band.copy(levelMb = rawLevel.coerceIn(band.minMb, band.maxMb))
            }
        }

        internal fun decodeBandLevels(json: String?): List<Int> {
            if (json.isNullOrBlank()) return emptyList()
            return runCatching {
                val array = SimpleJson.parse(json) as? List<*> ?: return emptyList()
                array.map { (it as? Number)?.toInt() ?: 0 }
            }.getOrDefault(emptyList())
        }

        internal fun encodeBandLevels(levels: List<Int>): String =
            SimpleJson.stringify(levels)

        internal fun formatFreqLabel(hz: Int): String =
            if (hz >= 1000) {
                val khz = hz / 1000f
                if (khz % 1f == 0f) "${khz.toInt()} kHz" else String.format(Locale.US, "%.1f kHz", khz)
            } else {
                "$hz Hz"
            }
    }
}
