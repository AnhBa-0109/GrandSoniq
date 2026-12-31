package ntu.ntth.grandsoniq.core.model

import androidx.annotation.StringRes
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.auth.AdminRole

/**
 * Trạng thái kiểm duyệt nội dung (`songs.moderation_status`, `albums.moderation_status`).
 * Chỉ nội dung `approved` mới được phát hành công khai.
 */
enum class ModerationStatus(
    val key: String,
    val displayName: String,
    @param:StringRes val displayNameRes: Int
) {
    DRAFT("draft", "Bản nháp", R.string.moderation_draft),
    PENDING("pending", "Chờ duyệt", R.string.moderation_pending),
    APPROVED("approved", "Đã duyệt", R.string.moderation_approved),
    REJECTED("rejected", "Từ chối", R.string.moderation_rejected),
    REMOVED("removed", "Đã gỡ vi phạm", R.string.moderation_removed);

    companion object {
        fun fromKey(raw: String?): ModerationStatus = when (raw?.trim()?.lowercase()) {
            "draft" -> DRAFT
            "pending", "pending_review" -> PENDING
            "rejected" -> REJECTED
            "removed" -> REMOVED
            else -> APPROVED
        }
    }
}

/**
 * Trạng thái hợp tác của đơn vị phát hành (`publishers.status`).
 * Publisher bị `suspended` không được gửi hoặc phát hành nội dung mới.
 */
enum class PublisherStatus(
    val key: String,
    val displayName: String,
    @param:StringRes val displayNameRes: Int
) {
    ACTIVE("active", "Đang hoạt động", R.string.pub_status_active),
    SUSPENDED("suspended", "Tạm đình chỉ", R.string.pub_status_suspended);

    companion object {
        fun fromKey(raw: String?): PublisherStatus = when (raw?.trim()?.lowercase()) {
            "suspended", "locked", "inactive" -> SUSPENDED
            else -> ACTIVE
        }
    }
}

/**
 * Đơn vị phát hành và sở hữu bản quyền (`publishers/{publisherId}`).
 * Không phải tài khoản User riêng; User đại diện được xác định qua `representative_uid`.
 */
data class Publisher(
    val id: String = "",
    val name: String = "",
    val representativeUid: String = "",
    val logoUrl: String = "",
    val coverUrl: String = "",
    val isVerified: Boolean = false,
    val status: PublisherStatus = PublisherStatus.ACTIVE,
    val createdAt: Long = 0L,
    val followerCount: Long = 0L
) {
    val isActive: Boolean get() = status == PublisherStatus.ACTIVE
}

/**
 * Bản ghi phân quyền trong `user_roles/{user_id}__{role_code}`.
 */
data class UserRoleAssignment(
    val id: String = "",
    val userId: String = "",
    val roleCode: AdminRole = AdminRole.PUBLISHER,
    val grantedBy: String = "",
    val grantedAt: Long = 0L
)

/**
 * Trạng thái xử lý phản hồi / báo lỗi (`feedback_reports.status`).
 */
enum class ReportStatus(
    val key: String,
    val displayName: String,
    @param:StringRes val displayNameRes: Int
) {
    OPEN("open", "Chờ xử lý", R.string.report_status_open),
    IN_REVIEW("in_review", "Đang xem xét", R.string.report_status_in_review),
    RESOLVED("resolved", "Đã xử lý", R.string.report_status_resolved),
    DISMISSED("dismissed", "Bỏ qua", R.string.report_status_dismissed);

    companion object {
        fun fromKey(raw: String?): ReportStatus = when (raw?.trim()?.lowercase()) {
            "in_review", "in_progress" -> IN_REVIEW
            "resolved" -> RESOLVED
            "dismissed", "closed" -> DISMISSED
            else -> OPEN
        }
    }
}

/**
 * Góp ý, báo lỗi và báo cáo vi phạm (`feedback_reports/{reportId}`).
 */
data class FeedbackReport(
    val id: String = "",
    val userId: String = "",
    val category: String = "feedback", // feedback | bug | content_violation
    val feedbackType: String = "feedback", // feedback | bug | song_issue | content_violation
    val relatedSongId: String = "",
    val targetType: String = "app", // song | album | artist | app
    val targetId: String = "",
    val publisherId: String = "",
    val title: String = "",
    val content: String = "",
    val status: ReportStatus = ReportStatus.OPEN,
    val resolutionNote: String = "",
    val adminReply: String = "",
    val handledBy: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

/**
 * Thông tin bài hát thu gọn đi kèm trong album chờ kiểm duyệt.
 */
data class SubmissionTrackPreview(
    val id: String = "",
    val title: String = "",
    val artistName: String = "",
    val coverUrl: String = "",
    val audioUrl: String = "",
    val durationMs: Long = 0L,
    val lyrics: String = "",
    val shortVideoUrl: String = "",
    val audioUrls: AudioUrls = AudioUrls()
)

/**
 * Bộ 3 URL tệp âm thanh theo mức chất lượng (`normal`, `high`, `lossless`) khi đăng tải bài hát.
 */
data class AudioTierUploadInput(
    val normalUrl: String = "",
    val highUrl: String = "",
    val losslessUrl: String = ""
) {
    val hasAnyUrl: Boolean
        get() = normalUrl.isNotBlank() || highUrl.isNotBlank() || losslessUrl.isNotBlank()

    fun primaryFallbackUrl(): String =
        highUrl.trim().ifBlank { normalUrl.trim().ifBlank { losslessUrl.trim() } }
}

/**
 * Bài hát hoặc Album trong quy trình gửi & kiểm duyệt nội dung của Publisher -> Editor/Admin.
 */
data class CatalogSubmission(
    val id: String = "",
    val type: String = "song", // "song" | "album" | "playlist"
    val title: String = "",
    val description: String = "",
    val albumId: String = "",
    val publisherId: String = "",
    val publisherName: String = "",
    val artistId: String = "",
    val artistName: String = "",
    val coverUrl: String = "",
    val audioUrl: String = "",
    val audioUrls: AudioUrls = AudioUrls(),
    val lyrics: String = "",
    val durationMs: Long = 0L,
    val genreId: String = "",
    val genreName: String = "",
    val songIds: List<String> = emptyList(),
    val albumTracks: List<SubmissionTrackPreview> = emptyList(),
    val submittedByUid: String = "",
    val submittedByName: String = "",
    val moderationStatus: ModerationStatus = ModerationStatus.PENDING,
    val reviewedBy: String = "",
    val reviewedByName: String = "",
    val reviewedAt: Long? = null,
    val reviewNote: String = "",
    val playCount: Long = 0L,
    val createdAt: Long = 0L,
    val artistCredits: List<SongArtistCredit> = emptyList(),
    val artistCreditNames: Map<String, String> = emptyMap(),
    val shortVideoUrl: String = ""
)

/**
 * Thống kê nội dung & lượt nghe theo đơn vị phát hành (`publisher_id`).
 */
data class PublisherAnalyticsSummary(
    val publisherId: String = "",
    val publisherName: String = "",
    val status: PublisherStatus = PublisherStatus.ACTIVE,
    val isVerified: Boolean = false,
    val totalSongs: Int = 0,
    val approvedSongs: Int = 0,
    val pendingSongs: Int = 0,
    val rejectedSongs: Int = 0,
    val totalAlbums: Int = 0,
    val totalPlaylists: Int = 0,
    val totalSongPlays: Long = 0L,
    val topSongs: List<Song> = emptyList()
)

/**
 * Thống kê nội dung & lượt nghe theo nghệ sĩ (`artist_id`).
 */
data class ArtistAnalyticsSummary(
    val artistId: String = "",
    val artistName: String = "",
    val avatarUrl: String = "",
    val coverUrl: String = "",
    val bio: String = "",
    val isVerified: Boolean = false,
    val totalSongs: Int = 0,
    val approvedSongs: Int = 0,
    val pendingSongs: Int = 0,
    val rejectedSongs: Int = 0,
    val removedSongs: Int = 0,
    val totalAlbums: Int = 0,
    val totalPlaylists: Int = 0,
    val totalSongPlays: Long = 0L,
    val topSongs: List<Song> = emptyList()
)

/**
 * Banner hiển thị trên trang chủ (`home_banners/{bannerId}`), do Editor/Admin quản lý.
 */
data class HomeBanner(
    val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val detailContent: String = "",
    val imageUrl: String = "",
    val attachmentUrl: String = "",
    val attachmentName: String = "",
    val attachmentMimeType: String = "",
    val targetType: String = TARGET_PLAYLIST, // playlist | album | artist | news | premium (legacy: song)
    val targetId: String = "",
    val priority: Int = 0,
    val isActive: Boolean = true,
    val updatedBy: String = "",
    val updatedAt: Long = 0L
) {
    val normalizedTargetType: String
        get() = normalizeTargetType(targetType)

    val isNewsBanner: Boolean
        get() = normalizedTargetType == TARGET_NEWS

    val isPremiumBanner: Boolean
        get() = normalizedTargetType == TARGET_PREMIUM

    companion object {
        const val TARGET_PLAYLIST = "playlist"
        const val TARGET_ALBUM = "album"
        const val TARGET_ARTIST = "artist"
        const val TARGET_NEWS = "news"
        const val TARGET_PREMIUM = "premium"
        const val TARGET_SONG = "song"

        val CREATE_TARGET_TYPES: List<String> = listOf(
            TARGET_PLAYLIST,
            TARGET_ALBUM,
            TARGET_ARTIST,
            TARGET_NEWS,
            TARGET_PREMIUM
        )

        fun normalizeTargetType(raw: String?): String = when (raw?.trim()?.lowercase()) {
            TARGET_ALBUM -> TARGET_ALBUM
            TARGET_ARTIST -> TARGET_ARTIST
            TARGET_SONG -> TARGET_SONG
            TARGET_PREMIUM -> TARGET_PREMIUM
            TARGET_NEWS, "announcement", "custom", "article", "info" -> TARGET_NEWS
            else -> TARGET_PLAYLIST
        }
    }
}

/**
 * Nhật ký thao tác quản trị bất biến (`audit_logs/{logId}`), chỉ Admin được phép xem.
 */
data class AuditLogEntry(
    val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val actorRoles: List<String> = emptyList(),
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val summary: String = "",
    val details: Map<String, String> = emptyMap(),
    val createdAt: Long = 0L
)

/**
 * Bản ghi đơn hàng thanh toán (`payment_orders/{orderId}`) phục vụ Admin giám sát giao dịch.
 */
data class PaymentOrderRecord(
    val id: String = "",
    val userId: String = "",
    val planType: String = "monthly",
    val amount: Long = 0L,
    val status: String = "pending",
    val provider: String = "vnpay",
    val createdAt: Long = 0L,
    val paidAt: Long? = null
)

/**
 * Thể loại âm nhạc (`genres/{genreId}`) kèm số bài hát tham chiếu (chống xóa `ON DELETE RESTRICT`).
 */
data class GenreItem(
    val id: String = "",
    val name: String = "",
    val songCount: Int = 0
)

/**
 * Thông tin phòng Live Jam đang mở để Admin giám sát & xử lý sự cố.
 */
data class OpenLiveJamSummary(
    val roomId: String = "",
    val title: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val memberCount: Int = 0,
    val maxMembers: Int = 6,
    val trackTitle: String = "",
    val isPlaying: Boolean = false,
    val updatedAtMs: Long = 0L
)

/**
 * Nhật ký xuất dữ liệu ẩn danh (`data_export_logs/{logId}`), chỉ Admin được phép xem tổng quan.
 */
data class DataExportLogEntry(
    val id: String = "",
    val userId: String = "",
    val format: String = "json",
    val scope: String = "personal_data",
    val status: String = "completed",
    val createdAt: Long = 0L
)
