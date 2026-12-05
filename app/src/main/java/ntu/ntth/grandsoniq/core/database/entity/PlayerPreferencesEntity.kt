package ntu.ntth.grandsoniq.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Bản ghi đơn dòng lưu cấu hình trình phát cục bộ trong bảng Room `player_preferences`.
 */
@Entity(tableName = "player_preferences")
data class PlayerPreferencesEntity(
    @PrimaryKey
    val id: Int = SINGLETON_ROW_ID,
    val eqPreset: String,
    val eqBandsJson: String,
    val crossfadeSeconds: Int,
    val sleepTimerEndMs: Long?,
    val repeatMode: String,
    val isShuffle: Boolean,
    val autoplayEnabled: Boolean = true,
    val gaplessEnabled: Boolean = true,
    val replayGainEnabled: Boolean = true,
    val equalizerEnabled: Boolean = false
) {
    companion object {
        const val SINGLETON_ROW_ID = 0
    }
}
