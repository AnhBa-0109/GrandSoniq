package ntu.ntth.grandsoniq.core.auth

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.network.toPublisherSafe
import ntu.ntth.grandsoniq.core.network.toUserRoleSafe
import ntu.ntth.grandsoniq.core.network.toUserSafe
import ntu.ntth.grandsoniq.feature.auth.data.AuthRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Nguồn chân lý (single source of truth) quản lý trạng thái phân quyền người dùng toàn ứng dụng.
 * Đồng bộ realtime với FirebaseAuth + `users/{uid}` + `user_roles` + `publishers` trên Firestore.
 */
@Singleton
class AccessControlManager @Inject constructor(
    private val authRepository: AuthRepository,
    private val tierConfigAndQuotaRepository: TierConfigAndQuotaRepository,
    private val appLocaleManager: AppLocaleManager,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    @Volatile
    private var lastSyncedAtMs: Long = 0L
    @Volatile
    private var lastSyncedUid: String? = null

    val tierConfig: StateFlow<TierQuotaConfig> = tierConfigAndQuotaRepository.config
    val dailyUsage: StateFlow<DailyQuotaUsage> = tierConfigAndQuotaRepository.dailyUsage

    val accessSummary: StateFlow<AccountAccessSummary> = combine(
        _currentUser,
        tierConfig
    ) { user, _ ->
        PermissionChecker.summarize(user)
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = PermissionChecker.summarize(null)
    )

    private val _denialEvents = MutableSharedFlow<PermissionCheckResult.Denied>(extraBufferCapacity = 8)
    val denialEvents: SharedFlow<PermissionCheckResult.Denied> = _denialEvents.asSharedFlow()

    init {
        scope.launch {
            authRepository.observeCurrentUser().collect { synced ->
                _currentUser.value = synced
                lastSyncedUid = synced?.uid
                lastSyncedAtMs = if (synced != null) System.currentTimeMillis() else 0L
            }
        }
    }

    fun currentAccessSummary(nowMs: Long = System.currentTimeMillis()): AccountAccessSummary =
        PermissionChecker.summarize(_currentUser.value, nowMs)

    fun currentTierConfig(): TierQuotaConfig = tierConfigAndQuotaRepository.currentConfig()

    fun refreshTierPolicies() = tierConfigAndQuotaRepository.refreshPoliciesNow()

    fun applyTierConfigUpdate(updated: TierQuotaConfig) = tierConfigAndQuotaRepository.applyLocalPolicyUpdate(updated)

    fun currentDailyUsage(nowMs: Long = System.currentTimeMillis()): DailyQuotaUsage =
        tierConfigAndQuotaRepository.currentUsage(nowMs)

    fun currentPreviewLimitMs(nowMs: Long = System.currentTimeMillis()): Long? =
        PermissionChecker.resolvePreviewLimitMs(_currentUser.value, currentTierConfig(), nowMs)

    fun quotaStatus(
        quotaType: QuotaType,
        nowMs: Long = System.currentTimeMillis()
    ): QuotaStatus = PermissionChecker.quotaStatus(
        user = _currentUser.value,
        quotaType = quotaType,
        config = currentTierConfig(),
        usage = currentDailyUsage(nowMs),
        nowMs = nowMs
    )

    private fun localizeResult(result: PermissionCheckResult): PermissionCheckResult =
        when (result) {
            is PermissionCheckResult.Denied -> result.localizedWith(appLocaleManager)
            PermissionCheckResult.Allowed -> result
        }

    fun check(
        permission: AppPermission,
        targetPublisherId: String? = null,
        emitDenialEvent: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
        targetArtistId: String? = null
    ): PermissionCheckResult {
        val result = localizeResult(
            PermissionChecker.check(
                user = _currentUser.value,
                permission = permission,
                targetPublisherId = targetPublisherId,
                config = currentTierConfig(),
                usage = currentDailyUsage(nowMs),
                nowMs = nowMs,
                targetArtistId = targetArtistId
            )
        )
        if (emitDenialEvent && result is PermissionCheckResult.Denied) {
            _denialEvents.tryEmit(result)
        }
        return result
    }

    fun checkAudioQuality(
        quality: AudioQuality,
        emitDenialEvent: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): PermissionCheckResult {
        val result = localizeResult(
            PermissionChecker.checkAudioQuality(
                user = _currentUser.value,
                quality = quality,
                config = currentTierConfig(),
                nowMs = nowMs
            )
        )
        if (emitDenialEvent && result is PermissionCheckResult.Denied) {
            _denialEvents.tryEmit(result)
        }
        return result
    }

    fun checkCanAccessListenerFeatures(
        emitDenialEvent: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): PermissionCheckResult {
        val result = localizeResult(
            PermissionChecker.checkCanAccessListenerFeatures(
                user = _currentUser.value,
                nowMs = nowMs
            )
        )
        if (emitDenialEvent && result is PermissionCheckResult.Denied) {
            _denialEvents.tryEmit(result)
        }
        return result
    }

    fun checkCanPlaySong(
        song: Song,
        emitDenialEvent: Boolean = true,
        nowMs: Long = System.currentTimeMillis()
    ): PermissionCheckResult {
        val listenerAccess = checkCanAccessListenerFeatures(emitDenialEvent = emitDenialEvent, nowMs = nowMs)
        if (listenerAccess is PermissionCheckResult.Denied) {
            return listenerAccess
        }
        val result = localizeResult(
            PermissionChecker.checkCanPlaySong(
                user = _currentUser.value,
                song = song,
                config = currentTierConfig(),
                nowMs = nowMs
            )
        )
        if (emitDenialEvent && result is PermissionCheckResult.Denied) {
            _denialEvents.tryEmit(result)
        }
        return result
    }

    fun tryConsumeSkip(
        emitDenialEvent: Boolean = true,
        nowMs: Long = System.currentTimeMillis()
    ): PermissionCheckResult {
        val user = _currentUser.value
        val tier = PermissionChecker.resolveEffectiveTier(user, nowMs)
        if (tier == ListeningTier.GUEST && !PermissionChecker.isLocked(user)) {
            return PermissionCheckResult.Allowed
        }
        val result = localizeResult(
            tierConfigAndQuotaRepository.tryReserveQuotaSync(
                user = user,
                quotaType = QuotaType.SKIP_SONG,
                nowMs = nowMs
            )
        )
        if (emitDenialEvent && result is PermissionCheckResult.Denied) {
            _denialEvents.tryEmit(result)
        }
        return result
    }

    suspend fun tryConsumeAiPlaylist(emitDenialEvent: Boolean = true): PermissionCheckResult {
        val freshUser = fetchFreshUser()
        val result = localizeResult(
            tierConfigAndQuotaRepository.consumeQuota(
                user = freshUser,
                quotaType = QuotaType.AI_PLAYLIST
            )
        )
        if (emitDenialEvent && result is PermissionCheckResult.Denied) {
            _denialEvents.tryEmit(result)
        }
        return result
    }

    fun reportDenial(denied: PermissionCheckResult.Denied) {
        _denialEvents.tryEmit(denied.localizedWith(appLocaleManager))
    }

    fun hasEffectivePremium(nowMs: Long = System.currentTimeMillis()): Boolean =
        _currentUser.value.hasEffectivePremium(nowMs)

    /**
     * Đồng bộ lại `users/{uid}`, `user_roles` và `publishers` từ Firestore trước mọi thao tác nhạy cảm.
     */
    suspend fun requireFresh(
        permission: AppPermission,
        targetPublisherId: String? = null,
        emitDenialEvent: Boolean = true,
        targetArtistId: String? = null
    ): User? {
        val includeAdminMetadata = permission !in NON_ADMIN_PERMISSIONS
        val freshUser = fetchFreshUser(includeAdminMetadata = includeAdminMetadata)
        when (val check = localizeResult(
            PermissionChecker.check(
                user = freshUser,
                permission = permission,
                targetPublisherId = targetPublisherId,
                config = currentTierConfig(),
                usage = currentDailyUsage(),
                targetArtistId = targetArtistId
            )
        )) {
            PermissionCheckResult.Allowed -> return freshUser
            is PermissionCheckResult.Denied -> {
                if (emitDenialEvent) {
                    _denialEvents.tryEmit(check)
                }
                throw PermissionDeniedException(check)
            }
        }
    }

    /**
     * Ưu tiên dùng state [User] đã được listener phiên đồng bộ trong vòng [maxStaleMs] cho thao tác thường ngày
     * (thả tim, theo dõi, quản lý playlist cá nhân), chỉ gọi Firestore khi thiếu phiên hoặc đã quá hạn.
     */
    suspend fun requireSessionFresh(
        permission: AppPermission,
        targetPublisherId: String? = null,
        emitDenialEvent: Boolean = true,
        maxStaleMs: Long = SESSION_FRESH_TTL_MS
    ): User? {
        val authUid = auth.currentUser?.uid
        val cachedUser = _currentUser.value
        val now = System.currentTimeMillis()
        val hasFreshSession = authUid != null &&
            cachedUser != null &&
            cachedUser.uid == authUid &&
            lastSyncedUid == authUid &&
            (now - lastSyncedAtMs) <= maxStaleMs
        val resolvedUser = if (hasFreshSession) {
            cachedUser
        } else {
            fetchFreshUser(includeAdminMetadata = permission !in NON_ADMIN_PERMISSIONS)
        }
        when (val check = localizeResult(
            PermissionChecker.check(
                user = resolvedUser,
                permission = permission,
                targetPublisherId = targetPublisherId,
                config = currentTierConfig(),
                usage = currentDailyUsage(now),
                nowMs = now
            )
        )) {
            PermissionCheckResult.Allowed -> return resolvedUser
            is PermissionCheckResult.Denied -> {
                if (emitDenialEvent) {
                    _denialEvents.tryEmit(check)
                }
                throw PermissionDeniedException(check)
            }
        }
    }

    /** Guard dùng chung theo tập vai trò, đồng bộ lại user từ Firestore trước khi cho phép thao tác. */
    suspend fun requireRoles(
        allowedRoles: Set<AdminRole>,
        actionTitle: String = "thao tác quản trị",
        emitDenialEvent: Boolean = true
    ): User {
        val freshUser = fetchFreshUser(includeAdminMetadata = true)
        when (val check = localizeResult(
            PermissionChecker.requireRoles(
                user = freshUser,
                allowedRoles = allowedRoles,
                actionTitle = actionTitle
            )
        )) {
            PermissionCheckResult.Allowed -> return freshUser!!
            is PermissionCheckResult.Denied -> {
                if (emitDenialEvent) _denialEvents.tryEmit(check)
                throw PermissionDeniedException(check)
            }
        }
    }

    /**
     * Guard theo tập vai trò cho tác vụ chỉ đọc (tải danh sách Studio, bảng xếp hạng, thể loại),
     * ưu tiên dùng phiên user đã đồng bộ realtime trong [maxStaleMs] để tránh gọi Firestore lặp lại.
     */
    suspend fun requireSessionRoles(
        allowedRoles: Set<AdminRole>,
        actionTitle: String = "thao tác quản trị",
        emitDenialEvent: Boolean = true,
        maxStaleMs: Long = SESSION_FRESH_TTL_MS
    ): User {
        val authUid = auth.currentUser?.uid
        val cachedUser = _currentUser.value
        val now = System.currentTimeMillis()
        val hasFreshSession = authUid != null &&
            cachedUser != null &&
            cachedUser.uid == authUid &&
            lastSyncedUid == authUid &&
            (now - lastSyncedAtMs) <= maxStaleMs
        val resolvedUser = if (hasFreshSession) {
            cachedUser
        } else {
            fetchFreshUser(includeAdminMetadata = true)
        }
        when (val check = localizeResult(
            PermissionChecker.requireRoles(
                user = resolvedUser,
                allowedRoles = allowedRoles,
                actionTitle = actionTitle
            )
        )) {
            PermissionCheckResult.Allowed -> return resolvedUser!!
            is PermissionCheckResult.Denied -> {
                if (emitDenialEvent) _denialEvents.tryEmit(check)
                throw PermissionDeniedException(check)
            }
        }
    }

    /** Guard dùng chung kiểm tra quyền sở hữu tài nguyên (ownerUid / publisherId / artistIds). */
    suspend fun requireOwnership(
        ownerUid: String? = null,
        publisherId: String? = null,
        artistIds: Collection<String> = emptyList(),
        bypassRoles: Set<AdminRole> = setOf(AdminRole.ADMIN),
        emitDenialEvent: Boolean = true
    ): User {
        val freshUser = fetchFreshUser(includeAdminMetadata = true)
        when (val check = localizeResult(
            PermissionChecker.requireOwnership(
                user = freshUser,
                ownerUid = ownerUid,
                publisherId = publisherId,
                artistIds = artistIds,
                bypassRoles = bypassRoles
            )
        )) {
            PermissionCheckResult.Allowed -> return freshUser!!
            is PermissionCheckResult.Denied -> {
                if (emitDenialEvent) _denialEvents.tryEmit(check)
                throw PermissionDeniedException(check)
            }
        }
    }

    suspend fun fetchFreshUser(includeAdminMetadata: Boolean = true): User? = coroutineScope {
        val uid = auth.currentUser?.uid ?: run {
            _currentUser.value = null
            lastSyncedUid = null
            lastSyncedAtMs = 0L
            return@coroutineScope null
        }
        val userDeferred = async {
            runCatching { firestore.collection("users").document(uid).get().await() }.getOrNull()
        }
        val rolesDeferred = if (includeAdminMetadata) {
            async {
                runCatching {
                    firestore.collection("user_roles")
                        .whereEqualTo("user_id", uid)
                        .get()
                        .await()
                }.getOrNull()
            }
        } else {
            null
        }
        val publishersDeferred = if (includeAdminMetadata) {
            async {
                runCatching {
                    firestore.collection("publishers")
                        .whereEqualTo("representative_uid", uid)
                        .get()
                        .await()
                }.getOrNull()
            }
        } else {
            null
        }
        val ownedArtistsDeferred = if (includeAdminMetadata) {
            async {
                runCatching {
                    firestore.collection("artists")
                        .whereEqualTo("owner_uid", uid)
                        .get()
                        .await()
                }.getOrNull()
            }
        } else {
            null
        }

        val baseUser = userDeferred.await()?.toUserSafe() ?: _currentUser.value ?: return@coroutineScope null
        val rolesSnap = rolesDeferred?.await()
        val pubsSnap = publishersDeferred?.await()
        val artistsSnap = ownedArtistsDeferred?.await()

        val resolvedRoles = if (rolesSnap != null && !rolesSnap.isEmpty) {
            rolesSnap.documents.mapNotNull { it.toUserRoleSafe()?.roleCode }.distinct()
        } else {
            baseUser.adminRoles
        }
        val resolvedPublishers = if (pubsSnap != null) {
            pubsSnap.documents.mapNotNull { it.toPublisherSafe() }
        } else {
            baseUser.representedPublishers
        }
        val ownedArtistIds = artistsSnap?.documents?.mapNotNull { it.id.takeIf(String::isNotBlank) }.orEmpty()
        val resolvedArtistIds = (baseUser.managedArtistIds + ownedArtistIds)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        val hydrated = baseUser.copy(
            adminRoles = resolvedRoles,
            managedArtistIds = resolvedArtistIds,
            representedPublishers = resolvedPublishers
        )
        _currentUser.value = hydrated
        lastSyncedUid = uid
        lastSyncedAtMs = System.currentTimeMillis()
        hydrated
    }

    private companion object {
        const val SESSION_FRESH_TTL_MS = 5L * 60_000L
        val NON_ADMIN_PERMISSIONS = setOf(
            AppPermission.BROWSE_CATALOG,
            AppPermission.STREAM_PREVIEW_30S,
            AppPermission.STREAM_FULL_TRACK,
            AppPermission.STREAM_STANDARD,
            AppPermission.PLAY_PREMIUM_SONGS,
            AppPermission.STREAM_HIGH_QUALITY,
            AppPermission.STREAM_LOSSLESS,
            AppPermission.SKIP_SONG,
            AppPermission.UNLIMITED_SKIPS,
            AppPermission.REORDER_QUEUE,
            AppPermission.DOWNLOAD_OFFLINE,
            AppPermission.AD_FREE,
            AppPermission.MANAGE_PERSONAL_LIBRARY,
            AppPermission.IMPORT_PLAYLIST,
            AppPermission.SOCIAL_INTERACT,
            AppPermission.USE_BLEND,
            AppPermission.JOIN_LIVE_JAM,
            AppPermission.CREATE_LIVE_JAM,
            AppPermission.GENERATE_AI_PLAYLIST,
            AppPermission.USE_MUSIC_DNA,
            AppPermission.MULTI_DEVICE_SYNC,
            AppPermission.SUBMIT_FEEDBACK_REPORT,
            AppPermission.EXPORT_PERSONAL_DATA
        )
    }

    suspend fun attemptSelfPrivilegeEscalationTest(): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.success(appLocaleManager.getString(R.string.security_test_guest_roles))
        val userEsc = runCatching {
            firestore.collection("users").document(uid)
                .update(mapOf("listening_tier" to "premium", "account_status" to "active"))
                .await()
            true
        }
        val roleEsc = runCatching {
            firestore.collection("user_roles").document("${uid}__admin")
                .set(mapOf("user_id" to uid, "role_code" to "admin", "granted_by" to uid))
                .await()
            true
        }
        if (userEsc.getOrDefault(false) || roleEsc.getOrDefault(false)) {
            return Result.success(
                appLocaleManager.getString(R.string.security_test_roles_warning)
            )
        }
        val err = userEsc.exceptionOrNull() ?: roleEsc.exceptionOrNull()
        val msg = err?.localizedMessage.orEmpty()
        return if (msg.contains("PERMISSION_DENIED", ignoreCase = true) ||
            msg.contains("Missing or insufficient permissions", ignoreCase = true)
        ) {
            Result.success(
                appLocaleManager.getString(R.string.security_test_roles_safe)
            )
        } else {
            Result.success(appLocaleManager.getString(R.string.security_test_server_rejected, msg))
        }
    }

    suspend fun attemptQuotaResetTamperTest(): Result<String> =
        tierConfigAndQuotaRepository.attemptQuotaResetTamperTest()
}
