package ntu.ntth.grandsoniq.core.auth

import androidx.annotation.StringRes
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.ModerationStatus
import ntu.ntth.grandsoniq.core.model.Publisher
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.User

enum class AppWorkspaceMode {
    LISTENER,
    ARTIST,
    PUBLISHER,
    EDITOR,
    ADMIN
}

/**
 * Gói dịch vụ nghe nhạc (tách biệt hoàn toàn với Role quản trị).
 * Nguồn dữ liệu: `users.listening_tier`, `tier_policies.tier_code`, `subscriptions`.
 */
enum class ListeningTier(
    val key: String,
    val displayName: String,
    @param:StringRes val displayNameRes: Int
) {
    GUEST("guest", "Guest", R.string.tier_guest),
    FREE("free", "Free", R.string.tier_free),
    PREMIUM("premium", "Premium", R.string.tier_premium);

    companion object {
        fun fromKey(raw: String?): ListeningTier? = when (raw?.trim()?.lowercase()) {
            "guest" -> GUEST
            "free" -> FREE
            "premium", "vip", "pro" -> PREMIUM
            else -> null
        }
    }
}

/**
 * Vai trò nghiệp vụ trong bảng `user_roles` (`role_code`: `artist` | `publisher` | `editor` | `admin`).
 * - Người nghe thông thường là User mặc định, KHÔNG có bản ghi trong `user_roles`.
 */
enum class AdminRole(
    val key: String,
    val displayName: String,
    @param:StringRes val displayNameRes: Int
) {
    ARTIST("artist", "Nghệ sĩ", R.string.role_artist),
    PUBLISHER("publisher", "Nhà phát hành", R.string.role_publisher),
    EDITOR("editor", "Biên tập viên", R.string.role_editor),
    ADMIN("admin", "Quản trị viên", R.string.role_admin);

    val isExemptFromPremium: Boolean
        get() = this == ARTIST || this == PUBLISHER || this == EDITOR || this == ADMIN

    companion object {
        fun fromKey(raw: String?): AdminRole? = when (raw?.trim()?.lowercase()) {
            "artist" -> ARTIST
            "publisher" -> PUBLISHER
            "editor" -> EDITOR
            "admin" -> ADMIN
            else -> null
        }

        /** 3 vai trò quản trị chính theo đặc tả phân quyền GrandSoniq. */
        val governanceRoles: List<AdminRole> = listOf(ARTIST, EDITOR, ADMIN)
    }
}

/**
 * Trạng thái tài khoản trong `users.account_status`.
 */
enum class AccountStatus(
    val key: String,
    val displayName: String,
    @param:StringRes val displayNameRes: Int
) {
    ACTIVE("active", "Đang hoạt động", R.string.account_status_active),
    LOCKED("locked", "Bị khóa", R.string.account_status_locked);

    companion object {
        fun fromKey(raw: String?): AccountStatus = when (raw?.trim()?.lowercase()) {
            "locked", "suspended", "disabled", "banned" -> LOCKED
            else -> ACTIVE
        }
    }
}

/**
 * Ma trận quyền thống nhất toàn hệ thống (User / Tier / Publisher / Editor / Admin).
 */
enum class AppPermission(
    val title: String,
    @param:StringRes val titleRes: Int
) {
    // 1. Quyền công khai & nghe thử
    BROWSE_CATALOG("Tìm kiếm & duyệt kho nhạc công khai", R.string.perm_browse_catalog),
    STREAM_PREVIEW_30S("Nghe thử theo chính sách preview", R.string.perm_stream_preview_30s),

    // 2. Quyền User & Chính sách Tier (`tier_policies`)
    STREAM_FULL_TRACK("Nghe nhạc trọn bài", R.string.perm_stream_full_track),
    STREAM_STANDARD("Nghe nhạc chất lượng chuẩn", R.string.perm_stream_standard),
    PLAY_PREMIUM_SONGS("Phát bài hát Premium", R.string.perm_play_premium_songs),
    STREAM_HIGH_QUALITY("Nghe nhạc chất lượng Cao (320 kbps)", R.string.perm_stream_high_quality),
    STREAM_LOSSLESS("Nghe nhạc chất lượng Lossless", R.string.perm_stream_lossless),
    SKIP_SONG("Bỏ qua bài hát", R.string.perm_skip_song),
    UNLIMITED_SKIPS("Bỏ qua bài hát không giới hạn", R.string.perm_unlimited_skips),
    REORDER_QUEUE("Sắp xếp thứ tự hàng đợi phát nhạc", R.string.perm_reorder_queue),
    DOWNLOAD_OFFLINE("Tải nhạc offline", R.string.perm_download_offline),
    AD_FREE("Nghe nhạc không quảng cáo", R.string.perm_ad_free),
    MANAGE_PERSONAL_LIBRARY("Yêu thích bài hát, lưu album/playlist & chỉnh sửa playlist", R.string.perm_manage_personal_library),
    IMPORT_PLAYLIST("Nhập playlist", R.string.perm_import_playlist),
    SOCIAL_INTERACT("Theo dõi nghệ sĩ, người dùng & tương tác", R.string.perm_social_interact),
    USE_BLEND("Sử dụng tính năng Blend", R.string.perm_use_blend),
    JOIN_LIVE_JAM("Tham gia phòng Live Jam", R.string.perm_join_live_jam),
    CREATE_LIVE_JAM("Tạo phòng Live Jam", R.string.perm_create_live_jam),
    GENERATE_AI_PLAYLIST("Tạo AI Playlist", R.string.perm_generate_ai_playlist),
    USE_MUSIC_DNA("Sử dụng Music DNA", R.string.perm_use_music_dna),
    MULTI_DEVICE_SYNC("Đồng bộ đa thiết bị", R.string.perm_multi_device_sync),
    SUBMIT_FEEDBACK_REPORT("Gửi góp ý & báo lỗi", R.string.perm_submit_feedback_report),
    EXPORT_PERSONAL_DATA("Xuất dữ liệu cá nhân", R.string.perm_export_personal_data),

    // 3. Quyền Artist (`user_roles.role_code = artist` + `managedArtistIds` / `artists.owner_uid`)
    MANAGE_OWN_ARTIST_PROFILE("Chỉnh sửa hồ sơ nghệ sĩ của mình", R.string.perm_manage_own_artist_profile),
    SUBMIT_ARTIST_CONTENT("Đăng bài hát & album thuộc quyền sở hữu", R.string.perm_submit_artist_content),
    MANAGE_OWN_ARTIST_CONTENT("Chỉnh sửa bài hát & album thuộc quyền sở hữu", R.string.perm_manage_own_artist_content),
    VIEW_OWN_ARTIST_ANALYTICS("Xem thống kê lượt nghe bài hát & album của mình", R.string.perm_view_own_artist_analytics),

    // 4. Quyền Publisher (`user_roles.role_code = publisher` + `publishers.representative_uid`)
    MANAGE_OWN_PUBLISHER_PROFILE("Quản lý thông tin đơn vị phát hành đại diện", R.string.perm_manage_own_publisher_profile),
    SUBMIT_PUBLISHER_CONTENT("Gửi bài hát & album mới lên hệ thống kiểm duyệt", R.string.perm_submit_publisher_content),
    MANAGE_PUBLISHER_CONTENT("Quản lý bài hát & album thuộc đơn vị phát hành", R.string.perm_manage_publisher_content),
    VIEW_OWN_PUBLISHER_ANALYTICS("Theo dõi trạng thái kiểm duyệt & thống kê của Publisher", R.string.perm_view_own_publisher_analytics),

    // 5. Quyền Editor (`user_roles.role_code = editor`)
    REVIEW_SUBMISSIONS("Phê duyệt hoặc từ chối bài hát & album chờ duyệt", R.string.perm_review_submissions),
    EDIT_ARTIST_PROFILES("Quản lý hồ sơ nghệ sĩ (Artists)", R.string.perm_edit_artist_profiles),
    MANAGE_EDITORIAL_PLAYLISTS("Quản lý playlist biên tập", R.string.perm_manage_editorial_playlists),
    MANAGE_HOME_BANNERS("Quản lý banner trang chủ", R.string.perm_manage_home_banners),
    EDIT_PLATFORM_CATALOG("Biên tập kho nhạc & playlist hệ thống", R.string.perm_edit_platform_catalog),
    REMOVE_VIOLATING_CONTENT("Duyệt và gỡ nội dung vi phạm", R.string.perm_remove_violating_content),
    HANDLE_FEEDBACK_REPORTS("Tiếp nhận & xử lý phản hồi, báo lỗi", R.string.perm_handle_feedback_reports),
    MODERATE_COMMENTS("Kiểm duyệt bình luận", R.string.perm_moderate_comments),

    // 6. Quyền Admin (`user_roles.role_code = admin`)
    MANAGE_USERS_AND_ROLES("Quản lý danh sách tài khoản User & vai trò", R.string.perm_manage_users_and_roles),
    LOCK_UNLOCK_ACCOUNTS("Khóa & mở khóa tài khoản người dùng", R.string.perm_lock_unlock_accounts),
    ASSIGN_REVOKE_ROLES("Cấp & thu hồi Role (Artist / Editor / Admin)", R.string.perm_assign_revoke_roles),
    MANAGE_PUBLISHERS("Quản lý đơn vị phát hành (Publishers)", R.string.perm_manage_publishers),
    MANAGE_ARTISTS("Quản lý danh mục nghệ sĩ hệ thống", R.string.perm_manage_artists),
    CONFIGURE_TIER_QUOTAS("Quản lý chính sách gói dịch vụ (Tier Policies)", R.string.perm_configure_tier_quotas),
    MANAGE_GENRES("Quản lý thể loại nhạc", R.string.perm_manage_genres),
    MANAGE_CHARTS("Quản lý bảng xếp hạng", R.string.perm_manage_charts),
    MONITOR_LIVE_JAM("Giám sát & đóng phòng Live Jam", R.string.perm_monitor_live_jam),
    VIEW_DATA_EXPORT_LOGS("Xem nhật ký xuất dữ liệu ẩn danh", R.string.perm_view_data_export_logs),
    VIEW_SUBSCRIPTIONS_AND_ORDERS("Theo dõi giao dịch & thuê bao người dùng", R.string.perm_view_subscriptions_and_orders),
    VIEW_AUDIT_LOGS("Xem nhật ký thao tác quản trị (Audit Log)", R.string.perm_view_audit_logs);

    val isAdminScoped: Boolean
        get() = when (this) {
            MANAGE_OWN_ARTIST_PROFILE,
            SUBMIT_ARTIST_CONTENT,
            MANAGE_OWN_ARTIST_CONTENT,
            VIEW_OWN_ARTIST_ANALYTICS,
            MANAGE_OWN_PUBLISHER_PROFILE,
            SUBMIT_PUBLISHER_CONTENT,
            MANAGE_PUBLISHER_CONTENT,
            VIEW_OWN_PUBLISHER_ANALYTICS,
            REVIEW_SUBMISSIONS,
            EDIT_ARTIST_PROFILES,
            MANAGE_EDITORIAL_PLAYLISTS,
            MANAGE_HOME_BANNERS,
            EDIT_PLATFORM_CATALOG,
            REMOVE_VIOLATING_CONTENT,
            HANDLE_FEEDBACK_REPORTS,
            MODERATE_COMMENTS,
            MANAGE_CHARTS,
            MANAGE_USERS_AND_ROLES,
            LOCK_UNLOCK_ACCOUNTS,
            ASSIGN_REVOKE_ROLES,
            MANAGE_PUBLISHERS,
            MANAGE_ARTISTS,
            MANAGE_GENRES,
            MONITOR_LIVE_JAM,
            VIEW_DATA_EXPORT_LOGS,
            CONFIGURE_TIER_QUOTAS,
            VIEW_SUBSCRIPTIONS_AND_ORDERS,
            VIEW_AUDIT_LOGS -> true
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

data class StringResArg(
    @param:StringRes val resId: Int,
    val lowercase: Boolean = false
)

sealed interface PermissionCheckResult {
    data object Allowed : PermissionCheckResult

    data class Denied(
        val reason: PermissionDenialReason,
        val message: String,
        val title: String = reasonTitle(reason),
        val requiredRoles: Set<AdminRole> = emptySet(),
        val quotaStatus: QuotaStatus? = null,
        @param:StringRes val titleRes: Int = reasonTitleRes(reason),
        @param:StringRes val messageRes: Int? = null,
        val messageArgs: List<Any> = emptyList(),
        val allowUpgradeAction: Boolean = reason != PermissionDenialReason.INSUFFICIENT_ROLE
    ) : PermissionCheckResult {
        fun resolveTitle(localeManager: AppLocaleManager): String =
            localeManager.getString(titleRes)

        fun resolveMessage(localeManager: AppLocaleManager): String {
            val resId = messageRes ?: return message
            if (messageArgs.isEmpty()) return localeManager.getString(resId)
            val resolvedArgs = messageArgs.map { arg ->
                when (arg) {
                    is StringResArg -> {
                        val s = localeManager.getString(arg.resId)
                        if (arg.lowercase) s.lowercase() else s
                    }
                    else -> arg
                }
            }.toTypedArray()
            return localeManager.getString(resId, *resolvedArgs)
        }

        fun localizedWith(localeManager: AppLocaleManager): Denied = copy(
            title = resolveTitle(localeManager),
            message = resolveMessage(localeManager)
        )
    }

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

        @StringRes
        fun reasonTitleRes(reason: PermissionDenialReason): Int = when (reason) {
            PermissionDenialReason.ACCOUNT_LOCKED -> R.string.denial_title_account_locked
            PermissionDenialReason.UNAUTHENTICATED_GUEST -> R.string.denial_title_guest
            PermissionDenialReason.PREVIEW_LIMIT_REACHED -> R.string.denial_title_preview_limit
            PermissionDenialReason.DAILY_QUOTA_EXCEEDED -> R.string.denial_title_quota_exceeded
            PermissionDenialReason.PREMIUM_REQUIRED -> R.string.denial_title_premium_required
            PermissionDenialReason.PREMIUM_EXPIRED -> R.string.denial_title_premium_expired
            PermissionDenialReason.INSUFFICIENT_ROLE -> R.string.denial_title_insufficient_role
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
    val managedArtistIds: Set<String> = emptySet(),
    val representedPublishers: List<Publisher>,
    val representedPublisherIds: Set<String>,
    val activePublisherIds: Set<String>,
    val accountStatus: AccountStatus,
    val isPremiumExpired: Boolean,
    val lockReason: String,
    val premiumUntil: Long?
) {
    val isGuest: Boolean get() = effectiveTier == ListeningTier.GUEST
    val isFree: Boolean get() = effectiveTier == ListeningTier.FREE
    val isLocked: Boolean get() = accountStatus == AccountStatus.LOCKED
    val isPremiumRoleExempt: Boolean get() = adminRoles.any { it.isExemptFromPremium }
    val isArtistRestrictedFromFriendsAndLiveJam: Boolean
        get() = AdminRole.ARTIST in adminRoles && AdminRole.ADMIN !in adminRoles
    /** Editor và Admin không dùng các tính năng mạng xã hội cá nhân (Follow/Bạn bè/Blend/Live Jam cá nhân). */
    val isRestrictedFromPersonalSocial: Boolean
        get() = AdminRole.ADMIN in adminRoles || AdminRole.EDITOR in adminRoles
    /** Editor và Admin chỉ hiển thị cài đặt tài khoản/bảo mật cơ bản, ẩn các thiết lập người nghe. */
    val isRestrictedFromPersonalSettings: Boolean
        get() = AdminRole.ADMIN in adminRoles || AdminRole.EDITOR in adminRoles
    /** Vai trò đơn cao nhất hiển thị trên Profile theo thứ tự ưu tiên: admin > editor > publisher > artist > user. */
    val highestPriorityRole: AdminRole?
        get() = when {
            AdminRole.ADMIN in adminRoles -> AdminRole.ADMIN
            AdminRole.EDITOR in adminRoles -> AdminRole.EDITOR
            AdminRole.PUBLISHER in adminRoles -> AdminRole.PUBLISHER
            AdminRole.ARTIST in adminRoles -> AdminRole.ARTIST
            else -> null
        }
    val hasEffectivePremium: Boolean get() = !isLocked && effectiveTier == ListeningTier.PREMIUM
    val hasElevatedRoles: Boolean get() = adminRoles.isNotEmpty()
    /** Tài khoản có phân quyền (Admin, Editor, Publisher, Artist) không dùng Music DNA, AI Playlist và tab Thư viện. */
    val isRestrictedFromPersonalDiscoveryAndLibrary: Boolean
        get() = hasElevatedRoles
    val requiresPremiumUpgrade: Boolean get() = !isGuest && !isLocked && !isPremiumRoleExempt && !hasEffectivePremium

    /** Không gian làm việc chính theo role (mỗi vai trò có workspace riêng; Artist vẫn giữ đầy đủ quyền nghe nhạc hiện tại). */
    val workspaceMode: AppWorkspaceMode
        get() = when {
            isLocked -> AppWorkspaceMode.LISTENER
            AdminRole.ADMIN in adminRoles -> AppWorkspaceMode.ADMIN
            AdminRole.EDITOR in adminRoles -> AppWorkspaceMode.EDITOR
            AdminRole.PUBLISHER in adminRoles -> AppWorkspaceMode.PUBLISHER
            AdminRole.ARTIST in adminRoles -> AppWorkspaceMode.ARTIST
            else -> AppWorkspaceMode.LISTENER
        }

    /** Chỉ Publisher và Admin bị tách sang Workspace riêng và chặn tính năng người nghe; User, Artist và Editor giữ trải nghiệm nghe nhạc. */
    val isStrictGovernanceWorkspace: Boolean
        get() = workspaceMode == AppWorkspaceMode.ADMIN || workspaceMode == AppWorkspaceMode.PUBLISHER
}

/**
 * Bộ kiểm tra phân quyền, chính sách gói & quy trình kiểm duyệt tập trung toàn hệ thống.
 * Không viết điều kiện phân quyền rải rác trong UI; mọi tầng UI / ViewModel / Repository đều gọi qua đây.
 */
object PermissionChecker {

    fun isRoleExemptFromPremium(user: User?): Boolean =
        user != null && user.adminRoles.any { it.isExemptFromPremium }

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
        if (user == null || isRoleExemptFromPremium(user)) return false
        val rawTier = resolveRawTier(user)
        if (rawTier != ListeningTier.PREMIUM) return false
        val expiry = user.premiumUntil ?: return false
        return expiry <= nowMs
    }

    fun resolveEffectiveTier(user: User?, nowMs: Long = System.currentTimeMillis()): ListeningTier {
        if (user == null) return ListeningTier.GUEST
        if (isRoleExemptFromPremium(user)) return ListeningTier.PREMIUM
        val rawTier = resolveRawTier(user)
        return when {
            rawTier == ListeningTier.PREMIUM && isPremiumExpired(user, nowMs) -> ListeningTier.FREE
            else -> rawTier
        }
    }

    fun resolveAdminRoles(user: User?): Set<AdminRole> {
        if (user == null) return emptySet()
        return user.adminRoles.toSet()
    }

    fun resolveAccountStatus(user: User?): AccountStatus =
        if (user == null) AccountStatus.ACTIVE else AccountStatus.fromKey(user.accountStatus)

    fun isLocked(user: User?): Boolean = resolveAccountStatus(user) == AccountStatus.LOCKED

    /**
     * Bảo vệ lớp người nghe (Protected Route & Playback Gate):
     * User, Artist, Editor và Publisher đều được dùng trình phát nhạc và xem detail/follow;
     * chỉ Admin bị chặn toàn bộ tính năng nghe nhạc trên ứng dụng.
     */
    fun checkCanAccessListenerFeatures(
        user: User?,
        nowMs: Long = System.currentTimeMillis()
    ): PermissionCheckResult {
        if (user != null && isLocked(user)) {
            return lockedDenial(summarize(user, nowMs))
        }
        val summary = summarize(user, nowMs)
        if (summary.workspaceMode == AppWorkspaceMode.ADMIN) {
            val roleLabel = summary.workspaceMode.name.lowercase().replaceFirstChar { it.uppercase() }
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Tài khoản $roleLabel chỉ sử dụng không gian quản trị/phát hành, không dùng tính năng nghe nhạc.",
                messageRes = R.string.denial_msg_governance_no_listener_access,
                messageArgs = listOf(roleLabel),
                allowUpgradeAction = false
            )
        }
        return PermissionCheckResult.Allowed
    }

    fun summarize(user: User?, nowMs: Long = System.currentTimeMillis()): AccountAccessSummary {
        val publishers = user?.representedPublishers.orEmpty()
            .filter { it.id.isNotBlank() && (it.representativeUid.isBlank() || it.representativeUid == user?.uid) }
        val artistIds = user?.managedArtistIds.orEmpty()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()
        return AccountAccessSummary(
            rawTier = resolveRawTier(user),
            effectiveTier = resolveEffectiveTier(user, nowMs),
            adminRoles = resolveAdminRoles(user),
            managedArtistIds = artistIds,
            representedPublishers = publishers,
            representedPublisherIds = publishers.map { it.id }.toSet(),
            activePublisherIds = publishers.filter { it.isActive }.map { it.id }.toSet(),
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
            QuotaType.AI_PLAYLIST -> when {
                user != null && user.adminRoles.isNotEmpty() -> 0
                tier == ListeningTier.GUEST -> 0
                tier == ListeningTier.FREE -> config.freeDailyAiPlaylistLimit.coerceAtLeast(0)
                ListeningTier.PREMIUM == tier -> config.premiumDailyAiPlaylistLimit.coerceAtLeast(config.freeDailyAiPlaylistLimit)
                else -> 0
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
        val seconds = config.previewSecondsFor(tier)
        return when {
            tier == ListeningTier.GUEST -> seconds.coerceAtLeast(1) * 1_000L
            else -> null // Người dùng đã đăng nhập được phát theo bài/gói (Premium full hoặc Free tiêu chuẩn)
        }
    }

    fun checkAudioQuality(
        user: User?,
        quality: AudioQuality,
        config: TierQuotaConfig = TierQuotaConfig(),
        nowMs: Long = System.currentTimeMillis()
    ): PermissionCheckResult {
        if (user != null && isLocked(user)) {
            return lockedDenial(summarize(user, nowMs))
        }
        val tier = resolveEffectiveTier(user, nowMs)
        val allowedQualities = config.allowedQualitiesFor(tier)
        if (quality in allowedQualities) {
            return PermissionCheckResult.Allowed
        }
        return when (quality) {
            AudioQuality.NORMAL -> check(user, AppPermission.STREAM_STANDARD, config = config, nowMs = nowMs)
            AudioQuality.HIGH -> check(user, AppPermission.STREAM_HIGH_QUALITY, config = config, nowMs = nowMs)
            AudioQuality.LOSSLESS -> check(user, AppPermission.STREAM_LOSSLESS, config = config, nowMs = nowMs)
        }
    }

    fun check(
        user: User?,
        permission: AppPermission,
        targetPublisherId: String? = null,
        config: TierQuotaConfig = TierQuotaConfig(),
        usage: DailyQuotaUsage = DailyQuotaUsage(),
        nowMs: Long = System.currentTimeMillis(),
        targetArtistId: String? = null
    ): PermissionCheckResult {
        val summary = summarize(user, nowMs)

        // Quy tắc bất biến: tài khoản bị khóa bị từ chối MỌI hành động hoạt động, kể cả Admin/Editor/Publisher.
        if (user != null && summary.isLocked) {
            return lockedDenial(summary)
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
                        message = "Tài khoản Khách chỉ được nghe thử ${config.guestPreviewSeconds} giây. Đăng nhập để nghe trọn bài.",
                        messageRes = R.string.denial_msg_guest_preview,
                        messageArgs = listOf(config.guestPreviewSeconds)
                    )
                } else {
                    PermissionCheckResult.Allowed
                }
            }

            AppPermission.PLAY_PREMIUM_SONGS,
            AppPermission.REORDER_QUEUE,
            AppPermission.DOWNLOAD_OFFLINE,
            AppPermission.AD_FREE -> checkPremiumTierPermission(user, summary, permission)

            AppPermission.STREAM_HIGH_QUALITY -> checkAudioQualityPolicyFlag(
                user = user,
                summary = summary,
                permission = permission,
                quality = AudioQuality.HIGH,
                config = config
            )

            AppPermission.STREAM_LOSSLESS -> checkAudioQualityPolicyFlag(
                user = user,
                summary = summary,
                permission = permission,
                quality = AudioQuality.LOSSLESS,
                config = config
            )

            AppPermission.UNLIMITED_SKIPS -> checkPremiumTierPermission(user, summary, permission)

            AppPermission.SKIP_SONG -> checkQuotaPermission(user, summary, QuotaType.SKIP_SONG, config, usage, nowMs)

            AppPermission.GENERATE_AI_PLAYLIST -> if (summary.isRestrictedFromPersonalDiscoveryAndLibrary) {
                PermissionCheckResult.Denied(
                    reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                    message = "Tài khoản phân quyền không sử dụng tính năng AI Playlist.",
                    allowUpgradeAction = false,
                    messageRes = R.string.denial_msg_role_no_ai_playlist
                )
            } else {
                checkQuotaPermission(user, summary, QuotaType.AI_PLAYLIST, config, usage, nowMs)
            }

            AppPermission.SOCIAL_INTERACT -> when {
                user == null -> denyGuest(permission)
                summary.isRestrictedFromPersonalSocial -> PermissionCheckResult.Denied(
                    reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                    message = "Vai trò quản trị không sử dụng tính năng theo dõi cá nhân.",
                    allowUpgradeAction = false,
                    messageRes = R.string.denial_msg_artist_no_friends_livejam
                )
                else -> PermissionCheckResult.Allowed
            }

            AppPermission.MANAGE_PERSONAL_LIBRARY,
            AppPermission.SUBMIT_FEEDBACK_REPORT,
            AppPermission.EXPORT_PERSONAL_DATA -> {
                if (user == null) denyGuest(permission) else PermissionCheckResult.Allowed
            }

            AppPermission.IMPORT_PLAYLIST -> checkTierPolicyFlag(
                user = user,
                summary = summary,
                permission = permission,
                enabledForFree = config.freeCanImportPlaylist,
                enabledForPremium = true
            )

            AppPermission.USE_BLEND -> if (summary.isArtistRestrictedFromFriendsAndLiveJam || summary.isRestrictedFromPersonalSocial) {
                PermissionCheckResult.Denied(
                    reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                    message = "Vai trò hiện tại không sử dụng mục Bạn bè và phòng Live Jam.",
                    allowUpgradeAction = false,
                    messageRes = R.string.denial_msg_artist_no_friends_livejam
                )
            } else {
                checkTierPolicyFlag(
                    user = user,
                    summary = summary,
                    permission = permission,
                    enabledForFree = config.freeCanUseBlend,
                    enabledForPremium = true
                )
            }

            AppPermission.JOIN_LIVE_JAM -> if (summary.isArtistRestrictedFromFriendsAndLiveJam || summary.isRestrictedFromPersonalSocial) {
                PermissionCheckResult.Denied(
                    reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                    message = "Vai trò hiện tại không sử dụng mục Bạn bè và phòng Live Jam.",
                    allowUpgradeAction = false,
                    messageRes = R.string.denial_msg_artist_no_friends_livejam
                )
            } else {
                checkTierPolicyFlag(
                    user = user,
                    summary = summary,
                    permission = permission,
                    enabledForFree = config.freeCanJoinLiveJam,
                    enabledForPremium = config.premiumCanJoinLiveJam
                )
            }

            AppPermission.CREATE_LIVE_JAM -> if (summary.isArtistRestrictedFromFriendsAndLiveJam || summary.isRestrictedFromPersonalSocial) {
                PermissionCheckResult.Denied(
                    reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                    message = "Vai trò hiện tại không sử dụng mục Bạn bè và phòng Live Jam.",
                    allowUpgradeAction = false,
                    messageRes = R.string.denial_msg_artist_no_friends_livejam
                )
            } else {
                checkTierPolicyFlag(
                    user = user,
                    summary = summary,
                    permission = permission,
                    enabledForFree = config.freeCanCreateLiveJam,
                    enabledForPremium = config.premiumCanCreateLiveJam
                )
            }

            AppPermission.USE_MUSIC_DNA -> if (summary.isRestrictedFromPersonalDiscoveryAndLibrary) {
                PermissionCheckResult.Denied(
                    reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                    message = "Tài khoản phân quyền không sử dụng tính năng Music DNA.",
                    allowUpgradeAction = false,
                    messageRes = R.string.denial_msg_role_no_music_dna
                )
            } else {
                checkTierPolicyFlag(
                    user = user,
                    summary = summary,
                    permission = permission,
                    enabledForFree = config.freeCanUseMusicDna,
                    enabledForPremium = config.premiumCanUseMusicDna
                )
            }

            AppPermission.MULTI_DEVICE_SYNC -> checkTierPolicyFlag(
                user = user,
                summary = summary,
                permission = permission,
                enabledForFree = config.freeCanMultiDeviceSync,
                enabledForPremium = config.premiumCanMultiDeviceSync
            )

            // Quyền Artist: chỉ được thao tác trên hồ sơ, bài hát & album thuộc sở hữu của chính mình
            AppPermission.MANAGE_OWN_ARTIST_PROFILE,
            AppPermission.SUBMIT_ARTIST_CONTENT,
            AppPermission.MANAGE_OWN_ARTIST_CONTENT,
            AppPermission.VIEW_OWN_ARTIST_ANALYTICS -> checkArtistPermission(
                user = user,
                summary = summary,
                permission = permission,
                targetArtistId = targetArtistId
            )

            // Quyền Publisher: chỉ cấp cho User có Role publisher + liên kết representative_uid hợp lệ & status = active
            // (hoặc Admin khi giám sát quản trị chung). Editor KHÔNG được dùng quyền này trừ khi kiêm Publisher hợp lệ.
            AppPermission.MANAGE_OWN_PUBLISHER_PROFILE,
            AppPermission.SUBMIT_PUBLISHER_CONTENT,
            AppPermission.MANAGE_PUBLISHER_CONTENT,
            AppPermission.VIEW_OWN_PUBLISHER_ANALYTICS -> checkPublisherPermission(
                user = user,
                summary = summary,
                permission = permission,
                targetPublisherId = targetPublisherId
            )

            // Quyền Editor: kiểm duyệt nội dung, biên tập nghệ sĩ/playlist/banner, gỡ vi phạm, xử lý phản hồi & cấu hình gói
            AppPermission.REVIEW_SUBMISSIONS,
            AppPermission.EDIT_ARTIST_PROFILES,
            AppPermission.MANAGE_EDITORIAL_PLAYLISTS,
            AppPermission.MANAGE_HOME_BANNERS,
            AppPermission.EDIT_PLATFORM_CATALOG,
            AppPermission.REMOVE_VIOLATING_CONTENT,
            AppPermission.HANDLE_FEEDBACK_REPORTS,
            AppPermission.MODERATE_COMMENTS,
            AppPermission.MANAGE_CHARTS -> checkEditorOrAdminPermission(user, summary, permission)

            // Quyền Admin: quản trị user, role, genres, tier_policies, audit logs, giao dịch & giám sát
            AppPermission.MANAGE_USERS_AND_ROLES,
            AppPermission.LOCK_UNLOCK_ACCOUNTS,
            AppPermission.ASSIGN_REVOKE_ROLES,
            AppPermission.MANAGE_PUBLISHERS,
            AppPermission.MANAGE_ARTISTS,
            AppPermission.MANAGE_GENRES,
            AppPermission.CONFIGURE_TIER_QUOTAS,
            AppPermission.MONITOR_LIVE_JAM,
            AppPermission.VIEW_DATA_EXPORT_LOGS,
            AppPermission.VIEW_SUBSCRIPTIONS_AND_ORDERS,
            AppPermission.VIEW_AUDIT_LOGS -> checkAdminOnlyPermission(user, summary, permission)
        }
    }

    /**
     * Kiểm tra quyền phát bài hát:
     * - Nội dung chưa `approved` không được phát công khai cho người nghe thông thường / Guest.
     * - Bài Premium yêu cầu gói Premium (hoặc nghe thử nếu là Guest).
     */
    fun checkCanPlaySong(
        user: User?,
        song: Song,
        config: TierQuotaConfig = TierQuotaConfig(),
        nowMs: Long = System.currentTimeMillis()
    ): PermissionCheckResult {
        if (user != null && isLocked(user)) {
            return lockedDenial(summarize(user, nowMs))
        }
        val summary = summarize(user, nowMs)
        val canPreviewUnapproved = AdminRole.ADMIN in summary.adminRoles ||
            AdminRole.EDITOR in summary.adminRoles ||
            (AdminRole.ARTIST in summary.adminRoles && (
                (song.submittedByUid.isNotBlank() && song.submittedByUid == user?.uid) ||
                    (song.artistId.isNotBlank() && song.artistId in summary.managedArtistIds) ||
                    song.artistIds.any { it in summary.managedArtistIds }
                )) ||
            (AdminRole.PUBLISHER in summary.adminRoles &&
                song.publisherId.isNotBlank() &&
                song.publisherId in summary.activePublisherIds)

        if (!song.isPubliclyApproved && !canPreviewUnapproved) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Bài hát đang ở trạng thái '${song.moderationStatus.displayName}' nên chưa được phát hành công khai.",
                messageRes = R.string.denial_msg_song_unapproved,
                messageArgs = listOf(StringResArg(song.moderationStatus.displayNameRes))
            )
        }

        val tier = summary.effectiveTier
        if (song.isPremium && tier != ListeningTier.PREMIUM) {
            return if (tier == ListeningTier.GUEST) {
                PermissionCheckResult.Allowed // Guest tự động giới hạn thời gian preview
            } else {
                check(user, AppPermission.PLAY_PREMIUM_SONGS, config = config, nowMs = nowMs)
            }
        }
        return PermissionCheckResult.Allowed
    }

    /**
     * Kiểm tra Publisher có đủ điều kiện gửi bài hát/album mới hay không:
     * 1. User active & có role `publisher`
     * 2. Publisher tồn tại, đúng `representative_uid == user.uid`
     * 3. Publisher có `status == active` (nếu `suspended` thì chặn gửi nội dung mới)
     */
    fun checkPublisherCanSubmitContent(
        user: User?,
        publisher: Publisher?,
        nowMs: Long = System.currentTimeMillis()
    ): PermissionCheckResult {
        if (user == null) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.UNAUTHENTICATED_GUEST,
                message = "Cần đăng nhập tài khoản Publisher để gửi nội dung.",
                requiredRoles = setOf(AdminRole.PUBLISHER),
                messageRes = R.string.denial_msg_pub_login
            )
        }
        val summary = summarize(user, nowMs)
        if (summary.isLocked) return lockedDenial(summary)
        if (AdminRole.PUBLISHER !in summary.adminRoles && AdminRole.ADMIN !in summary.adminRoles) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Chỉ tài khoản được cấp vai trò Publisher mới có thể gửi bài hát/album lên kiểm duyệt.",
                requiredRoles = setOf(AdminRole.PUBLISHER),
                messageRes = R.string.denial_msg_pub_role_required
            )
        }
        if (publisher == null || publisher.id.isBlank()) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Tài khoản chưa được liên kết với một Publisher hợp lệ.",
                requiredRoles = setOf(AdminRole.PUBLISHER),
                messageRes = R.string.denial_msg_pub_not_linked
            )
        }
        if (publisher.representativeUid != user.uid && AdminRole.ADMIN !in summary.adminRoles) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Bạn không phải người đại diện (representative_uid) của Publisher '${publisher.name}'.",
                requiredRoles = setOf(AdminRole.PUBLISHER),
                messageRes = R.string.denial_msg_pub_not_rep,
                messageArgs = listOf(publisher.name)
            )
        }
        if (!publisher.isActive) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Publisher '${publisher.name}' đang bị tạm đình chỉ nên không thể gửi nội dung mới.",
                messageRes = R.string.denial_msg_pub_suspended_submit,
                messageArgs = listOf(publisher.name)
            )
        }
        return PermissionCheckResult.Allowed
    }

    fun checkArtistCanEditProfile(
        user: User?,
        artist: Artist?,
        nowMs: Long = System.currentTimeMillis()
    ): PermissionCheckResult {
        val base = check(user, AppPermission.MANAGE_OWN_ARTIST_PROFILE, targetArtistId = artist?.id, nowMs = nowMs)
        if (base is PermissionCheckResult.Denied) return base
        val actor = user ?: return denyGuest(AppPermission.MANAGE_OWN_ARTIST_PROFILE)
        val summary = summarize(actor, nowMs)
        if (AdminRole.ADMIN in summary.adminRoles) return PermissionCheckResult.Allowed
        if (artist == null || artist.id.isBlank() ||
            (artist.ownerUid != actor.uid && artist.id !in summary.managedArtistIds)
        ) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Bạn chỉ được chỉnh sửa hồ sơ và nội dung thuộc quyền sở hữu của mình.",
                requiredRoles = setOf(AdminRole.ARTIST),
                messageRes = R.string.denial_msg_artist_not_owner
            )
        }
        return PermissionCheckResult.Allowed
    }

    fun checkArtistCanSubmitOrEditContent(
        user: User?,
        artistId: String,
        submittedByUid: String = "",
        isEdit: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): PermissionCheckResult {
        val permission = if (isEdit) AppPermission.MANAGE_OWN_ARTIST_CONTENT else AppPermission.SUBMIT_ARTIST_CONTENT
        val actor = user ?: return PermissionCheckResult.Denied(
            reason = PermissionDenialReason.UNAUTHENTICATED_GUEST,
            message = "Cần đăng nhập tài khoản Nghệ sĩ để thực hiện '${permission.title}'.",
            requiredRoles = setOf(AdminRole.ARTIST),
            messageRes = R.string.denial_msg_artist_login,
            messageArgs = listOf(StringResArg(permission.titleRes))
        )
        val summary = summarize(actor, nowMs)
        if (summary.isLocked) return lockedDenial(summary)
        if (AdminRole.ADMIN in summary.adminRoles) return PermissionCheckResult.Allowed
        if (AdminRole.ARTIST !in summary.adminRoles) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Bạn cần vai trò Nghệ sĩ (Artist) để thực hiện '${permission.title}'.",
                requiredRoles = setOf(AdminRole.ARTIST),
                messageRes = R.string.denial_msg_artist_role,
                messageArgs = listOf(StringResArg(permission.titleRes))
            )
        }
        val ownsByArtist = artistId.isNotBlank() && artistId in summary.managedArtistIds
        val ownsBySubmitter = isEdit && submittedByUid.isNotBlank() && submittedByUid == actor.uid
        if (!ownsByArtist && !ownsBySubmitter) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Bạn chỉ được chỉnh sửa hồ sơ và nội dung thuộc quyền sở hữu của mình.",
                requiredRoles = setOf(AdminRole.ARTIST),
                messageRes = R.string.denial_msg_artist_not_owner
            )
        }
        return PermissionCheckResult.Allowed
    }

    /**
     * Kiểm tra quy trình kiểm duyệt:
     * - Chỉ Editor hoặc Admin active mới được duyệt/từ chối/gỡ vi phạm.
     * - Artist/Publisher/người gửi KHÔNG ĐƯỢC tự phê duyệt nội dung của chính mình.
     * - Từ chối (`REJECTED`) hoặc Gỡ vi phạm (`REMOVED`) bắt buộc phải có `reviewNote`.
     */
    fun checkCanReviewSubmission(
        reviewer: User?,
        submittedByUid: String,
        targetPublisherId: String,
        nextStatus: ModerationStatus,
        reviewNote: String,
        nowMs: Long = System.currentTimeMillis(),
        targetArtistId: String = ""
    ): PermissionCheckResult {
        val perm = if (nextStatus == ModerationStatus.REMOVED) {
            AppPermission.REMOVE_VIOLATING_CONTENT
        } else {
            AppPermission.REVIEW_SUBMISSIONS
        }
        val baseCheck = check(reviewer, perm, nowMs = nowMs)
        if (baseCheck is PermissionCheckResult.Denied) return baseCheck
        val actor = reviewer ?: return denyGuest(perm)
        val summary = summarize(actor, nowMs)

        if (submittedByUid.isNotBlank() && submittedByUid == actor.uid && AdminRole.ADMIN !in summary.adminRoles) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Người gửi nội dung không được phép tự kiểm duyệt sản phẩm của chính mình.",
                messageRes = R.string.denial_msg_review_self_submit
            )
        }
        if (targetPublisherId.isNotBlank() &&
            targetPublisherId in summary.representedPublisherIds &&
            AdminRole.ADMIN !in summary.adminRoles
        ) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Đại diện Publisher không được tự phê duyệt nội dung thuộc đơn vị phát hành của mình.",
                messageRes = R.string.denial_msg_review_self_pub
            )
        }
        if (targetArtistId.isNotBlank() &&
            targetArtistId in summary.managedArtistIds &&
            AdminRole.ADMIN !in summary.adminRoles
        ) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Nghệ sĩ không được tự phê duyệt bài hát hoặc album của chính mình.",
                messageRes = R.string.denial_msg_review_self_artist
            )
        }
        if ((nextStatus == ModerationStatus.REJECTED || nextStatus == ModerationStatus.REMOVED) &&
            reviewNote.isBlank()
        ) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Khi từ chối kiểm duyệt, bắt buộc phải nhập lý do (review_note).",
                messageRes = R.string.denial_msg_review_reject_note
            )
        }
        return PermissionCheckResult.Allowed
    }

    fun require(
        user: User?,
        permission: AppPermission,
        targetPublisherId: String? = null,
        config: TierQuotaConfig = TierQuotaConfig(),
        usage: DailyQuotaUsage = DailyQuotaUsage(),
        nowMs: Long = System.currentTimeMillis(),
        targetArtistId: String? = null
    ): Result<Unit> = when (val result = check(user, permission, targetPublisherId, config, usage, nowMs, targetArtistId)) {
        PermissionCheckResult.Allowed -> Result.success(Unit)
        is PermissionCheckResult.Denied -> Result.failure(PermissionDeniedException(result))
    }

    private fun checkArtistPermission(
        user: User?,
        summary: AccountAccessSummary,
        permission: AppPermission,
        targetArtistId: String?
    ): PermissionCheckResult {
        if (user == null) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.UNAUTHENTICATED_GUEST,
                message = "Cần đăng nhập tài khoản Nghệ sĩ để thực hiện '${permission.title}'.",
                requiredRoles = setOf(AdminRole.ARTIST),
                messageRes = R.string.denial_msg_artist_login,
                messageArgs = listOf(StringResArg(permission.titleRes))
            )
        }
        val roles = summary.adminRoles
        if (AdminRole.ADMIN in roles) {
            return PermissionCheckResult.Allowed
        }
        if (AdminRole.ARTIST !in roles) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Bạn cần vai trò Nghệ sĩ (Artist) để thực hiện '${permission.title}'.",
                requiredRoles = setOf(AdminRole.ARTIST),
                messageRes = R.string.denial_msg_artist_role,
                messageArgs = listOf(StringResArg(permission.titleRes))
            )
        }
        if (summary.managedArtistIds.isEmpty()) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Tài khoản Nghệ sĩ chưa được liên kết với hồ sơ Artist nào.",
                requiredRoles = setOf(AdminRole.ARTIST),
                messageRes = R.string.denial_msg_artist_not_linked
            )
        }
        if (!targetArtistId.isNullOrBlank() && targetArtistId !in summary.managedArtistIds) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Bạn chỉ được chỉnh sửa hồ sơ và nội dung thuộc quyền sở hữu của mình.",
                requiredRoles = setOf(AdminRole.ARTIST),
                messageRes = R.string.denial_msg_artist_not_owner
            )
        }
        return PermissionCheckResult.Allowed
    }

    private fun checkPublisherPermission(
        user: User?,
        summary: AccountAccessSummary,
        permission: AppPermission,
        targetPublisherId: String?
    ): PermissionCheckResult {
        if (user == null) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.UNAUTHENTICATED_GUEST,
                message = "Cần đăng nhập tài khoản Publisher để thực hiện '${permission.title}'.",
                requiredRoles = setOf(AdminRole.PUBLISHER),
                messageRes = R.string.denial_msg_pub_action_login,
                messageArgs = listOf(StringResArg(permission.titleRes))
            )
        }
        val roles = summary.adminRoles
        if (AdminRole.ADMIN in roles) {
            return PermissionCheckResult.Allowed
        }
        if (AdminRole.PUBLISHER !in roles) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Bạn cần vai trò Publisher để thực hiện '${permission.title}'.",
                requiredRoles = setOf(AdminRole.PUBLISHER),
                messageRes = R.string.denial_msg_pub_action_role,
                messageArgs = listOf(StringResArg(permission.titleRes))
            )
        }
        if (summary.representedPublisherIds.isEmpty()) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Tài khoản Publisher chưa được gán vào đơn vị phát hành nào (publishers.representative_uid).",
                requiredRoles = setOf(AdminRole.PUBLISHER),
                messageRes = R.string.denial_msg_pub_no_org
            )
        }
        if (!targetPublisherId.isNullOrBlank()) {
            if (targetPublisherId !in summary.representedPublisherIds) {
                return PermissionCheckResult.Denied(
                    reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                    message = "Bạn chỉ được thao tác trên nội dung thuộc Publisher do mình đại diện.",
                    requiredRoles = setOf(AdminRole.PUBLISHER),
                    messageRes = R.string.denial_msg_pub_not_owner
                )
            }
            if (targetPublisherId !in summary.activePublisherIds &&
                permission != AppPermission.VIEW_OWN_PUBLISHER_ANALYTICS
            ) {
                return PermissionCheckResult.Denied(
                    reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                    message = "Đơn vị phát hành đang bị tạm đình chỉ (suspended), không thể gửi hoặc chỉnh sửa nội dung.",
                    requiredRoles = setOf(AdminRole.PUBLISHER),
                    messageRes = R.string.denial_msg_pub_suspended_manage
                )
            }
        } else if (summary.activePublisherIds.isEmpty() && permission != AppPermission.VIEW_OWN_PUBLISHER_ANALYTICS) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Các đơn vị phát hành đại diện đều đang bị tạm đình chỉ (suspended).",
                requiredRoles = setOf(AdminRole.PUBLISHER),
                messageRes = R.string.denial_msg_pub_all_suspended
            )
        }
        return PermissionCheckResult.Allowed
    }

    private fun checkEditorOrAdminPermission(
        user: User?,
        summary: AccountAccessSummary,
        permission: AppPermission
    ): PermissionCheckResult {
        if (user == null) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.UNAUTHENTICATED_GUEST,
                message = "Cần đăng nhập tài khoản Editor hoặc Admin để thực hiện '${permission.title}'.",
                requiredRoles = setOf(AdminRole.EDITOR, AdminRole.ADMIN),
                messageRes = R.string.denial_msg_editor_login,
                messageArgs = listOf(StringResArg(permission.titleRes))
            )
        }
        val allowed = AdminRole.EDITOR in summary.adminRoles || AdminRole.ADMIN in summary.adminRoles
        return if (allowed) {
            PermissionCheckResult.Allowed
        } else {
            PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Không đủ quyền: thao tác '${permission.title}' yêu cầu vai trò Editor hoặc Admin.",
                requiredRoles = setOf(AdminRole.EDITOR, AdminRole.ADMIN),
                messageRes = R.string.denial_msg_editor_role,
                messageArgs = listOf(StringResArg(permission.titleRes))
            )
        }
    }

    private fun checkAdminOnlyPermission(
        user: User?,
        summary: AccountAccessSummary,
        permission: AppPermission
    ): PermissionCheckResult {
        if (user == null) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.UNAUTHENTICATED_GUEST,
                message = "Cần đăng nhập tài khoản Admin để thực hiện thao tác quản trị hệ thống.",
                requiredRoles = setOf(AdminRole.ADMIN),
                messageRes = R.string.denial_msg_admin_login
            )
        }
        return if (AdminRole.ADMIN in summary.adminRoles) {
            PermissionCheckResult.Allowed
        } else {
            PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Không đủ quyền: chỉ Admin mới được thực hiện '${permission.title}'.",
                requiredRoles = setOf(AdminRole.ADMIN),
                messageRes = R.string.denial_msg_admin_role,
                messageArgs = listOf(StringResArg(permission.titleRes))
            )
        }
    }

    private fun checkAudioQualityPolicyFlag(
        user: User?,
        summary: AccountAccessSummary,
        permission: AppPermission,
        quality: AudioQuality,
        config: TierQuotaConfig
    ): PermissionCheckResult {
        if (user == null) return denyGuest(permission)
        if (quality in config.allowedQualitiesFor(summary.effectiveTier)) {
            return PermissionCheckResult.Allowed
        }
        return PermissionCheckResult.Denied(
            reason = if (summary.isPremiumExpired) {
                PermissionDenialReason.PREMIUM_EXPIRED
            } else {
                PermissionDenialReason.PREMIUM_REQUIRED
            },
            message = "Chất lượng ${quality.label} không được mở cho gói ${summary.effectiveTier.displayName} theo chính sách hệ thống (tier_policies).",
            messageRes = R.string.denial_msg_quality_tier,
            messageArgs = listOf(
                StringResArg(quality.labelRes),
                StringResArg(summary.effectiveTier.displayNameRes)
            )
        )
    }

    private fun checkTierPolicyFlag(
        user: User?,
        summary: AccountAccessSummary,
        permission: AppPermission,
        enabledForFree: Boolean,
        enabledForPremium: Boolean
    ): PermissionCheckResult {
        if (user == null) return denyGuest(permission)
        val allowed = when (summary.effectiveTier) {
            ListeningTier.GUEST -> false
            ListeningTier.FREE -> enabledForFree
            ListeningTier.PREMIUM -> enabledForPremium
        }
        if (allowed) return PermissionCheckResult.Allowed
        if (summary.effectiveTier == ListeningTier.PREMIUM && !enabledForPremium) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Tính năng '${permission.title}' đang tạm tắt trên cấu hình tier_policies.",
                messageRes = R.string.denial_msg_policy_disabled,
                messageArgs = listOf(StringResArg(permission.titleRes))
            )
        }
        return PermissionCheckResult.Denied(
            reason = if (summary.isPremiumExpired) {
                PermissionDenialReason.PREMIUM_EXPIRED
            } else {
                PermissionDenialReason.PREMIUM_REQUIRED
            },
            message = "Tính năng '${permission.title}' chỉ khả dụng với gói Premium theo cấu hình tier_policies.",
            messageRes = R.string.denial_msg_policy_premium_only,
            messageArgs = listOf(StringResArg(permission.titleRes))
        )
    }

    private fun checkQuotaPermission(
        user: User?,
        summary: AccountAccessSummary,
        quotaType: QuotaType,
        config: TierQuotaConfig,
        usage: DailyQuotaUsage,
        nowMs: Long
    ): PermissionCheckResult {
        val permissionForQuota = if (quotaType == QuotaType.AI_PLAYLIST) {
            AppPermission.GENERATE_AI_PLAYLIST
        } else {
            AppPermission.SKIP_SONG
        }
        val requiresPremiumForFeature =
            quotaType == QuotaType.AI_PLAYLIST && config.freeDailyAiPlaylistLimit <= 0

        if (user == null) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.UNAUTHENTICATED_GUEST,
                message = when {
                    requiresPremiumForFeature ->
                        "Tài khoản Guest không thể ${permissionForQuota.title.lowercase()}. Vui lòng đăng nhập và dùng gói Premium."
                    quotaType == QuotaType.AI_PLAYLIST ->
                        "Tài khoản Guest không thể tạo AI Playlist. Vui lòng đăng nhập."
                    else ->
                        "Guest đang dùng chế độ nghe thử ${config.guestPreviewSeconds} giây. Đăng nhập để nghe và chuyển bài đầy đủ."
                },
                quotaStatus = quotaStatus(null, quotaType, config, usage, nowMs),
                messageRes = when {
                    requiresPremiumForFeature -> R.string.denial_msg_premium_guest
                    quotaType == QuotaType.AI_PLAYLIST -> R.string.denial_msg_quota_guest_ai
                    else -> R.string.denial_msg_quota_guest_skip
                },
                messageArgs = when {
                    requiresPremiumForFeature -> listOf(StringResArg(permissionForQuota.titleRes, lowercase = true))
                    quotaType == QuotaType.AI_PLAYLIST -> emptyList()
                    else -> listOf(config.guestPreviewSeconds)
                }
            )
        }
        val status = quotaStatus(user, quotaType, config, usage, nowMs)
        if (status.isExhausted) {
            val limit = status.dailyLimit ?: 0
            if (limit <= 0 && summary.effectiveTier != ListeningTier.PREMIUM) {
                val premiumResult = checkPremiumTierPermission(user, summary, permissionForQuota)
                return if (premiumResult is PermissionCheckResult.Denied) {
                    premiumResult.copy(quotaStatus = status)
                } else {
                    premiumResult
                }
            }
            val hint = when {
                summary.isPremiumExpired -> "Gói Premium đã hết hạn nên hạn mức tạm chuyển về Free ($limit lượt/ngày). Gia hạn Premium để mở giới hạn."
                summary.effectiveTier == ListeningTier.FREE -> "Gói Free đã dùng hết $limit/$limit lượt ${quotaType.displayName.lowercase()} hôm nay. Nâng cấp Premium để có hạn mức cao hơn."
                else -> "Bạn đã đạt hạn mức ${quotaType.displayName.lowercase()} hôm nay ($limit lượt/ngày). Vui lòng quay lại vào ngày mai."
            }
            val (msgRes, msgArgs) = when {
                summary.isPremiumExpired -> R.string.denial_msg_quota_expired to listOf(limit)
                summary.effectiveTier == ListeningTier.FREE -> R.string.denial_msg_quota_free to listOf(
                    limit,
                    limit,
                    StringResArg(quotaType.displayNameRes, lowercase = true)
                )
                else -> R.string.denial_msg_quota_reached to listOf(
                    StringResArg(quotaType.displayNameRes, lowercase = true),
                    limit
                )
            }
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.DAILY_QUOTA_EXCEEDED,
                message = hint,
                quotaStatus = status,
                messageRes = msgRes,
                messageArgs = msgArgs,
                allowUpgradeAction = !summary.hasEffectivePremium
            )
        }
        return PermissionCheckResult.Allowed
    }

    private fun checkPremiumTierPermission(
        user: User?,
        summary: AccountAccessSummary,
        permission: AppPermission
    ): PermissionCheckResult {
        if (user == null) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.UNAUTHENTICATED_GUEST,
                message = "Tài khoản Guest không thể ${permission.title.lowercase()}. Vui lòng đăng nhập và dùng gói Premium.",
                messageRes = R.string.denial_msg_premium_guest,
                messageArgs = listOf(StringResArg(permission.titleRes, lowercase = true))
            )
        }
        if (summary.isPremiumExpired) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.PREMIUM_EXPIRED,
                message = "Gói Premium đã hết hạn và hệ thống đã chuyển quyền về Free. Gia hạn Premium để tiếp tục ${permission.title.lowercase()}.",
                messageRes = R.string.denial_msg_premium_expired,
                messageArgs = listOf(StringResArg(permission.titleRes, lowercase = true))
            )
        }
        if (summary.effectiveTier != ListeningTier.PREMIUM) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.PREMIUM_REQUIRED,
                message = "Tính năng '${permission.title}' chỉ hỗ trợ gói Premium (gói hiện tại: ${summary.effectiveTier.displayName}).",
                messageRes = R.string.denial_msg_premium_required,
                messageArgs = listOf(
                    StringResArg(permission.titleRes),
                    StringResArg(summary.effectiveTier.displayNameRes)
                )
            )
        }
        return PermissionCheckResult.Allowed
    }

    private fun lockedDenial(summary: AccountAccessSummary): PermissionCheckResult.Denied {
        val detail = summary.lockReason.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        return PermissionCheckResult.Denied(
            reason = PermissionDenialReason.ACCOUNT_LOCKED,
            message = "Tài khoản đã bị khóa$detail. Mọi thao tác bị tạm dừng.",
            messageRes = R.string.denial_msg_account_locked,
            messageArgs = listOf(detail)
        )
    }

    /** Guard tập trung kiểm tra vai trò (admin/editor/publisher/artist) dùng chung cho Repository/Service/UI. */
    fun requireRoles(
        user: User?,
        allowedRoles: Set<AdminRole>,
        actionTitle: String = "thao tác quản trị",
        nowMs: Long = System.currentTimeMillis()
    ): PermissionCheckResult {
        if (user == null) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.UNAUTHENTICATED_GUEST,
                message = "Vui lòng đăng nhập để thực hiện '$actionTitle'.",
                requiredRoles = allowedRoles,
                messageRes = R.string.denial_msg_guest_generic,
                messageArgs = listOf(actionTitle)
            )
        }
        val summary = summarize(user, nowMs)
        if (summary.isLocked) return lockedDenial(summary)
        if (allowedRoles.isNotEmpty() && summary.adminRoles.none { it in allowedRoles }) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Không đủ quyền thực hiện '$actionTitle'.",
                requiredRoles = allowedRoles
            )
        }
        return PermissionCheckResult.Allowed
    }

    /** Guard tập trung kiểm tra quyền sở hữu tài nguyên (bỏ qua nếu có role thuộc bypassRoles như Admin/Editor). */
    fun requireOwnership(
        user: User?,
        ownerUid: String? = null,
        publisherId: String? = null,
        artistIds: Collection<String> = emptyList(),
        bypassRoles: Set<AdminRole> = setOf(AdminRole.ADMIN),
        nowMs: Long = System.currentTimeMillis()
    ): PermissionCheckResult {
        if (user == null) {
            return PermissionCheckResult.Denied(
                reason = PermissionDenialReason.UNAUTHENTICATED_GUEST,
                message = "Vui lòng đăng nhập để tiếp tục."
            )
        }
        val summary = summarize(user, nowMs)
        if (summary.isLocked) return lockedDenial(summary)
        if (summary.adminRoles.any { it in bypassRoles }) return PermissionCheckResult.Allowed

        val cleanOwnerUid = ownerUid?.trim().orEmpty()
        val cleanPublisherId = publisherId?.trim().orEmpty()
        val cleanArtistIds = artistIds.map { it.trim() }.filter { it.isNotBlank() }

        val ownsByUid = cleanOwnerUid.isNotBlank() && cleanOwnerUid == user.uid
        val ownsByPublisher = cleanPublisherId.isNotBlank() &&
            AdminRole.PUBLISHER in summary.adminRoles &&
            cleanPublisherId in summary.representedPublisherIds
        val ownsByArtist = cleanArtistIds.isNotEmpty() &&
            AdminRole.ARTIST in summary.adminRoles &&
            cleanArtistIds.any { it in summary.managedArtistIds }

        return if (ownsByUid || ownsByPublisher || ownsByArtist) {
            PermissionCheckResult.Allowed
        } else {
            PermissionCheckResult.Denied(
                reason = PermissionDenialReason.INSUFFICIENT_ROLE,
                message = "Bạn không có quyền truy cập hoặc chỉnh sửa dữ liệu thuộc phạm vi người khác.",
                requiredRoles = bypassRoles
            )
        }
    }

    private fun denyGuest(permission: AppPermission): PermissionCheckResult.Denied =
        PermissionCheckResult.Denied(
            reason = PermissionDenialReason.UNAUTHENTICATED_GUEST,
            message = "Tài khoản Guest không thể sử dụng '${permission.title}'. Vui lòng đăng nhập để tiếp tục.",
            messageRes = R.string.denial_msg_guest_generic,
            messageArgs = listOf(StringResArg(permission.titleRes))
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
    targetPublisherId: String? = null,
    config: TierQuotaConfig = TierQuotaConfig(),
    usage: DailyQuotaUsage = DailyQuotaUsage(),
    nowMs: Long = System.currentTimeMillis()
): PermissionCheckResult = PermissionChecker.check(this, permission, targetPublisherId, config, usage, nowMs)
