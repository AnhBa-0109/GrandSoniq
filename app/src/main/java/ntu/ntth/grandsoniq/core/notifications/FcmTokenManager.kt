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
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Đồng bộ FCM Token và tùy chọn thông báo của người dùng lên Firestore (`users/{uid}`),
 * tự động dọn token khi đăng xuất để tránh gửi nhầm thiết bị.
 */
@Singleton
class FcmTokenManager @Inject constructor(
    @param:ApplicationContext context: Context,
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val userPreferences: UserPreferences
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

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

            val notifPrefs = userPreferences.notificationPreferences.first()
            runCatching {
                firestore.collection(COLLECTION_USERS)
                    .document(uid)
                    .set(
                        mapOf(
                            "fcmTokens" to FieldValue.arrayUnion(token),
                            "notificationSettings" to notifPrefs.toFirestoreMap(),
                            "fcmUpdatedAt" to FieldValue.serverTimestamp()
                        ),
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
                firestore.collection(COLLECTION_USERS)
                    .document(uid)
                    .set(
                        mapOf(
                            "notificationSettings" to notifPrefs.toFirestoreMap(),
                            "fcmUpdatedAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                    .await()
            }
        }
    }

    fun queueTokenRemovalOnSignOut(uid: String) {
        val token = prefs.getString(KEY_CACHED_TOKEN, null)?.trim().orEmpty()
        if (uid.isNotBlank() && token.isNotBlank()) {
            runCatching {
                firestore.collection(COLLECTION_USERS)
                    .document(uid)
                    .update("fcmTokens", FieldValue.arrayRemove(token))
            }
        }
        prefs.edit {
            remove(KEY_SYNCED_UID)
            remove(KEY_SYNCED_TOKEN)
        }
    }

    suspend fun unregisterCurrentTokenForSignOut(uid: String) {
        withContext(Dispatchers.IO) {
            val token = prefs.getString(KEY_CACHED_TOKEN, null)?.trim().orEmpty()
            if (uid.isNotBlank() && token.isNotBlank()) {
                runCatching {
                    firestore.collection(COLLECTION_USERS)
                        .document(uid)
                        .update("fcmTokens", FieldValue.arrayRemove(token))
                        .await()
                }
            }
            prefs.edit {
                remove(KEY_SYNCED_UID)
                remove(KEY_SYNCED_TOKEN)
            }
        }
    }

    private fun NotificationPreferences.toFirestoreMap(): Map<String, Boolean> = mapOf(
        "accountSecurity" to accountSecurityEnabled,
        "newReleases" to newReleasesEnabled,
        "premiumUpdates" to premiumUpdatesEnabled,
        "systemAnnouncements" to systemAnnouncementsEnabled
    )

    private companion object {
        const val COLLECTION_USERS = "users"
        const val PREFS_NAME = "grandsoniq_fcm_sync"
        const val KEY_CACHED_TOKEN = "cached_fcm_token"
        const val KEY_SYNCED_UID = "synced_uid"
        const val KEY_SYNCED_TOKEN = "synced_fcm_token"
    }
}
