package ntu.ntth.grandsoniq.core.auth

import android.content.Context
import android.os.Build
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lưu định danh thiết bị ổn định (`device_id`) dùng chung giữa FCM (`FcmTokenManager`) và quản lý
 * phiên đăng nhập (`DeviceSessionRepository`), cùng `session_token` của phiên đăng nhập hiện tại
 * để tránh tín hiệu thu hồi cũ ảnh hưởng đến lần đăng nhập mới.
 */
@Singleton
class DeviceIdentityStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    // Dùng chung SharedPreferences với FcmTokenManager để giữ nguyên device_id đã cấp trước đó.
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getOrCreateDeviceId(): String {
        val existing = prefs.getString(KEY_DEVICE_ID, null)?.trim().orEmpty()
        if (existing.isNotBlank()) return existing
        val created = "android_${UUID.randomUUID()}"
        prefs.edit { putString(KEY_DEVICE_ID, created) }
        return created
    }

    fun getCurrentDeviceIdOrEmpty(): String =
        prefs.getString(KEY_DEVICE_ID, null)?.trim().orEmpty()

    /**
     * Trả về `(sessionToken, isNewlyCreated)` cho tài khoản `uid` hiện tại trên thiết bị này.
     * Nếu đổi tài khoản hoặc chưa từng tạo token cho phiên này sẽ sinh UUID mới.
     */
    @Synchronized
    fun ensureSessionToken(uid: String): Pair<String, Boolean> {
        val cleanUid = uid.trim()
        val storedUid = prefs.getString(KEY_SESSION_UID, null)?.trim().orEmpty()
        val storedToken = prefs.getString(KEY_SESSION_TOKEN, null)?.trim().orEmpty()
        if (storedUid == cleanUid && storedToken.isNotBlank()) {
            return storedToken to false
        }
        val created = UUID.randomUUID().toString()
        prefs.edit {
            putString(KEY_SESSION_UID, cleanUid)
            putString(KEY_SESSION_TOKEN, created)
            remove(KEY_LAST_HEARTBEAT_MS)
        }
        return created to true
    }

    fun getSessionTokenFor(uid: String): String {
        val cleanUid = uid.trim()
        val storedUid = prefs.getString(KEY_SESSION_UID, null)?.trim().orEmpty()
        return if (storedUid == cleanUid) {
            prefs.getString(KEY_SESSION_TOKEN, null)?.trim().orEmpty()
        } else {
            ""
        }
    }

    fun getLastHeartbeatMs(uid: String): Long {
        val storedUid = prefs.getString(KEY_SESSION_UID, null)?.trim().orEmpty()
        return if (storedUid == uid.trim()) prefs.getLong(KEY_LAST_HEARTBEAT_MS, 0L) else 0L
    }

    fun markHeartbeat(uid: String, timestampMs: Long = System.currentTimeMillis()) {
        prefs.edit {
            putString(KEY_SESSION_UID, uid.trim())
            putLong(KEY_LAST_HEARTBEAT_MS, timestampMs)
        }
    }

    fun clearSession() {
        prefs.edit {
            remove(KEY_SESSION_UID)
            remove(KEY_SESSION_TOKEN)
            remove(KEY_LAST_HEARTBEAT_MS)
        }
    }

    val manufacturer: String
        get() = Build.MANUFACTURER.orEmpty().trim()

    val model: String
        get() = Build.MODEL.orEmpty().trim()

    val deviceName: String
        get() {
            val mfg = manufacturer.replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
            }
            val mdl = model
            return when {
                mfg.isBlank() && mdl.isBlank() -> "Android"
                mdl.startsWith(mfg, ignoreCase = true) -> mdl
                mfg.isBlank() -> mdl
                mdl.isBlank() -> mfg
                else -> "$mfg $mdl"
            }.trim()
        }

    val osVersion: String
        get() {
            val release = Build.VERSION.RELEASE?.trim().orEmpty()
            return if (release.isNotBlank()) "Android $release" else "Android API ${Build.VERSION.SDK_INT}"
        }

    val appVersion: String
        get() = runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.versionName?.trim().orEmpty()
        }.getOrDefault("")

    private companion object {
        const val PREFS_NAME = "grandsoniq_fcm_sync"
        const val KEY_DEVICE_ID = "device_id"
        const val KEY_SESSION_UID = "session_uid"
        const val KEY_SESSION_TOKEN = "session_token"
        const val KEY_LAST_HEARTBEAT_MS = "session_last_heartbeat_ms"
    }
}
