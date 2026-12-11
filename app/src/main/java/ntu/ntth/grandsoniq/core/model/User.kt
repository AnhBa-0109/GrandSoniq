package ntu.ntth.grandsoniq.core.model

import ntu.ntth.grandsoniq.core.auth.AdminRole

/**
 * Tài khoản người dùng (Firestore collection: `users`, Document ID = `uid`).
 * Tách biệt gói nghe (`listeningTier`: guest | free | premium) và vai trò quản trị (`adminRoles`: artist | editor | admin).
 * Các trường nhạy cảm (`listeningTier`, `isPremium`, `premiumUntil`, `adminRoles`, `managedArtistIds`, `accountStatus`)
 * chỉ được cập nhật từ phía server (Cloud Functions / Admin SDK), client chỉ đọc.
 */
data class User(
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val avatarUrl: String = "",
    val favoriteSongIds: List<String> = emptyList(),
    val recentSongIds: List<String> = emptyList(),
    val uploadedSongIds: List<String> = emptyList(),
    val favoriteArtistIds: List<String> = emptyList(),
    val followingArtistIds: List<String> = emptyList(),
    val followingUserIds: List<String> = emptyList(),
    val savedAlbumIds: List<String> = emptyList(),
    val isPremium: Boolean = false,
    val premiumUntil: Long? = null,
    val listeningTier: String = "",
    val adminRoles: List<AdminRole> = emptyList(),
    val managedArtistIds: List<String> = emptyList(),
    val accountStatus: String = "active",
    val lockReason: String = "",
    val lockedAt: Long? = null,
    val settings: UserSettings = UserSettings(),
    val createdAt: Long = 0L
) {
    /** Hợp nhất nghệ sĩ yêu thích đã chọn khi đăng ký và nghệ sĩ đang theo dõi. */
    val preferredArtistIds: List<String>
        get() = (favoriteArtistIds + followingArtistIds).filter { it.isNotBlank() }.distinct()
}

/**
 * Cấu hình đồng bộ của người dùng (`users.settings`).
 */
data class UserSettings(
    val audioQuality: String = "high",
    val wifiOnlyDownload: Boolean = true,
    val dataSaver: Boolean = false
)
