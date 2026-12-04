package ntu.ntth.grandsoniq.core.auth

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.network.toUserSafe
import ntu.ntth.grandsoniq.feature.auth.data.AuthRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Nguồn chân lý (single source of truth) quản lý trạng thái phân quyền người dùng toàn ứng dụng.
 * Đồng bộ realtime với FirebaseAuth + `users/{uid}` trên Firestore.
 */
@Singleton
class AccessControlManager @Inject constructor(
    private val authRepository: AuthRepository,
    private val tierConfigAndQuotaRepository: TierConfigAndQuotaRepository,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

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
            }
        }
    }

    fun currentAccessSummary(nowMs: Long = System.currentTimeMillis()): AccountAccessSummary =
        PermissionChecker.summarize(_currentUser.value, nowMs)

    fun currentTierConfig(): TierQuotaConfig = tierConfigAndQuotaRepository.currentConfig()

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

    fun check(
        permission: AppPermission,
        targetArtistId: String? = null,
        emitDenialEvent: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): PermissionCheckResult {
        val result = PermissionChecker.check(
            user = _currentUser.value,
            permission = permission,
            targetArtistId = targetArtistId,
            config = currentTierConfig(),
            usage = currentDailyUsage(nowMs),
            nowMs = nowMs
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
        val result = PermissionChecker.checkAudioQuality(
            user = _currentUser.value,
            quality = quality,
            config = currentTierConfig(),
            nowMs = nowMs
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
        val result = PermissionChecker.checkCanPlaySong(
            user = _currentUser.value,
            song = song,
            config = currentTierConfig(),
            nowMs = nowMs
        )
        if (emitDenialEvent && result is PermissionCheckResult.Denied) {
            _denialEvents.tryEmit(result)
        }
        return result
    }

    /**
     * Kiểm tra & ghi nhận 1 lượt Skip bài hát theo hạn mức ngày (gói Free bị giới hạn, Premium không giới hạn).
     */
    fun tryConsumeSkip(
        emitDenialEvent: Boolean = true,
        nowMs: Long = System.currentTimeMillis()
    ): PermissionCheckResult {
        val user = _currentUser.value
        val tier = PermissionChecker.resolveEffectiveTier(user, nowMs)
        // Guest được chuyển qua lại bài để nghe thử 30s
        if (tier == ListeningTier.GUEST && !PermissionChecker.isLocked(user)) {
            return PermissionCheckResult.Allowed
        }
        val result = tierConfigAndQuotaRepository.tryReserveQuotaSync(
            user = user,
            quotaType = QuotaType.SKIP_SONG,
            nowMs = nowMs
        )
        if (emitDenialEvent && result is PermissionCheckResult.Denied) {
            _denialEvents.tryEmit(result)
        }
        return result
    }

    /**
     * Kiểm tra & tiêu thụ 1 lượt AI Playlist (hạn mức ngày theo gói, đọc từ Firestore config).
     */
    suspend fun tryConsumeAiPlaylist(emitDenialEvent: Boolean = true): PermissionCheckResult {
        val freshUser = fetchFreshUser()
        val result = tierConfigAndQuotaRepository.consumeQuota(
            user = freshUser,
            quotaType = QuotaType.AI_PLAYLIST
        )
        if (emitDenialEvent && result is PermissionCheckResult.Denied) {
            _denialEvents.tryEmit(result)
        }
        return result
    }

    fun reportDenial(denied: PermissionCheckResult.Denied) {
        _denialEvents.tryEmit(denied)
    }

    fun hasEffectivePremium(nowMs: Long = System.currentTimeMillis()): Boolean =
        _currentUser.value.hasEffectivePremium(nowMs)

    /**
     * Đồng bộ lại document `users/{uid}` từ Firestore trước khi thực hiện thao tác ghi quan trọng.
     */
    suspend fun requireFresh(
        permission: AppPermission,
        targetArtistId: String? = null,
        emitDenialEvent: Boolean = true
    ): User? {
        val freshUser = fetchFreshUser()
        when (val check = PermissionChecker.check(
            user = freshUser,
            permission = permission,
            targetArtistId = targetArtistId,
            config = currentTierConfig(),
            usage = currentDailyUsage()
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

    suspend fun fetchFreshUser(): User? {
        val uid = auth.currentUser?.uid ?: run {
            _currentUser.value = null
            return null
        }
        val doc = runCatching {
            firestore.collection("users").document(uid).get().await()
        }.getOrNull()
        val parsed = doc?.toUserSafe() ?: _currentUser.value
        if (parsed != null) {
            _currentUser.value = parsed
        }
        return parsed
    }

    suspend fun attemptSelfPrivilegeEscalationTest(): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.success("Guest chưa đăng nhập: client lẫn server đều từ chối sửa quyền.")
        return runCatching {
            firestore.collection("users").document(uid)
                .update(
                    mapOf(
                        "listeningTier" to "premium",
                        "isPremium" to true,
                        "adminRoles" to listOf("admin")
                    )
                )
                .await()
            "CẢNH BÁO: Ghi trực tiếp thành công — hãy triển khai file firestore.rules lên Firebase!"
        }.recover { err ->
            val msg = err.localizedMessage.orEmpty()
            if (msg.contains("PERMISSION_DENIED", ignoreCase = true) ||
                msg.contains("Missing or insufficient permissions", ignoreCase = true)
            ) {
                "An toàn (Server chặn thành công): Firestore Security Rules trả về PERMISSION_DENIED khi người dùng tự nâng gói hoặc tự gán role."
            } else {
                "Bị từ chối trên server: $msg"
            }
        }
    }

    suspend fun attemptQuotaResetTamperTest(): Result<String> =
        tierConfigAndQuotaRepository.attemptQuotaResetTamperTest()
}
