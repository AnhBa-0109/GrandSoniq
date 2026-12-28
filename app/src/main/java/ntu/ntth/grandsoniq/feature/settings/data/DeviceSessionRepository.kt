package ntu.ntth.grandsoniq.feature.settings.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.auth.DeviceIdentityStore
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.DeviceSession
import ntu.ntth.grandsoniq.core.model.RemoteSignOutEvent
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.Collections
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.UserDeviceFields
import ntu.ntth.grandsoniq.core.network.toDeviceSessionSafe
import ntu.ntth.grandsoniq.core.network.toEpochMillis
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Quản lý danh sách thiết bị đang đăng nhập (`user_devices`) và hỗ trợ đăng xuất từ xa trên thiết bị khác.
 */
interface DeviceSessionRepository {
    val currentDeviceId: String
    suspend fun registerOrTouchCurrentDevice(uid: String, force: Boolean = false): Result<Unit>
    fun observeActiveDevices(uid: String): Flow<List<DeviceSession>>
    fun observeCurrentDeviceRevocation(uid: String): Flow<RemoteSignOutEvent>
    suspend fun revokeDeviceSession(uid: String, targetDeviceId: String): Result<Unit>
    suspend fun revokeAllOtherSessions(uid: String): Result<Int>
    suspend fun countOtherActiveDevices(uid: String): Result<Int>
}

@Singleton
class DeviceSessionRepositoryImpl @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val deviceIdentityStore: DeviceIdentityStore,
    private val appLocaleManager: AppLocaleManager
) : DeviceSessionRepository {

    override val currentDeviceId: String
        get() = deviceIdentityStore.getOrCreateDeviceId()

    override suspend fun registerOrTouchCurrentDevice(uid: String, force: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanUid = uid.trim()
                if (cleanUid.isBlank() || firebaseAuth.currentUser?.uid != cleanUid) return@runCatching
                val deviceId = deviceIdentityStore.getOrCreateDeviceId()
                val (sessionToken, isNewSession) = deviceIdentityStore.ensureSessionToken(cleanUid)
                val nowMs = System.currentTimeMillis()
                val lastBeatMs = deviceIdentityStore.getLastHeartbeatMs(cleanUid)
                if (!force && !isNewSession && (nowMs - lastBeatMs) < HEARTBEAT_INTERVAL_MS) {
                    return@runCatching
                }

                val docRef = firestore.collection(Collections.USER_DEVICES).document(deviceId)
                // Tránh ghi đè session_status = "active" nếu phiên hiện tại đã bị thu hồi từ thiết bị khác trong lúc offline.
                if (!isNewSession && !force) {
                    val serverSnap = runCatching {
                        docRef.get(com.google.firebase.firestore.Source.SERVER).await()
                    }.getOrNull()
                    if (serverSnap != null && serverSnap.exists()) {
                        val ownerUid = serverSnap.getString(UserDeviceFields.USER_ID).orEmpty()
                        val status = serverSnap.getString(UserDeviceFields.SESSION_STATUS).orEmpty()
                        val remoteToken = serverSnap.getString(UserDeviceFields.SESSION_TOKEN).orEmpty()
                        if (
                            ownerUid == cleanUid &&
                            status.equals(DeviceSession.STATUS_REVOKED, ignoreCase = true) &&
                            (remoteToken.isBlank() || remoteToken == sessionToken)
                        ) {
                            return@runCatching
                        }
                    }
                }

                val payload = buildMap<String, Any?> {
                    put(UserDeviceFields.DEVICE_ID, deviceId)
                    put(UserDeviceFields.USER_ID, cleanUid)
                    put(UserDeviceFields.SESSION_TOKEN, sessionToken)
                    put(UserDeviceFields.DEVICE_NAME, deviceIdentityStore.deviceName)
                    put(UserDeviceFields.MANUFACTURER, deviceIdentityStore.manufacturer)
                    put(UserDeviceFields.MODEL, deviceIdentityStore.model)
                    put(UserDeviceFields.OS_VERSION, deviceIdentityStore.osVersion)
                    put(UserDeviceFields.APP_VERSION, deviceIdentityStore.appVersion)
                    put(UserDeviceFields.PLATFORM, DeviceSession.PLATFORM_ANDROID)
                    put(UserDeviceFields.SESSION_STATUS, DeviceSession.STATUS_ACTIVE)
                    put(UserDeviceFields.LAST_ACTIVE_AT, FieldValue.serverTimestamp())
                    put(UserDeviceFields.UPDATED_AT, FieldValue.serverTimestamp())
                    if (isNewSession || force) {
                        put(UserDeviceFields.SIGNED_IN_AT, FieldValue.serverTimestamp())
                        put(UserDeviceFields.REVOKED_AT, null)
                        put(UserDeviceFields.REVOKED_BY_DEVICE_ID, null)
                        put(UserDeviceFields.REVOKED_BY_DEVICE_NAME, null)
                    }
                }
                docRef.set(payload, SetOptions.merge()).await()
                deviceIdentityStore.markHeartbeat(cleanUid, nowMs)
            }
        }

    override fun observeActiveDevices(uid: String): Flow<List<DeviceSession>> = callbackFlow {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val myDeviceId = deviceIdentityStore.getOrCreateDeviceId()
        val registration = firestore.collection(Collections.USER_DEVICES)
            .whereEqualTo(UserDeviceFields.USER_ID, cleanUid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val devices = snapshot?.documents
                    .orEmpty()
                    .mapNotNull { it.toDeviceSessionSafe() }
                    .filter { it.isActive }
                    .map { it.copy(isCurrentDevice = it.deviceId == myDeviceId) }
                    .sortedWith(
                        compareByDescending<DeviceSession> { it.isCurrentDevice }
                            .thenByDescending { it.lastActiveAt }
                            .thenByDescending { it.signedInAt }
                    )
                trySend(devices)
            }
        awaitClose { registration.remove() }
    }

    override fun observeCurrentDeviceRevocation(uid: String): Flow<RemoteSignOutEvent> = callbackFlow {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) {
            close()
            return@callbackFlow
        }
        val myDeviceId = deviceIdentityStore.getOrCreateDeviceId()
        val (expectedSessionToken, _) = deviceIdentityStore.ensureSessionToken(cleanUid)
        val registration = firestore.collection(Collections.USER_DEVICES)
            .document(myDeviceId)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
                val ownerUid = snapshot.getString(UserDeviceFields.USER_ID).orEmpty()
                if (ownerUid != cleanUid) return@addSnapshotListener
                val status = snapshot.getString(UserDeviceFields.SESSION_STATUS).orEmpty()
                if (!status.equals(DeviceSession.STATUS_REVOKED, ignoreCase = true)) return@addSnapshotListener
                val remoteToken = snapshot.getString(UserDeviceFields.SESSION_TOKEN).orEmpty()
                // Chỉ đăng xuất khi token khớp phiên hiện tại (hoặc phiên cũ chưa có token) để tránh kẹt vòng lặp đăng nhập lại.
                if (remoteToken.isNotBlank() && expectedSessionToken.isNotBlank() && remoteToken != expectedSessionToken) {
                    return@addSnapshotListener
                }
                trySend(
                    RemoteSignOutEvent(
                        revokedByDeviceName = snapshot.getString(UserDeviceFields.REVOKED_BY_DEVICE_NAME).orEmpty(),
                        revokedAt = snapshot.get(UserDeviceFields.REVOKED_AT).toEpochMillis()
                    )
                )
            }
        awaitClose { registration.remove() }
    }

    override suspend fun revokeDeviceSession(uid: String, targetDeviceId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanUid = uid.trim()
                val cleanTargetId = targetDeviceId.trim()
                require(cleanUid.isNotBlank() && firebaseAuth.currentUser?.uid == cleanUid) {
                    appLocaleManager.getString(R.string.auth_err_not_signed_in)
                }
                require(cleanTargetId.isNotBlank()) {
                    appLocaleManager.getString(R.string.devices_err_invalid)
                }
                val myDeviceId = deviceIdentityStore.getOrCreateDeviceId()
                require(cleanTargetId != myDeviceId) {
                    appLocaleManager.getString(R.string.devices_err_cannot_revoke_current)
                }

                val targetRef = firestore.collection(Collections.USER_DEVICES).document(cleanTargetId)
                val targetSnap = targetRef.get().await()
                if (!targetSnap.exists()) return@runCatching
                val ownerUid = targetSnap.getString(UserDeviceFields.USER_ID).orEmpty()
                require(ownerUid == cleanUid) {
                    appLocaleManager.getString(R.string.devices_err_not_owner)
                }

                targetRef.update(revocationUpdatePayload(myDeviceId, deviceIdentityStore.deviceName)).await()
            }
        }

    override suspend fun revokeAllOtherSessions(uid: String): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanUid = uid.trim()
                require(cleanUid.isNotBlank() && firebaseAuth.currentUser?.uid == cleanUid) {
                    appLocaleManager.getString(R.string.auth_err_not_signed_in)
                }
                val myDeviceId = deviceIdentityStore.getOrCreateDeviceId()
                val myDeviceName = deviceIdentityStore.deviceName
                val docs = firestore.collection(Collections.USER_DEVICES)
                    .whereEqualTo(UserDeviceFields.USER_ID, cleanUid)
                    .get()
                    .await()
                    .documents
                    .filter { doc ->
                        val docDeviceId = doc.getString(UserDeviceFields.DEVICE_ID)?.ifBlank { doc.id } ?: doc.id
                        val status = doc.getString(UserDeviceFields.SESSION_STATUS).orEmpty()
                        docDeviceId != myDeviceId && !status.equals(DeviceSession.STATUS_REVOKED, ignoreCase = true)
                    }
                if (docs.isEmpty()) return@runCatching 0

                val payload = revocationUpdatePayload(myDeviceId, myDeviceName)
                docs.chunked(BATCH_WRITE_LIMIT).forEach { chunk ->
                    firestore.runBatch { batch ->
                        chunk.forEach { doc -> batch.update(doc.reference, payload) }
                    }.await()
                }
                docs.size
            }
        }

    override suspend fun countOtherActiveDevices(uid: String): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanUid = uid.trim()
                if (cleanUid.isBlank() || firebaseAuth.currentUser?.uid != cleanUid) return@runCatching 0
                val myDeviceId = deviceIdentityStore.getOrCreateDeviceId()
                val query = firestore.collection(Collections.USER_DEVICES)
                    .whereEqualTo(UserDeviceFields.USER_ID, cleanUid)
                val docs = runCatching {
                    query.get(com.google.firebase.firestore.Source.SERVER).await().documents
                }.getOrElse {
                    query.get().await().documents
                }
                docs.count { doc ->
                    val docDeviceId = doc.getString(UserDeviceFields.DEVICE_ID)?.ifBlank { doc.id } ?: doc.id
                    val status = doc.getString(UserDeviceFields.SESSION_STATUS).orEmpty()
                    docDeviceId != myDeviceId && !status.equals(DeviceSession.STATUS_REVOKED, ignoreCase = true)
                }
            }
        }

    private fun revocationUpdatePayload(
        actorDeviceId: String,
        actorDeviceName: String
    ): Map<String, Any?> = mapOf(
        UserDeviceFields.SESSION_STATUS to DeviceSession.STATUS_REVOKED,
        UserDeviceFields.REVOKED_AT to FieldValue.serverTimestamp(),
        UserDeviceFields.REVOKED_BY_DEVICE_ID to actorDeviceId,
        UserDeviceFields.REVOKED_BY_DEVICE_NAME to actorDeviceName,
        UserDeviceFields.FCM_TOKEN to FieldValue.delete(),
        UserDeviceFields.UPDATED_AT to FieldValue.serverTimestamp()
    )

    private companion object {
        const val HEARTBEAT_INTERVAL_MS = 5 * 60_000L
        const val BATCH_WRITE_LIMIT = 400
    }
}
