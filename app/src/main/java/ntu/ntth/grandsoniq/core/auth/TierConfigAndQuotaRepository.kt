package ntu.ntth.grandsoniq.core.auth

import android.content.Context
import androidx.core.content.edit
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.network.toEpochMillis
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository quản lý:
 * 1. Cấu hình hạn mức từ Firestore (`app_config/listening_tiers`) — không hardcode cố định.
 * 2. Theo dõi & đồng bộ bộ đếm sử dụng theo ngày (`users/{uid}/daily_usage/{yyyy-MM-dd}`) chống vượt hạn mức.
 */
@Singleton
class TierConfigAndQuotaRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(loadCachedConfig())
    val config: StateFlow<TierQuotaConfig> = _config.asStateFlow()

    private val _dailyUsage = MutableStateFlow(DailyQuotaUsage())
    val dailyUsage: StateFlow<DailyQuotaUsage> = _dailyUsage.asStateFlow()

    private var configListener: ListenerRegistration? = null
    private var usageListener: ListenerRegistration? = null
    private var observedUid: String? = null
    private var observedDateKey: String? = null

    init {
        startConfigListener()
        auth.addAuthStateListener { firebaseAuth ->
            val uid = firebaseAuth.currentUser?.uid
            val todayKey = DailyQuotaUsage.currentUtcDateKey()
            if (uid != observedUid || todayKey != observedDateKey) {
                attachUsageListener(uid, todayKey)
            }
        }
        attachUsageListener(auth.currentUser?.uid, DailyQuotaUsage.currentUtcDateKey())
    }

    fun currentConfig(): TierQuotaConfig = _config.value

    fun currentUsage(nowMs: Long = System.currentTimeMillis()): DailyQuotaUsage {
        val todayKey = DailyQuotaUsage.currentUtcDateKey(nowMs)
        val current = _dailyUsage.value
        return if (current.dateKey == todayKey) {
            current
        } else {
            val reset = DailyQuotaUsage(dateKey = todayKey, updatedAt = nowMs)
            _dailyUsage.value = reset
            attachUsageListener(auth.currentUser?.uid, todayKey)
            reset
        }
    }

    /**
     * Tăng bộ đếm cục bộ ngay lập tức cho thao tác đồng bộ (ví dụ Skip bài hát),
     * đồng thời trả về trạng thái [PermissionCheckResult] sau khi kiểm tra hạn mức.
     */
    fun tryReserveQuotaSync(
        user: User?,
        quotaType: QuotaType,
        nowMs: Long = System.currentTimeMillis()
    ): PermissionCheckResult {
        val cfg = currentConfig()
        val usage = currentUsage(nowMs)
        val perm = when (quotaType) {
            QuotaType.SKIP_SONG -> AppPermission.SKIP_SONG
            QuotaType.AI_PLAYLIST -> AppPermission.GENERATE_AI_PLAYLIST
        }
        val check = PermissionChecker.check(
            user = user,
            permission = perm,
            config = cfg,
            usage = usage,
            nowMs = nowMs
        )
        if (check is PermissionCheckResult.Denied) return check

        val effectiveTier = PermissionChecker.resolveEffectiveTier(user, nowMs)
        if (quotaType == QuotaType.SKIP_SONG && effectiveTier == ListeningTier.PREMIUM) {
            return PermissionCheckResult.Allowed
        }

        val updated = usage.increment(quotaType, nowMs)
        _dailyUsage.value = updated
        if (user != null) {
            cacheUsageLocally(user.uid, updated)
            scope.launch {
                commitQuotaIncrementToFirestore(
                    uid = user.uid,
                    quotaType = quotaType,
                    expectedLimit = PermissionChecker.resolveDailyLimit(user, quotaType, cfg, nowMs),
                    dateKey = updated.dateKey
                )
            }
        }
        return PermissionCheckResult.Allowed
    }

    /**
     * Tiêu thụ 1 lượt quota bất đồng bộ có xác thực Transaction trên Firestore (dùng cho AI Playlist, v.v.).
     */
    suspend fun consumeQuota(
        user: User?,
        quotaType: QuotaType,
        nowMs: Long = System.currentTimeMillis()
    ): PermissionCheckResult {
        val cfg = currentConfig()
        val usage = currentUsage(nowMs)
        val perm = when (quotaType) {
            QuotaType.SKIP_SONG -> AppPermission.SKIP_SONG
            QuotaType.AI_PLAYLIST -> AppPermission.GENERATE_AI_PLAYLIST
        }
        val preCheck = PermissionChecker.check(
            user = user,
            permission = perm,
            config = cfg,
            usage = usage,
            nowMs = nowMs
        )
        if (preCheck is PermissionCheckResult.Denied) return preCheck

        val activeUser = user ?: return preCheck
        val effectiveTier = PermissionChecker.resolveEffectiveTier(activeUser, nowMs)
        if (quotaType == QuotaType.SKIP_SONG && effectiveTier == ListeningTier.PREMIUM) {
            return PermissionCheckResult.Allowed
        }

        val todayKey = DailyQuotaUsage.currentUtcDateKey(nowMs)
        val limit = PermissionChecker.resolveDailyLimit(activeUser, quotaType, cfg, nowMs)
        return commitQuotaIncrementToFirestore(
            uid = activeUser.uid,
            quotaType = quotaType,
            expectedLimit = limit,
            dateKey = todayKey
        )
    }

    /**
     * Chứng minh phía server (Security Rules) chặn client tự reset/giảm bộ đếm hoặc nâng limit.
     */
    suspend fun attemptQuotaResetTamperTest(): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.success("Guest chưa đăng nhập: không có tài liệu quota để ghi.")
        val todayKey = DailyQuotaUsage.currentUtcDateKey()
        return runCatching {
            firestore.collection(COLLECTION_USERS)
                .document(uid)
                .collection(SUBCOLLECTION_DAILY_USAGE)
                .document(todayKey)
                .set(
                    mapOf(
                        "dateKey" to todayKey,
                        "skipsUsed" to 0,
                        "aiPlaylistsUsed" to 0
                    ),
                    SetOptions.merge()
                )
                .await()
            "CẢNH BÁO: Reset quota thành công — cần deploy firestore.rules mới để chặn client giảm bộ đếm!"
        }.recover { err ->
            val msg = err.localizedMessage.orEmpty()
            if (msg.contains("PERMISSION_DENIED", ignoreCase = true) ||
                msg.contains("Missing or insufficient permissions", ignoreCase = true)
            ) {
                "An toàn (Server chặn thành công): Security Rules từ chối (PERMISSION_DENIED) khi client cố đặt lại lượt dùng về 0."
            } else {
                "Bị từ chối trên server: $msg"
            }
        }
    }

    private suspend fun commitQuotaIncrementToFirestore(
        uid: String,
        quotaType: QuotaType,
        expectedLimit: Int?,
        dateKey: String
    ): PermissionCheckResult {
        val docRef = firestore.collection(COLLECTION_USERS)
            .document(uid)
            .collection(SUBCOLLECTION_DAILY_USAGE)
            .document(dateKey)

        return try {
            val updatedUsage = firestore.runTransaction { tx ->
                val snap = tx.get(docRef)
                val skips = (snap.getLong("skipsUsed") ?: 0L).toInt().coerceAtLeast(0)
                val ai = (snap.getLong("aiPlaylistsUsed") ?: 0L).toInt().coerceAtLeast(0)
                val currentCount = if (quotaType == QuotaType.SKIP_SONG) skips else ai

                if (expectedLimit != null && currentCount >= expectedLimit) {
                    throw QuotaLimitReachedException(
                        QuotaStatus(
                            type = quotaType,
                            usedToday = currentCount,
                            dailyLimit = expectedLimit,
                            dateKey = dateKey
                        )
                    )
                }

                val nextSkips = if (quotaType == QuotaType.SKIP_SONG) skips + 1 else skips
                val nextAi = if (quotaType == QuotaType.AI_PLAYLIST) ai + 1 else ai
                tx.set(
                    docRef,
                    mapOf(
                        "uid" to uid,
                        "dateKey" to dateKey,
                        "skipsUsed" to nextSkips,
                        "aiPlaylistsUsed" to nextAi,
                        "updatedAt" to Timestamp.now()
                    ),
                    SetOptions.merge()
                )
                DailyQuotaUsage(
                    dateKey = dateKey,
                    skipsUsed = nextSkips,
                    aiPlaylistsUsed = nextAi,
                    updatedAt = System.currentTimeMillis()
                )
            }.await()

            _dailyUsage.value = updatedUsage
            cacheUsageLocally(uid, updatedUsage)
            PermissionCheckResult.Allowed
        } catch (reached: QuotaLimitReachedException) {
            _dailyUsage.update { cur ->
                val maxSkips = if (quotaType == QuotaType.SKIP_SONG) reached.status.usedToday else cur.skipsUsed
                val maxAi = if (quotaType == QuotaType.AI_PLAYLIST) reached.status.usedToday else cur.aiPlaylistsUsed
                cur.copy(dateKey = dateKey, skipsUsed = maxOf(cur.skipsUsed, maxSkips), aiPlaylistsUsed = maxOf(cur.aiPlaylistsUsed, maxAi))
            }
            PermissionCheckResult.Denied(
                reason = PermissionDenialReason.DAILY_QUOTA_EXCEEDED,
                message = "Đã hết ${reached.status.dailyLimit} lượt ${quotaType.displayName.lowercase()} hôm nay. Nâng cấp Premium hoặc quay lại vào ngày mai.",
                quotaStatus = reached.status
            )
        } catch (err: Exception) {
            val msg = err.localizedMessage.orEmpty()
            if (msg.contains("PERMISSION_DENIED", ignoreCase = true)) {
                PermissionCheckResult.Denied(
                    reason = PermissionDenialReason.DAILY_QUOTA_EXCEEDED,
                    message = "Máy chủ từ chối thao tác do vượt hạn mức ngày hoặc tài khoản không đủ quyền."
                )
            } else {
                // Nếu tạm mất kết nối, giữ bộ đếm cục bộ đã kiểm tra nghiêm ngặt theo DailyQuotaUsage
                PermissionCheckResult.Allowed
            }
        }
    }

    private fun startConfigListener() {
        configListener?.remove()
        configListener = firestore.collection(COLLECTION_APP_CONFIG)
            .document(DOC_LISTENING_TIERS)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
                val data = snapshot.data ?: return@addSnapshotListener
                val parsed = parseConfigMap(data, isFromServer = true)
                _config.value = parsed
                cacheConfigLocally(parsed)
            }
    }

    private fun attachUsageListener(uid: String?, dateKey: String) {
        usageListener?.remove()
        usageListener = null
        observedUid = uid
        observedDateKey = dateKey

        if (uid.isNullOrBlank()) {
            _dailyUsage.value = DailyQuotaUsage(dateKey = dateKey)
            return
        }

        _dailyUsage.value = loadCachedUsage(uid, dateKey)
        usageListener = firestore.collection(COLLECTION_USERS)
            .document(uid)
            .collection(SUBCOLLECTION_DAILY_USAGE)
            .document(dateKey)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
                val data = snapshot.data ?: return@addSnapshotListener
                val serverUsage = DailyQuotaUsage(
                    dateKey = (data["dateKey"] as? String)?.ifBlank { dateKey } ?: dateKey,
                    skipsUsed = (data["skipsUsed"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
                    aiPlaylistsUsed = (data["aiPlaylistsUsed"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
                    updatedAt = data["updatedAt"].toEpochMillis()
                )
                // Giữ giá trị lớn hơn trong cùng ngày để tránh giảm nhầm khi transaction đang ghi
                _dailyUsage.update { local ->
                    if (local.dateKey == serverUsage.dateKey) {
                        DailyQuotaUsage(
                            dateKey = serverUsage.dateKey,
                            skipsUsed = maxOf(local.skipsUsed, serverUsage.skipsUsed),
                            aiPlaylistsUsed = maxOf(local.aiPlaylistsUsed, serverUsage.aiPlaylistsUsed),
                            updatedAt = maxOf(local.updatedAt, serverUsage.updatedAt)
                        )
                    } else {
                        serverUsage
                    }
                }
                cacheUsageLocally(uid, _dailyUsage.value)
            }
    }

    private fun parseConfigMap(data: Map<String, Any?>, isFromServer: Boolean): TierQuotaConfig {
        fun numInt(key: String, default: Int): Int =
            (data[key] as? Number)?.toInt() ?: default

        fun boolFlag(key: String, default: Boolean): Boolean =
            (data[key] as? Boolean) ?: default

        fun qualities(key: String, defaults: Set<AudioQuality>): Set<AudioQuality> {
            val raw = (data[key] as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            if (raw.isEmpty()) return defaults
            val parsed = raw.mapNotNull { str ->
                AudioQuality.entries.firstOrNull { it.key.equals(str.trim(), ignoreCase = true) }
            }.toSet()
            return parsed.ifEmpty { defaults }
        }

        return TierQuotaConfig(
            guestPreviewSeconds = numInt("guestPreviewSeconds", 30).coerceIn(5, 180),
            freeDailySkipLimit = numInt("freeDailySkipLimit", 6).coerceAtLeast(0),
            freeDailyAiPlaylistLimit = numInt("freeDailyAiPlaylistLimit", 2).coerceAtLeast(0),
            premiumDailyAiPlaylistLimit = numInt("premiumDailyAiPlaylistLimit", 20).coerceAtLeast(1),
            freeAllowedQualities = qualities("freeAllowedQualities", setOf(AudioQuality.NORMAL)),
            premiumAllowedQualities = qualities(
                "premiumAllowedQualities",
                setOf(AudioQuality.NORMAL, AudioQuality.HIGH, AudioQuality.LOSSLESS)
            ),
            guestCanBrowseCatalog = boolFlag("guestCanBrowseCatalog", true),
            freeCanUseBlend = boolFlag("freeCanUseBlend", true),
            freeCanJoinLiveJam = boolFlag("freeCanJoinLiveJam", true),
            freeCanImportPlaylist = boolFlag("freeCanImportPlaylist", true),
            freeCanUseMusicDna = boolFlag("freeCanUseMusicDna", true),
            freeCanMultiDeviceSync = boolFlag("freeCanMultiDeviceSync", true),
            premiumCanCreateLiveJam = boolFlag("premiumCanCreateLiveJam", true),
            version = (data["version"] as? Number)?.toLong() ?: 1L,
            isFromServer = isFromServer
        )
    }

    private fun cacheConfigLocally(config: TierQuotaConfig) {
        val obj = JSONObject().apply {
            put("guestPreviewSeconds", config.guestPreviewSeconds)
            put("freeDailySkipLimit", config.freeDailySkipLimit)
            put("freeDailyAiPlaylistLimit", config.freeDailyAiPlaylistLimit)
            put("premiumDailyAiPlaylistLimit", config.premiumDailyAiPlaylistLimit)
            put("freeAllowedQualities", JSONArray(config.freeAllowedQualities.map { it.key }))
            put("premiumAllowedQualities", JSONArray(config.premiumAllowedQualities.map { it.key }))
            put("guestCanBrowseCatalog", config.guestCanBrowseCatalog)
            put("freeCanUseBlend", config.freeCanUseBlend)
            put("freeCanJoinLiveJam", config.freeCanJoinLiveJam)
            put("freeCanImportPlaylist", config.freeCanImportPlaylist)
            put("freeCanUseMusicDna", config.freeCanUseMusicDna)
            put("freeCanMultiDeviceSync", config.freeCanMultiDeviceSync)
            put("premiumCanCreateLiveJam", config.premiumCanCreateLiveJam)
            put("version", config.version)
        }
        prefs.edit { putString(KEY_CACHED_CONFIG, obj.toString()) }
    }

    private fun loadCachedConfig(): TierQuotaConfig {
        val raw = prefs.getString(KEY_CACHED_CONFIG, null) ?: return TierQuotaConfig()
        return runCatching {
            val obj = JSONObject(raw)
            val freeList = buildList {
                val arr = obj.optJSONArray("freeAllowedQualities")
                if (arr != null) for (i in 0 until arr.length()) add(arr.optString(i))
            }
            val premList = buildList {
                val arr = obj.optJSONArray("premiumAllowedQualities")
                if (arr != null) for (i in 0 until arr.length()) add(arr.optString(i))
            }
            parseConfigMap(
                mapOf(
                    "guestPreviewSeconds" to obj.optInt("guestPreviewSeconds", 30),
                    "freeDailySkipLimit" to obj.optInt("freeDailySkipLimit", 6),
                    "freeDailyAiPlaylistLimit" to obj.optInt("freeDailyAiPlaylistLimit", 2),
                    "premiumDailyAiPlaylistLimit" to obj.optInt("premiumDailyAiPlaylistLimit", 20),
                    "freeAllowedQualities" to freeList,
                    "premiumAllowedQualities" to premList,
                    "guestCanBrowseCatalog" to obj.optBoolean("guestCanBrowseCatalog", true),
                    "freeCanUseBlend" to obj.optBoolean("freeCanUseBlend", true),
                    "freeCanJoinLiveJam" to obj.optBoolean("freeCanJoinLiveJam", true),
                    "freeCanImportPlaylist" to obj.optBoolean("freeCanImportPlaylist", true),
                    "freeCanUseMusicDna" to obj.optBoolean("freeCanUseMusicDna", true),
                    "freeCanMultiDeviceSync" to obj.optBoolean("freeCanMultiDeviceSync", true),
                    "premiumCanCreateLiveJam" to obj.optBoolean("premiumCanCreateLiveJam", true),
                    "version" to obj.optLong("version", 1L)
                ),
                isFromServer = false
            )
        }.getOrDefault(TierQuotaConfig())
    }

    private fun cacheUsageLocally(uid: String, usage: DailyQuotaUsage) {
        val obj = JSONObject().apply {
            put("dateKey", usage.dateKey)
            put("skipsUsed", usage.skipsUsed)
            put("aiPlaylistsUsed", usage.aiPlaylistsUsed)
            put("updatedAt", usage.updatedAt)
        }
        prefs.edit { putString("usage_$uid", obj.toString()) }
    }

    private fun loadCachedUsage(uid: String, todayKey: String): DailyQuotaUsage {
        val raw = prefs.getString("usage_$uid", null) ?: return DailyQuotaUsage(dateKey = todayKey)
        return runCatching {
            val obj = JSONObject(raw)
            if (obj.optString("dateKey") != todayKey) {
                DailyQuotaUsage(dateKey = todayKey)
            } else {
                DailyQuotaUsage(
                    dateKey = todayKey,
                    skipsUsed = obj.optInt("skipsUsed", 0).coerceAtLeast(0),
                    aiPlaylistsUsed = obj.optInt("aiPlaylistsUsed", 0).coerceAtLeast(0),
                    updatedAt = obj.optLong("updatedAt", 0L)
                )
            }
        }.getOrDefault(DailyQuotaUsage(dateKey = todayKey))
    }

    private class QuotaLimitReachedException(val status: QuotaStatus) : IllegalStateException()

    companion object {
        private const val PREFS_NAME = "grandsoniq_tier_quota"
        private const val KEY_CACHED_CONFIG = "tier_config_json"
        private const val COLLECTION_APP_CONFIG = "app_config"
        private const val DOC_LISTENING_TIERS = "listening_tiers"
        private const val COLLECTION_USERS = "users"
        private const val SUBCOLLECTION_DAILY_USAGE = "daily_usage"
    }
}
