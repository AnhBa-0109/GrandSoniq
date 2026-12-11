package ntu.ntth.grandsoniq.core.notifications

import android.content.Context
import androidx.core.content.edit
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import ntu.ntth.grandsoniq.core.database.NotificationPreferences
import ntu.ntth.grandsoniq.core.database.UserPreferences
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Đồng bộ FCM Token lên `user_devices/{device_id}` và tùy chọn thông báo lên `user_settings/{uid}`
 * theo chuẩn CSDL 31 bảng, tự động dọn thiết bị khi đăng xuất để tránh gửi nhầm thông báo.
 */
@Singleton
class FcmTokenManager @Inject constructor(
    @param:ApplicationContext context: Context,
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val userPreferences: UserPreferences
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun resolveDeviceId(): String {
        val existing = prefs.getString(KEY_DEVICE_ID, null)?.trim().orEmpty()
        if (existing.isNotBlank()) return existing
        val created = "android_${UUID.randomUUID()}"
        prefs.edit { putString(KEY_DEVICE_ID, created) }
        return created
    }

    suspend fun onNewToken(token: String) {
        val clean = token.trim()
        if (clean.isBlank()) return
        prefs.edit { putString(KEY_CACHED_TOKEN, clean) }
        syncTokenForCurrentUser(explicitToken = clean)
    }

    suspend fun syncTokenForCurrentUser(explicitToken: String? = null) {
        withContext(Dispatchers.IO) {
            val uid = firebaseAuth.currentUser?.uid ?: return@withContext
            val token = (explicitToken ?: runCatching {
                FirebaseMessaging.getInstance().token.await()
            }.getOrNull())?.trim().orEmpty()
            if (token.isBlank()) return@withContext

            prefs.edit { putString(KEY_CACHED_TOKEN, token) }
            val lastUid = prefs.getString(KEY_SYNCED_UID, null)
            val lastToken = prefs.getString(KEY_SYNCED_TOKEN, null)
            if (lastUid == uid && lastToken == token) return@withContext

            val deviceId = resolveDeviceId()
            val notifPrefs = userPreferences.notificationPreferences.first()
            runCatching {
                firestore.collection(COLLECTION_USER_DEVICES)
                    .document(deviceId)
                    .set(
                        mapOf(
                            "device_id" to deviceId,
                            "user_id" to uid,
                            "fcm_token" to token,
                            "platform" to "android",
                            "updated_at" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                    .await()
                firestore.collection(COLLECTION_USER_SETTINGS)
                    .document(uid)
                    .set(
                        notifPrefs.toUserSettingsMap(uid),
                        SetOptions.merge()
                    )
                    .await()
                prefs.edit {
                    putString(KEY_SYNCED_UID, uid)
                    putString(KEY_SYNCED_TOKEN, token)
                }
            }
        }
    }

    suspend fun syncNotificationPreferences(notifPrefs: NotificationPreferences) {
        withContext(Dispatchers.IO) {
            val uid = firebaseAuth.currentUser?.uid ?: return@withContext
            runCatching {
                firestore.collection(COLLECTION_USER_SETTINGS)
                    .document(uid)
                    .set(
                        notifPrefs.toUserSettingsMap(uid),
                        SetOptions.merge()
                    )
                    .await()
            }
        }
    }

    fun queueTokenRemovalOnSignOut(uid: String) {
        val deviceId = prefs.getString(KEY_DEVICE_ID, null)?.trim().orEmpty()
        if (uid.isNotBlank() && deviceId.isNotBlank()) {
            runCatching {
                firestore.collection(COLLECTION_USER_DEVICES)
                    .document(deviceId)
                    .delete()
            }
        }
        prefs.edit {
            remove(KEY_SYNCED_UID)
            remove(KEY_SYNCED_TOKEN)
        }
    }

    suspend fun unregisterCurrentTokenForSignOut(uid: String) {
        withContext(Dispatchers.IO) {
            val deviceId = prefs.getString(KEY_DEVICE_ID, null)?.trim().orEmpty()
            if (uid.isNotBlank() && deviceId.isNotBlank()) {
                runCatching {
                    firestore.collection(COLLECTION_USER_DEVICES)
                        .document(deviceId)
                        .delete()
                        .await()
                }
            }
            prefs.edit {
                remove(KEY_SYNCED_UID)
                remove(KEY_SYNCED_TOKEN)
            }
        }
    }

    private fun NotificationPreferences.toUserSettingsMap(uid: String): Map<String, Any> = mapOf(
        "user_id" to uid,
        "notif_account_security" to accountSecurityEnabled,
        "notif_new_releases" to newReleasesEnabled,
        "notif_premium_updates" to premiumUpdatesEnabled,
        "notif_system_announcements" to systemAnnouncementsEnabled,
        "updated_at" to FieldValue.serverTimestamp()
    )

    private companion object {
        const val COLLECTION_USER_DEVICES = "user_devices"
        const val COLLECTION_USER_SETTINGS = "user_settings"
        const val PREFS_NAME = "grandsoniq_fcm_sync"
        const val KEY_DEVICE_ID = "device_id"
        const val KEY_CACHED_TOKEN = "cached_fcm_token"
        const val KEY_SYNCED_UID = "synced_uid"
        const val KEY_SYNCED_TOKEN = "synced_fcm_token"
    }
}
