package ntu.ntth.grandsoniq.feature.aiplaylist.domain

import ntu.ntth.grandsoniq.core.auth.ListeningTier
import ntu.ntth.grandsoniq.core.auth.PermissionCheckResult
import ntu.ntth.grandsoniq.core.auth.QuotaStatus
import ntu.ntth.grandsoniq.core.model.Song

/**
 * Bộ lọc có cấu trúc do AI trích xuất từ câu mô tả tự nhiên của người dùng.
 * AI chỉ sinh ra bộ lọc này; việc chọn bài hát thực hiện 100% trên kho nhạc thật.
 */
data class AiPlaylistFilterSpec(
    val suggestedTitle: String = "",
    val suggestedDescription: String = "",
    val includeGenres: List<String> = emptyList(),
    val excludeGenres: List<String> = emptyList(),
    val includeMoods: List<String> = emptyList(),
    val excludeMoods: List<String> = emptyList(),
    val bpmMin: Int? = null,
    val bpmMax: Int? = null,
    val includeKeywords: List<String> = emptyList(),
    val excludeKeywords: List<String> = emptyList(),
    val includeArtistNames: List<String> = emptyList(),
    val excludeArtistNames: List<String> = emptyList(),
    val targetCount: Int = 12
)

enum class AiMatchLevel {
    EXACT,
    RELAXED
}

enum class AiMatchReason {
    GENRE_MATCH,
    MOOD_MATCH,
    BPM_IN_RANGE,
    BPM_ESTIMATED,
    KEYWORD_MATCH,
    ARTIST_MATCH,
    RELAXED_SIMILAR_VIBE
}

data class AiMatchedSong(
    val song: Song,
    val score: Int,
    val matchLevel: AiMatchLevel,
    val reasons: List<AiMatchReason>,
    val effectiveBpm: Int?
)

data class AiPlaylistGenerationResult(
    val prompt: String,
    val filter: AiPlaylistFilterSpec,
    val matches: List<AiMatchedSong>,
    val effectiveTier: ListeningTier,
    val quotaStatus: QuotaStatus?,
    val emptyCatalogMatch: Boolean
)

sealed interface AiPlaylistOutcome {
    data class Success(val result: AiPlaylistGenerationResult) : AiPlaylistOutcome
    data class Denied(val check: PermissionCheckResult.Denied) : AiPlaylistOutcome
    data class Error(val message: String, val isNetworkError: Boolean = false) : AiPlaylistOutcome
}
