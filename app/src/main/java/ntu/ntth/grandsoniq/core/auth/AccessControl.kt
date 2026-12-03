package ntu.ntth.grandsoniq.core.auth

import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.User

/**
 * Gói nghe nhạc (tách biệt hoàn toàn với vai trò quản trị).
 * Mỗi tài khoản có đúng một gói nghe; chưa đăng nhập tương ứng [GUEST].
 */
enum class ListeningTier(val key: String, val displayName: String) {
    GUEST("guest", "Guest"),
    FREE("free", "Free"),
    PREMIUM("premium", "Premium");

    companion object {
        fun fromKey(raw: String?): ListeningTier? = when (raw?.trim()?.lowercase()) {
            "guest" -> GUEST
            "free" -> FREE
            "premium", "pro", "vip" -> PREMIUM
            else -> null
        }
    }
}

/**
 * Vai trò quản trị / sáng tạo nội dung (có thể kết hợp linh hoạt với gói Free hoặc Premium).
 */
enum class AdminRole(val key: String, val displayName: String) {
    ARTIST("artist", "Artist"),
    EDITOR("editor", "Editor"),
    ADMIN("admin", "Admin");

    companion object {
        fun fromKey(raw: String?): AdminRole? = when (raw?.trim()?.lowercase()) {
            "artist" -> ARTIST
            "editor" -> EDITOR
            "admin" -> ADMIN
            else -> null
        }
    }
}

/**
 * Trạng thái vòng đời tài khoản.
 */
enum class AccountStatus(val key: String, val displayName: String) {
    ACTIVE("active", "Đang hoạt động"),
    LOCKED("locked", "Bị khóa");

    companion object {
        fun fromKey(raw: String?): AccountStatus = when (raw?.trim()?.lowercase()) {
            "locked", "suspended", "banned", "disabled" -> LOCKED
            else -> ACTIVE
        }
    }
}

/**
 * Các quyền thao tác có thể kiểm tra thống nhất trên toàn ứng dụng.
 */
enum class AppPermission(val title: String) {
    // Quyền chung / Guest
    BROWSE_CATALOG("Tìm kiếm, xem trang nghệ sĩ và album"),
    STREAM_PREVIEW_30S("Nghe thử 30 giây"),

    // Quyền theo gói nghe
    STREAM_FULL_TRACK("Nghe nhạc trọn bài không giới hạn thời lượng"),
    STREAM_STANDARD("Nghe nhạc chất lượng chuẩn"),
    PLAY_PREMIUM_SONGS("Phát bài hát Premium"),
    STREAM_HIGH_QUALITY("Nghe nhạc chất lượng Cao (320 kbps)"),
    STREAM_LOSSLESS("Nghe nhạc chất lượng Lossless"),
    SKIP_SONG("Bỏ qua bài hát"),
    UNLIMITED_SKIPS("Bỏ qua bài hát không giới hạn"),
    DOWNLOAD_OFFLINE("Tải nhạc offline"),
    AD_FREE("Nghe nhạc không quảng cáo"),
    MANAGE_PERSONAL_LIBRARY("Yêu thích bài hát, tạo & chỉnh sửa playlist"),
    IMPORT_PLAYLIST("Nhập playlist"),
    SOCIAL_INTERACT("Kết bạn, theo dõi & tương tác xã hội"),
    USE_BLEND("Sử dụng tính năng Blend"),
    JOIN_LIVE_JAM("Tham gia phòng Live Jam"),
    CREATE_LIVE_JAM("Tạo phòng Live Jam"),
    GENERATE_AI_PLAYLIST("Tạo AI Playlist"),
    USE_MUSIC_DNA("Sử dụng Music DNA"),
    MULTI_DEVICE_SYNC("Đồng bộ đa thiết bị"),

    // Quyền theo vai trò quản trị (tách biệt với gói nghe)
    EDIT_OWN_ARTIST_PROFILE("Chỉnh sửa hồ sơ nghệ sĩ của mình"),
    MANAGE_OWN_ARTIST_CATALOG("Đăng & chỉnh sửa bài hát, album thuộc sở hữu"),
    VIEW_OWN_ARTIST_ANALYTICS("Xem thống kê lượt nghe bài hát & album của mình"),
    EDIT_ANY_ARTIST_PROFILE("Chỉnh sửa hồ sơ bất kỳ nghệ sĩ nào"),
    REVIEW_SUBMISSIONS("Duyệt bài hát & album nghệ sĩ gửi lên"),
    MANAGE_EDITORIAL_PLAYLISTS("Quản lý playlist biên tập"),
    MANAGE_HOME_BANNERS("Quản lý banner trang chủ"),
    REMOVE_VIOLATING_CONTENT("Duyệt & gỡ nội dung vi phạm"),
    HANDLE_USER_REPORTS("Xử lý báo cáo từ người dùng"),
    EDIT_PLATFORM_CATALOG("Biên tập kho nhạc & playlist hệ thống"),
    MODERATE_COMMENTS("Kiểm duyệt bình luận"),
    LOCK_UNLOCK_ACCOUNTS("Khóa & mở khóa tài khoản"),
    ASSIGN_REVOKE_ROLES("Gán & thu hồi vai trò quản trị"),
    CONFIGURE_TIER_QUOTAS("Cấu hình gói nghe & hạn mức sử dụng"),
    VIEW_AUDIT_LOGS("Xem nhật ký thao tác quản trị"),
    MANAGE_USERS_AND_ROLES("Quản lý người dùng, khóa tài khoản & cấp quyền");

    val isAdminScoped: Boolean
        get() = when (this) {
            EDIT_OWN_ARTIST_PROFILE,
            MANAGE_OWN_ARTIST_CATALOG,
            VIEW_OWN_ARTIST_ANALYTICS,
            EDIT_ANY_ARTIST_PROFILE,
            REVIEW_SUBMISSIONS,
            MANAGE_EDITORIAL_PLAYLISTS,
            MANAGE_HOME_BANNERS,
            REMOVE_VIOLATING_CONTENT,
            HANDLE_USER_REPORTS,
            EDIT_PLATFORM_CATALOG,
            MODERATE_COMMENTS,
            LOCK_UNLOCK_ACCOUNTS,
            ASSIGN_REVOKE_ROLES,
            CONFIGURE_TIER_QUOTAS,
            VIEW_AUDIT_LOGS,
            MANAGE_USERS_AND_ROLES -> true
            else -> false
        }
}

enum class PermissionDenialReason {
    ACCOUNT_LOCKED,
    UNAUTHENTICATED_GUEST,
    PREVIEW_LIMIT_REACHED,
    DAILY_QUOTA_EXCEEDED,
    PREMIUM_REQUIRED,
    PREMIUM_EXPIRED,
    INSUFFICIENT_ROLE
}

sealed interface PermissionCheckResult {
    data object Allowed : PermissionCheckResult

    data class Denied(
        val reason: PermissionDenialReason,
        val message: String,
        val title: String = reasonTitle(reason),
        val requiredRoles: Set<AdminRole> = emptySet(),
        val quotaStatus: QuotaStatus? = null
    ) : PermissionCheckResult

    val isAllowed: Boolean
        get() = this is Allowed

    companion object {
        fun reasonTitle(reason: PermissionDenialReason): String = when (reason) {
            PermissionDenialReason.ACCOUNT_LOCKED -> "Tài khoản đang bị khóa"
            PermissionDenialReason.UNAUTHENTICATED_GUEST -> "Yêu cầu đăng nhập"
            PermissionDenialReason.PREVIEW_LIMIT_REACHED -> "Hết thời lượng nghe thử"
            PermissionDenialReason.DAILY_QUOTA_EXCEEDED -> "Đã hết lượt dùng hôm nay"
            PermissionDenialReason.PREMIUM_REQUIRED -> "Tính năng dành cho Premium"
            PermissionDenialReason.PREMIUM_EXPIRED -> "Gói Premium đã hết hạn"
            PermissionDenialReason.INSUFFICIENT_ROLE -> "Không đủ quyền thực hiện"
        }
    }
}

class PermissionDeniedException(
    val denial: PermissionCheckResult.Denied
) : IllegalStateException(denial.message)

data class AccountAccessSummary(
    val rawTier: ListeningTier,
    val effectiveTier: ListeningTier,
    val adminRoles: Set<AdminRole>,
    val managedArtistIds: Set<String>,
    val accountStatus: AccountStatus,
    val isPremiumExpired: Boolean,
    val lockReason: String,
    val premiumUntil: Long?
) {
    val isGuest: Boolean get() = effectiveTier == ListeningTier.GUEST
    val isFree: Boolean get() = effectiveTier == ListeningTier.FREE
    val isLocked: Boolean get() = accountStatus == AccountStatus.LOCKED
    val hasEffectivePremium: Boolean get() = !isLocked && effectiveTier == ListeningTier.PREMIUM
    val hasElevatedRoles: Boolean get() = adminRoles.isNotEmpty()
}

/**
 * Bộ kiểm tra phân quyền & hạn mức tập trung, thuần Kotlin để tái sử dụng trên toàn ứng dụng và Unit Test.
 */
object PermissionChecker {

    fun resolveRawTier(user: User?): ListeningTier {
        if (user == null) return ListeningTier.GUEST
        val explicit = ListeningTier.fromKey(user.listeningTier)
        return when {
            explicit != null && explicit != ListeningTier.GUEST -> explicit
            user.isPremium -> ListeningTier.PREMIUM
            else -> ListeningTier.FREE
        }
    }

    fun isPremiumExpired(user: User?, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (user == null) return false
        val rawTier = resolveRawTier(user)
        if (rawTier != ListeningTier.PREMIUM) return false
        val expiry = user.premiumUntil ?: return false
        return expiry <= nowMs
    }

    fun resolveEffectiveTier(user: User?, nowMs: Long = System.currentTimeMillis()): ListeningTier {
        if (user == null) return ListeningTier.GUEST
        val rawTier = resolveRawTier(user)
        return when {
            rawTier == ListeningTier.PREMIUM && isPremiumExpired(user, nowMs) -> ListeningTier.FREE
            else -> rawTier
        }
    }

    fun resolveAdminRoles(user: User?): Set<AdminRole> {
        if (user == null) return emptySet()
        return user.adminRoles.mapNotNull(AdminRole::fromKey).toSet()
    }

    fun resolveAccountStatus(user: User?): AccountStatus =
        if (user == null) AccountStatus.ACTIVE else AccountStatus.fromKey(user.accountStatus)

    fun isLocked(user: User?): Boolean = resolveAccountStatus(user) == AccountStatus.LOCKED

    fun summarize(user: User?, nowMs: Long = System.currentTimeMillis()): AccountAccessSummary {
        return AccountAccessSummary(
            rawTier = resolveRawTier(user),
            effectiveTier = resolveEffectiveTier(user, nowMs),
            adminRoles = resolveAdminRoles(user),
            managedArtistIds = user?.managedArtistIds?.filter { it.isNotBlank() }?.toSet().orEmpty(),
            accountStatus = resolveAccountStatus(user),
            isPremiumExpired = isPremiumExpired(user, nowMs),
            lockReason = user?.lockReason?.trim().orEmpty(),
            premiumUntil = user?.premiumUntil
        )
    }

    fun hasAdminRole(user: User?, role: AdminRole): Boolean =
        resolveAccountStatus(user) == AccountStatus.ACTIVE && role in resolveAdminRoles(user)

    fun hasAnyAdminRole(user: User?, vararg roles: AdminRole): Boolean {
        if (resolveAccountStatus(user) == AccountStatus.LOCKED) return false
        val held = resolveAdminRoles(user)
        return roles.any { it in held }
    }

    fun resolveDailyLimit(
        user: User?,
        quotaType: QuotaType,
        config: TierQuotaConfig = TierQuotaConfig(),
        nowMs: Long = System.currentTimeMillis()
    ): Int? {
        val tier = resolveEffectiveTier(user, nowMs)
        return when (quotaType) {
            QuotaType.SKIP_SONG -> when (tier) {
                ListeningTier.GUEST -> 0
                ListeningTier.FREE -> config.freeDailySkipLimit.coerceAtLeast(0)
                ListeningTier.PREMIUM -> null
            }
            QuotaType.AI_PLAYLIST -> when (tier) {
                ListeningTier.GUEST -> 0
                ListeningTier.FREE -> config.freeDailyAiPlaylistLimit.coerceAtLeast(0)
                ListeningTier.PREMIUM -> config.premiumDailyAiPlaylistLimit.coerceAtLeast(config.freeDailyAiPlaylistLimit)
            }
        }
    }

    fun quotaStatus(
        user: User?,
        quotaType: QuotaType,
        config: TierQuotaConfig = TierQuotaConfig(),
        usage: DailyQuotaUsage = DailyQuotaUsage(),
        nowMs: Long = System.currentTimeMillis()
    ): QuotaStatus {
        val todayKey = DailyQuotaUsage.currentUtcDateKey(nowMs)
        val normalizedUsage = if (usage.dateKey == todayKey) usage else DailyQuotaUsage(dateKey = todayKey)
        val limit = resolveDailyLimit(user, quotaType, config, nowMs)
        return QuotaStatus(
            type = quotaType,
            usedToday = normalizedUsage.usedCount(quotaType),
            dailyLimit = limit,
            dateKey = todayKey
        )
    }

    fun resolveAllowedQualities(
        user: User?,
        config: TierQuotaConfig = TierQuotaConfig(),
        nowMs: Long = System.currentTimeMillis()
    ): Set<AudioQuality> {
        val tier = resolveEffectiveTier(user, nowMs)
        return config.allowedQualitiesFor(tier)
    }

    fun resolvePreviewLimitMs(
        user: User?,
        config: TierQuotaConfig = TierQuotaConfig(),
        nowMs: Long = System.currentTimeMillis()
    ): Long? {
        val tier = resolveEffectiveTier(user, nowMs)
        return if (tier == ListeningTier.GUEST) config.guestPreviewLimitMs else null
    }

    fun checkAudioQuality(
        user: User?,
        quality: AudioQuality,
        config: TierQuotaConfig = TierQuotaConfig(),
        nowMs: Long = System.currentTimeMillis()
    ): PermissionCheckResult {
        return when (quality) {
            AudioQuality.NORMAL -> check(user, AppPermission.STREAM_STANDARD, config = config, nowMs = nowMs)
            AudioQuality.HIGH -> check(user, AppPermission.STREAM_HIGH_QUALITY, config = config, nowMs = nowMs)
            AudioQuality.LOSSLESS -> check(user, AppPermission.STREAM_LOSSLESS, config = config, nowMs = nowMs)
        }
    }

    fun check(
        user: User?,
        permission: AppPermission,
        targetArtistId: String? = null,
        config: TierQuotaConfig = TierQuotaConfig(),
        usage: DailyQuotaUsage = DailyQuotaUsage(),
        nowMs: Long = System.currentTimeMillis()
    ): PermissionCheckResult {
        val summary = summarize(user, nowMs)

        if (user != null && summary.isLocked) {
            val detail = summary.lockReason.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.ACCOUNT_LOCKED,
                message = "Tài khoản đã bị khóa$detail. Mọi thao tác bị tạm dừng."
            )
        }

        return when (permission) {
            AppPermission.BROWSE_CATALOG -> {
                if (config.guestCanBrowseCatalog || user != null) {
                    PermissionCheckResult.Allowed
                } else {
                    denyGuest(permission)
                }
            }

            AppPermission.STREAM_PREVIEW_30S,
            AppPermission.STREAM_STANDARD -> PermissionCheckResult.Allowed

            AppPermission.STREAM_FULL_TRACK -> {
                if (user == null) {
                    PermissionCheckResult.Denied(
                        reason = PermissionDenialReason.PREVIEW_LIMIT_REACHED,
                        message = "Tài khoản Khách chỉ được nghe thử ${config.guestPreviewSeconds} giây. Đăng nhập để nghe trọn bài."
                    )
                } else {
                    PermissionCheckResult.Allowed
                }
            }

            AppPermission.PLAY_PREMIUM_SONGS,
            AppPermission.STREAM_HIGH_QUALITY,
            AppPermission.STREAM_LOSSLESS,
            AppPermission.UNLIMITED_SKIPS,
            AppPermission.DOWNLOAD_OFFLINE,
            AppPermission.AD_FREE,
            AppPermission.CREATE_LIVE_JAM -> checkPremiumTierPermission(user, summary, permission, config)

            AppPermission.SKIP_SONG -> checkQuotaPermission(user, summary, QuotaType.SKIP_SONG, config, usage, nowMs)

            AppPermission.GENERATE_AI_PLAYLIST -> checkQuotaPermission(user, summary, QuotaType.AI_PLAYLIST, config, usage, nowMs)

            AppPermission.MANAGE_PERSONAL_LIBRARY,
            AppPermission.SOCIAL_INTERACT -> {
                if (user == null) denyGuest(permission) else PermissionCheckResult.Allowed
            }

            AppPermission.IMPORT_PLAYLIST -> checkFreeOrHigherFlag(user, summary, permission, config.freeCanImportPlaylist)
            AppPermission.USE_BLEND -> checkFreeOrHigherFlag(user, summary, permission, config.freeCanUseBlend)
            AppPermission.JOIN_LIVE_JAM -> checkFreeOrHigherFlag(user, summary, permission, config.freeCanJoinLiveJam)
            AppPermission.USE_MUSIC_DNA -> checkFreeOrHigherFlag(user, summary, permission, config.freeCanUseMusicDna)
            AppPermission.MULTI_DEVICE_SYNC -> checkFreeOrHigherFlag(user, summary, permission, config.freeCanMultiDeviceSync)

            AppPermission.EDIT_OWN_ARTIST_PROFILE,
            AppPermission.MANAGE_OWN_ARTIST_CATALOG,
            AppPermission.VIEW_OWN_ARTIST_ANALYTICS -> {
                if (user == null) {
                    return PermissionCheckResult.Denied(
                        reason = PermissionDenialReason.UNAUTHENTICATED_GUEST,
                        message = "Cần đăng nhập tài khoản Artist hoặc Admin để thực hiện '${permission.title}'.",
                        requiredRoles = setOf(AdminRole.ARTIST, AdminRole.ADMIN)
                    )
                }
                val roles = summary.adminRoles
                when {
                    AdminRole.ADMIN in roles || AdminRole.EDITOR in roles -> PermissionCheckResult.Allowed
                    AdminRole.ARTIST !in roles -> PermissionCheckResult.Denied(
                        reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                        message = "Bạn cần vai trò Artist để thực hiện '${permission.title}'.",
                        requiredRoles = setOf(AdminRole.ARTIST)
                    )
                    summary.managedArtistIds.isEmpty() -> PermissionCheckResult.Denied(
                        reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                        message = "Tài khoản Artist chưa được gán hồ sơ nghệ sĩ sở hữu.",
                        requiredRoles = setOf(AdminRole.ARTIST)
                    )
                    !targetArtistId.isNullOrBlank() &&
                        targetArtistId !in summary.managedArtistIds -> PermissionCheckResult.Denied(
                        reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                        message = "Nguyên tắc quyền tối thiểu: Artist chỉ được thao tác trên nội dung thuộc sở hữu của mình.",
                        requiredRoles = setOf(AdminRole.ARTIST)
                    )
                    else -> PermissionCheckResult.Allowed
                }
            }

            AppPermission.EDIT_ANY_ARTIST_PROFILE,
            AppPermission.REVIEW_SUBMISSIONS,
            AppPermission.MANAGE_EDITORIAL_PLAYLISTS,
            AppPermission.MANAGE_HOME_BANNERS,
            AppPermission.REMOVE_VIOLATING_CONTENT,
            AppPermission.HANDLE_USER_REPORTS,
            AppPermission.EDIT_PLATFORM_CATALOG,
            AppPermission.MODERATE_COMMENTS -> {
                if (user == null) {
                    return PermissionCheckResult.Denied(
                        reason = PermissionDenialReason.UNAUTHENTICATED_GUEST,
                        message = "Cần đăng nhập tài khoản Editor hoặc Admin để thực hiện thao tác này.",
                        requiredRoles = setOf(AdminRole.EDITOR, AdminRole.ADMIN)
                    )
                }
                val allowed = AdminRole.EDITOR in summary.adminRoles || AdminRole.ADMIN in summary.adminRoles
                if (allowed) {
                    PermissionCheckResult.Allowed
                } else {
                    PermissionCheckResult.Denied(
                        reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                        message = "Không đủ quyền: thao tác '${permission.title}' yêu cầu vai trò Editor hoặc Admin.",
                        requiredRoles = setOf(AdminRole.EDITOR, AdminRole.ADMIN)
                    )
                }
            }

            AppPermission.LOCK_UNLOCK_ACCOUNTS,
            AppPermission.ASSIGN_REVOKE_ROLES,
            AppPermission.CONFIGURE_TIER_QUOTAS,
            AppPermission.VIEW_AUDIT_LOGS,
            AppPermission.MANAGE_USERS_AND_ROLES -> {
                if (user == null) {
                    return PermissionCheckResult.Denied(
                        reason = PermissionDenialReason.UNAUTHENTICATED_GUEST,
                        message = "Cần đăng nhập tài khoản Admin để thực hiện thao tác quản trị hệ thống.",
                        requiredRoles = setOf(AdminRole.ADMIN)
                    )
                }
                if (AdminRole.ADMIN in summary.adminRoles) {
                    PermissionCheckResult.Allowed
                } else {
                    PermissionCheckResult.Denied(
                        reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                        message = "Không đủ quyền: chỉ Admin mới được thực hiện '${permission.title}'.",
                        requiredRoles = setOf(AdminRole.ADMIN)
                    )
                }
            }
        }
    }

    fun checkCanPlaySong(
        user: User?,
        song: Song,
        config: TierQuotaConfig = TierQuotaConfig(),
        nowMs: Long = System.currentTimeMillis()
    ): PermissionCheckResult {
        if (user != null && isLocked(user)) {
            return check(user, AppPermission.STREAM_STANDARD, config = config, nowMs = nowMs)
        }
        val tier = resolveEffectiveTier(user, nowMs)
        if (song.isPremium && tier != ListeningTier.PREMIUM) {
            // Tài khoản Guest/Free có thể nghe thử nếu bật preview hoặc bị chặn nếu bài yêu cầu Premium trọn bài
            return if (tier == ListeningTier.GUEST) {
                PermissionCheckResult.Allowed // Sẽ tự giới hạn phát thử 30s ở PlaybackController
            } else {
                check(user, AppPermission.PLAY_PREMIUM_SONGS, config = config, nowMs = nowMs)
            }
        }
        return PermissionCheckResult.Allowed
    }

    fun require(
        user: User?,
        permission: AppPermission,
        targetArtistId: String? = null,
        config: TierQuotaConfig = TierQuotaConfig(),
        usage: DailyQuotaUsage = DailyQuotaUsage(),
        nowMs: Long = System.currentTimeMillis()
    ): Result<Unit> = when (val result = check(user, permission, targetArtistId, config, usage, nowMs)) {
        PermissionCheckResult.Allowed -> Result.success(Unit)
        is PermissionCheckResult.Denied -> Result.failure(PermissionDeniedException(result))
    }

    private fun checkFreeOrHigherFlag(
        user: User?,
        summary: AccountAccessSummary,
        permission: AppPermission,
        enabledForFree: Boolean
    ): PermissionCheckResult {
        if (user == null) return denyGuest(permission)
        if (summary.effectiveTier == ListeningTier.FREE && !enabledForFree) {
            return PermissionCheckResult.Denied(
                reason = if (summary.isPremiumExpired) {
                    PermissionDenialReason.PREMIUM_EXPIRED
                } else {
                    PermissionDenialReason.PREMIUM_REQUIRED
                },
                message = "Tính năng '${permission.title}' hiện chỉ mở cho gói Premium theo cấu hình hệ thống."
            )
        }
        return PermissionCheckResult.Allowed
    }

    private fun checkQuotaPermission(
        user: User?,
        summary: AccountAccessSummary,
        quotaType: QuotaType,
        config: TierQuotaConfig,
        usage: DailyQuotaUsage,
        nowMs: Long
    ): PermissionCheckResult {
        if (user == null) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.UNAUTHENTICATED_GUEST,
                message = if (quotaType == QuotaType.AI_PLAYLIST) {
                    "Tài khoản Guest không thể tạo AI Playlist. Vui lòng đăng nhập."
                } else {
                    "Guest đang dùng chế độ nghe thử ${config.guestPreviewSeconds} giây. Đăng nhập để nghe và chuyển bài đầy đủ."
                },
                quotaStatus = quotaStatus(null, quotaType, config, usage, nowMs)
            )
        }
        val status = quotaStatus(user, quotaType, config, usage, nowMs)
        if (status.isExhausted) {
            val limit = status.dailyLimit ?: 0
            val hint = when {
                summary.isPremiumExpired -> "Gói Premium đã hết hạn nên hạn mức tạm chuyển về Free ($limit lượt/ngày). Gia hạn Premium để mở giới hạn."
                summary.effectiveTier == ListeningTier.FREE -> "Gói Free đã dùng hết $limit/$limit lượt ${quotaType.displayName.lowercase()} hôm nay. Nâng cấp Premium để có hạn mức cao hơn."
                else -> "Bạn đã đạt hạn mức ${quotaType.displayName.lowercase()} hôm nay ($limit lượt/ngày). Vui lòng quay lại vào ngày mai."
            }
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.DAILY_QUOTA_EXCEEDED,
                message = hint,
                quotaStatus = status
            )
        }
        return PermissionCheckResult.Allowed
    }

    private fun checkPremiumTierPermission(
        user: User?,
        summary: AccountAccessSummary,
        permission: AppPermission,
        config: TierQuotaConfig
    ): PermissionCheckResult {
        if (user == null) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.UNAUTHENTICATED_GUEST,
                message = "Tài khoản Guest không thể ${permission.title.lowercase()}. Vui lòng đăng nhập và dùng gói Premium."
            )
        }
        if (summary.effectiveTier == ListeningTier.PREMIUM &&
            permission == AppPermission.CREATE_LIVE_JAM &&
            !config.premiumCanCreateLiveJam
        ) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Tính năng tạo phòng Live Jam đang tạm tắt trên cấu hình máy chủ."
            )
        }
        if (summary.isPremiumExpired) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.PREMIUM_EXPIRED,
                message = "Gói Premium đã hết hạn và hệ thống đã chuyển quyền về Free. Gia hạn Premium để tiếp tục ${permission.title.lowercase()}."
            )
        }
        if (summary.effectiveTier != ListeningTier.PREMIUM) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.PREMIUM_REQUIRED,
                message = "Tính năng '${permission.title}' chỉ hỗ trợ gói Premium (gói hiện tại: ${summary.effectiveTier.displayName})."
            )
        }
        return PermissionCheckResult.Allowed
    }

    private fun denyGuest(permission: AppPermission): PermissionCheckResult.Denied =
        PermissionCheckResult.Denied(
            reason = PermissionDenialReason.UNAUTHENTICATED_GUEST,
            message = "Tài khoản Guest không thể sử dụng '${permission.title}'. Vui lòng đăng nhập để tiếp tục."
        )
}

fun User?.accessSummary(nowMs: Long = System.currentTimeMillis()): AccountAccessSummary =
    PermissionChecker.summarize(this, nowMs)

fun User?.hasEffectivePremium(nowMs: Long = System.currentTimeMillis()): Boolean =
    PermissionChecker.resolveEffectiveTier(this, nowMs) == ListeningTier.PREMIUM &&
        PermissionChecker.resolveAccountStatus(this) == AccountStatus.ACTIVE

fun User?.hasAdminRole(role: AdminRole): Boolean =
    PermissionChecker.hasAdminRole(this, role)

fun User?.checkPermission(
    permission: AppPermission,
    targetArtistId: String? = null,
    config: TierQuotaConfig = TierQuotaConfig(),
    usage: DailyQuotaUsage = DailyQuotaUsage(),
    nowMs: Long = System.currentTimeMillis()
): PermissionCheckResult = PermissionChecker.check(this, permission, targetArtistId, config, usage, nowMs)
