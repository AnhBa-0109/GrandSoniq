package ntu.ntth.grandsoniq.core.model

/**
 * Trạng thái kiểm duyệt nội dung do Artist gửi lên hoặc bị Editor/Admin gỡ.
 */
enum class ModerationStatus(val key: String, val displayName: String) {
    DRAFT("draft", "Bản nháp"),
    PENDING_REVIEW("pending_review", "Chờ duyệt"),
    APPROVED("approved", "Đã duyệt"),
    REJECTED("rejected", "Từ chối"),
    REMOVED("removed", "Đã gỡ vi phạm");

    companion object {
        fun fromKey(raw: String?): ModerationStatus = when (raw?.trim()?.lowercase()) {
            "draft" -> DRAFT
            "pending_review", "pending" -> PENDING_REVIEW
            "rejected" -> REJECTED
            "removed" -> REMOVED
            else -> APPROVED
        }
    }
}

/**
 * Trạng thái báo cáo vi phạm từ người dùng (`content_reports`).
 */
enum class ReportStatus(val key: String, val displayName: String) {
    OPEN("open", "Chờ xử lý"),
    IN_REVIEW("in_review", "Đang xem xét"),
    RESOLVED("resolved", "Đã xử lý"),
    DISMISSED("dismissed", "Bỏ qua");

    companion object {
        fun fromKey(raw: String?): ReportStatus = when (raw?.trim()?.lowercase()) {
            "in_review" -> IN_REVIEW
            "resolved" -> RESOLVED
            "dismissed" -> DISMISSED
            else -> OPEN
        }
    }
}

/**
 * Banner quảng bá trên trang chủ (`home_banners/{bannerId}` - Editor & Admin quản lý).
 */
data class HomeBanner(
    val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val imageUrl: String = "",
    val targetType: String = "playlist",
    val targetId: String = "",
    val priority: Int = 0,
    val isActive: Boolean = true,
    val updatedBy: String = "",
    val updatedAt: Long = 0L
)

/**
 * Báo cáo nội dung vi phạm từ người dùng (`content_reports/{reportId}`).
 */
data class ContentReport(
    val id: String = "",
    val reporterUid: String = "",
    val targetType: String = "song",
    val targetId: String = "",
    val reason: String = "",
    val detail: String = "",
    val status: ReportStatus = ReportStatus.OPEN,
    val resolutionNote: String = "",
    val handledBy: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

/**
 * Bài hát hoặc Album trong hàng đợi kiểm duyệt của Editor/Admin.
 */
data class CatalogSubmission(
    val id: String = "",
    val type: String = "song", // "song" | "album"
    val title: String = "",
    val artistId: String = "",
    val artistName: String = "",
    val submittedByUid: String = "",
    val moderationStatus: ModerationStatus = ModerationStatus.PENDING_REVIEW,
    val reviewNote: String = "",
    val playCount: Long = 0L,
    val createdAt: Long = 0L
)

/**
 * Thống kê lượt nghe dành riêng cho Artist sở hữu nghệ sĩ (`artistId`).
 */
data class ArtistAnalyticsSummary(
    val artistId: String = "",
    val artistName: String = "",
    val followerCount: Long = 0L,
    val totalSongs: Int = 0,
    val approvedSongs: Int = 0,
    val pendingSongs: Int = 0,
    val totalAlbums: Int = 0,
    val totalSongPlays: Long = 0L,
    val topSongs: List<Song> = emptyList()
)

/**
 * Nhật ký thao tác quản trị (`audit_logs/{logId}` - chỉ Admin được đọc, chỉ server được ghi).
 */
data class AuditLogEntry(
    val id: String = "",
    val action: String = "",
    val actorUid: String = "",
    val actorRoles: List<String> = emptyList(),
    val targetType: String = "",
    val targetId: String = "",
    val summary: String = "",
    val createdAt: Long = 0L
)
