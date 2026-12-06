package ntu.ntth.grandsoniq.core.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class CrossfadeConfig(
    val crossfadeSeconds: Int = 0,
    val gaplessEnabled: Boolean = true,
    val isCrossfading: Boolean = false
)

data class CrossfadeGainPair(
    val outgoingVolume: Float,
    val incomingVolume: Float
)

/**
 * Hàm toán học chuẩn bị đường cong chuyển bài mượt (equal-power crossfade) và ngưỡng kích hoạt.
 */
object CrossfadeCurve {
    private const val MIN_HEADROOM_MS = 2_000L

    fun gainsAt(progress: Float): CrossfadeGainPair {
        val t = progress.coerceIn(0f, 1f)
        val angle = t * (PI / 2.0)
        return CrossfadeGainPair(
            outgoingVolume = cos(angle).toFloat().coerceIn(0f, 1f),
            incomingVolume = sin(angle).toFloat().coerceIn(0f, 1f)
        )
    }

    /**
     * Trả về mốc thời gian bắt đầu crossfade (ms từ đầu bài), hoặc `null` nếu bài quá ngắn / crossfade tắt.
     */
    fun triggerPositionMs(durationMs: Long, crossfadeSeconds: Int): Long? {
        if (crossfadeSeconds <= 0 || durationMs <= 0L) return null
        val crossfadeMs = crossfadeSeconds * 1_000L
        if (durationMs <= crossfadeMs + MIN_HEADROOM_MS) return null
        return (durationMs - crossfadeMs).coerceAtLeast(0L)
    }
}

/**
 * Quản lý cấu hình và trạng thái Crossfade / Gapless toàn ứng dụng.
 */
@Singleton
class CrossfadeController @Inject constructor() {

    private val _config = MutableStateFlow(CrossfadeConfig())
    val config: StateFlow<CrossfadeConfig> = _config.asStateFlow()

    fun updateSettings(crossfadeSeconds: Int, gaplessEnabled: Boolean) {
        _config.update {
            it.copy(
                crossfadeSeconds = crossfadeSeconds.coerceIn(0, MAX_CROSSFADE_SECONDS),
                gaplessEnabled = gaplessEnabled
            )
        }
    }

    fun setCrossfading(active: Boolean) {
        _config.update { it.copy(isCrossfading = active) }
    }

    fun shouldUseGaplessPreload(): Boolean {
        val current = _config.value
        return current.gaplessEnabled && current.crossfadeSeconds == 0
    }

    companion object {
        const val MAX_CROSSFADE_SECONDS = 12
    }
}
