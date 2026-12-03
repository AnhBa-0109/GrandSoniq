package ntu.ntth.grandsoniq.core.model

/**
 * Tóm tắt các nhóm dữ liệu có trong gói xuất dữ liệu cá nhân.
 */
data class PersonalDataExportSummary(
    val ownerUid: String = "",
    val displayName: String = "",
    val email: String = "",
    val playlistCount: Int = 0,
    val favoriteSongCount: Int = 0,
    val savedAlbumCount: Int = 0,
    val followingArtistCount: Int = 0,
    val followingUserCount: Int = 0,
    val hasSettings: Boolean = true
)

/**
 * Kết quả xuất tệp dữ liệu cá nhân có thể tải xuống / mở / chia sẻ.
 */
data class PersonalDataExportResult(
    val fileName: String,
    val fileSizeBytes: Long,
    val shareUriString: String,
    val displayLocation: String,
    val exportedAtMillis: Long,
    val summary: PersonalDataExportSummary,
    val source: String = "cloud_function"
)

/**
 * Thông tin chính sách khi xóa tài khoản (đăng ký đang hoạt động & lưu giữ pháp lý).
 */
data class AccountDeletionPolicyInfo(
    val firestoreDeletionNote: String =
        "Xóa hồ sơ users/{uid}, bộ đếm hạn mức, playlist thuộc sở hữu, bình luận và gỡ bạn khỏi playlist cộng tác.",
    val storageDeletionNote: String =
        "Xóa ảnh đại diện và tệp cá nhân trên Firebase Storage (users/{uid}, avatars/{uid}, exports/{uid}).",
    val authDeletionNote: String =
        "Thu hồi toàn bộ phiên đăng nhập và xóa vĩnh viễn tài khoản khỏi Firebase Authentication.",
    val activeSubscriptionPolicyNote: String =
        "Mọi gói Premium/đăng ký đang hoạt động sẽ được hủy gia hạn tự động ngay lập tức theo chính sách và chấm dứt quyền lợi gói khi xóa tài khoản.",
    val legalRetentionPolicyNote: String =
        "Hóa đơn/giao dịch thanh toán và nhật ký kiểm toán bắt buộc lưu giữ 5 năm theo quy định pháp luật về kế toán & thuế sẽ được ẩn danh hóa hoàn toàn (tách khỏi email/UID gốc)."
)

/**
 * Kết quả chi tiết sau khi Cloud Function phía máy chủ xử lý xóa tài khoản.
 */
data class AccountDeletionResult(
    val firestoreCleaned: Boolean = false,
    val storageCleaned: Boolean = false,
    val authDeleted: Boolean = false,
    val deletedPlaylistsCount: Int = 0,
    val leftCollaborativePlaylistsCount: Int = 0,
    val deletedCommentsCount: Int = 0,
    val storageFilesDeleted: Int = 0,
    val storageStatusNote: String = "",
    val cancelledSubscriptionsCount: Int = 0,
    val retainedSubscriptionRecordsCount: Int = 0,
    val legalRetentionRecordId: String = "",
    val retentionYears: Int = 5,
    val message: String = ""
)

/**
 * Bộ kiểm tra bảo mật tái sử dụng cho thao tác xuất dữ liệu & xóa tài khoản:
 * - Chỉ chính chủ tài khoản đã đăng nhập mới được thực hiện.
 * - Ngăn tuyệt đối thao tác thay cho tài khoản khác.
 */
object PersonalDataSecurityGuard {
    const val DELETE_CONFIRMATION_PHRASE = "XOA TAI KHOAN"

    fun requireSelfOwner(authenticatedUid: String?, targetUid: String? = authenticatedUid): String {
        val cleanAuth = authenticatedUid?.trim().orEmpty()
        if (cleanAuth.isBlank()) {
            throw SecurityException("Bạn cần đăng nhập để quản lý dữ liệu cá nhân.")
        }
        val cleanTarget = targetUid?.trim().orEmpty()
        if (cleanTarget.isNotBlank() && cleanTarget != cleanAuth) {
            throw SecurityException("Chỉ chủ tài khoản mới được phép xuất hoặc xóa dữ liệu của chính mình.")
        }
        return cleanAuth
    }

    fun isValidDeletionPhrase(input: String): Boolean =
        input.trim().equals(DELETE_CONFIRMATION_PHRASE, ignoreCase = true)
}
