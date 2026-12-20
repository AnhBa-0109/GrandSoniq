package ntu.ntth.grandsoniq.core.notifications

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.UserNotification
import ntu.ntth.grandsoniq.core.network.FirestoreSchema
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.Collections
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.UserNotificationFields
import ntu.ntth.grandsoniq.core.network.NetworkErrorMapper
import ntu.ntth.grandsoniq.core.network.NetworkMonitor
import ntu.ntth.grandsoniq.core.network.toUserNotificationSafe
import javax.inject.Inject
import javax.inject.Singleton

sealed interface NotificationFeedState {
    data object Guest : NotificationFeedState
    data object Loading : NotificationFeedState
    data class Success(val items: List<UserNotification>) : NotificationFeedState
    data class Error(
        val message: String,
        val cachedItems: List<UserNotification> = emptyList()
    ) : NotificationFeedState
}

interface UserNotificationRepository {
    val feedState: StateFlow<NotificationFeedState>
    val unreadCount: StateFlow<Int>

    fun retry()
    suspend fun recordNotification(
        uid: String,
        request: PushNavigationRequest,
        source: String
    ): Result<Unit>

    suspend fun markAsRead(notificationId: String): Result<Unit>
    suspend fun markAsReadByDedupKey(dedupKey: String): Result<Unit>
    suspend fun markNotificationsRead(notificationIds: Collection<String>, isRead: Boolean): Result<Int>
    suspend fun markAllAsRead(): Result<Int>
    suspend fun deleteNotification(notificationId: String): Result<Unit>
    suspend fun deleteNotifications(notificationIds: Collection<String>): Result<Int>
    suspend fun deleteAllNotifications(): Result<Int>
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class FirestoreUserNotificationRepository @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val networkMonitor: NetworkMonitor,
    private val appLocaleManager: AppLocaleManager
) : UserNotificationRepository {

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val retrySignal = MutableStateFlow(0)

    private val authUidFlow = callbackFlow {
        trySend(firebaseAuth.currentUser?.uid?.trim()?.takeIf { it.isNotEmpty() })
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser?.uid?.trim()?.takeIf { it.isNotEmpty() })
        }
        firebaseAuth.addAuthStateListener(listener)
        awaitClose {
            firebaseAuth.removeAuthStateListener(listener)
        }
    }.distinctUntilChanged()

    override val feedState: StateFlow<NotificationFeedState> =
        combine(authUidFlow, retrySignal) { uid, retryCount -> uid to retryCount }
            .flatMapLatest { (uid, _) ->
                if (uid.isNullOrBlank()) {
                    flowOf(NotificationFeedState.Guest)
                } else {
                    observeUserNotifications(uid)
                }
            }
            .stateIn(
                scope = repoScope,
                started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
                initialValue = if (firebaseAuth.currentUser?.uid.isNullOrBlank()) {
                    NotificationFeedState.Guest
                } else {
                    NotificationFeedState.Loading
                }
            )

    override val unreadCount: StateFlow<Int> = feedState
        .map { state ->
            when (state) {
                is NotificationFeedState.Success -> state.items.count { !it.isRead }
                is NotificationFeedState.Error -> state.cachedItems.count { !it.isRead }
                NotificationFeedState.Guest,
                NotificationFeedState.Loading -> 0
            }
        }
        .stateIn(
            scope = repoScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
            initialValue = 0
        )

    override fun retry() {
        retrySignal.value += 1
    }

    private fun observeUserNotifications(uid: String) = callbackFlow<NotificationFeedState> {
        trySend(NotificationFeedState.Loading)
        var lastItems: List<UserNotification> = emptyList()

        // Chỉ lọc theo `user_id` (single-field index tự động) + giới hạn tối đa để không tải vô hạn.
        val registration: ListenerRegistration = firestore
            .collection(Collections.USER_NOTIFICATIONS)
            .whereEqualTo(UserNotificationFields.USER_ID, uid)
            .limit(MAX_NOTIFICATIONS_LIMIT)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    val isOnline = networkMonitor.currentStatus().isOnline
                    val friendly = NetworkErrorMapper.toFriendlyMessage(
                        throwable = error,
                        isOnline = isOnline,
                        localeManager = appLocaleManager
                    )
                    trySend(NotificationFeedState.Error(friendly, lastItems))
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener

                val items = snapshot.documents
                    .mapNotNull { it.toUserNotificationSafe() }
                    .sortedWith(
                        compareByDescending<UserNotification> { it.createdAtMs }
                            .thenByDescending { it.id }
                    )
                lastItems = items
                trySend(NotificationFeedState.Success(items))
            }

        awaitClose {
            registration.remove()
        }
    }

    override suspend fun recordNotification(
        uid: String,
        request: PushNavigationRequest,
        source: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUid = uid.trim()
            require(cleanUid.isNotEmpty()) { "Missing uid" }
            val currentUid = firebaseAuth.currentUser?.uid?.trim().orEmpty()
            val isCrossUser = currentUid.isNotEmpty() && cleanUid != currentUid
            val cleanDedup = sanitizeDedupKey(
                request.notificationId.ifBlank {
                    buildFallbackDedupKey(request)
                }
            )
            val docId = buildNotificationDocId(cleanUid, cleanDedup)
            val docRef = firestore.collection(Collections.USER_NOTIFICATIONS).document(docId)

            if (!isCrossUser) {
                val alreadyInFeed = when (val state = feedState.value) {
                    is NotificationFeedState.Success -> state.items.any { it.id == docId }
                    is NotificationFeedState.Error -> state.cachedItems.any { it.id == docId }
                    else -> false
                }
                if (alreadyInFeed) {
                    return@runCatching
                }
                val existing = runCatching { docRef.get().await() }.getOrNull()
                if (existing?.exists() == true) {
                    return@runCatching
                }
            }

            val resolvedActorUid = request.actorUid.trim().ifBlank { currentUid }
            val payload = buildNotificationPayload(
                docId = docId,
                targetUid = cleanUid,
                cleanDedup = cleanDedup,
                request = request,
                source = source,
                actorUid = resolvedActorUid,
                createdAtValue = FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Unit
        }
    }

    override suspend fun markAsRead(notificationId: String): Result<Unit> =
        markNotificationsRead(listOf(notificationId), isRead = true).map { Unit }

    override suspend fun markNotificationsRead(
        notificationIds: Collection<String>,
        isRead: Boolean
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = firebaseAuth.currentUser?.uid?.trim().orEmpty()
            val cleanIds = notificationIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (uid.isEmpty() || cleanIds.isEmpty()) return@runCatching 0

            val currentItems = when (val state = feedState.value) {
                is NotificationFeedState.Success -> state.items
                is NotificationFeedState.Error -> state.cachedItems
                else -> emptyList()
            }
            val alreadyMatchingIds = currentItems
                .filter { it.id in cleanIds && it.isRead == isRead }
                .map { it.id }
                .toSet()
            val targetIds = cleanIds.filterNot { it in alreadyMatchingIds }
            if (targetIds.isEmpty()) return@runCatching 0

            val readAtValue: Any? = if (isRead) FieldValue.serverTimestamp() else null
            targetIds.chunked(BATCH_WRITE_LIMIT).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { docId ->
                    val ref = firestore.collection(Collections.USER_NOTIFICATIONS).document(docId)
                    batch.update(
                        ref,
                        mapOf(
                            UserNotificationFields.IS_READ to isRead,
                            UserNotificationFields.READ_AT to readAtValue
                        )
                    )
                }
                batch.commit().await()
            }
            targetIds.size
        }
    }

    override suspend fun markAsReadByDedupKey(dedupKey: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = firebaseAuth.currentUser?.uid?.trim().orEmpty()
            val cleanDedup = sanitizeDedupKey(dedupKey)
            if (uid.isEmpty() || cleanDedup.isEmpty()) return@runCatching

            val matchedFromState = (feedState.value as? NotificationFeedState.Success)
                ?.items
                ?.firstOrNull { it.dedupKey == cleanDedup || it.dedupKey == dedupKey || it.id == dedupKey }
            if (matchedFromState != null) {
                if (!matchedFromState.isRead) {
                    markAsRead(matchedFromState.id).getOrThrow()
                }
                return@runCatching
            }

            val candidateDocId = buildNotificationDocId(uid, cleanDedup)
            val snap = firestore.collection(Collections.USER_NOTIFICATIONS)
                .document(candidateDocId)
                .get()
                .await()
            if (snap.exists() && snap.getBoolean(UserNotificationFields.IS_READ) != true) {
                snap.reference.update(
                    mapOf(
                        UserNotificationFields.IS_READ to true,
                        UserNotificationFields.READ_AT to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    override suspend fun markAllAsRead(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = firebaseAuth.currentUser?.uid?.trim().orEmpty()
            if (uid.isEmpty()) return@runCatching 0

            val unreadRefs = when (val currentFeed = feedState.value) {
                is NotificationFeedState.Success -> {
                    currentFeed.items
                        .filter { !it.isRead }
                        .map { firestore.collection(Collections.USER_NOTIFICATIONS).document(it.id) }
                }
                else -> {
                    firestore.collection(Collections.USER_NOTIFICATIONS)
                        .whereEqualTo(UserNotificationFields.USER_ID, uid)
                        .limit(MAX_CLEANUP_QUERY_LIMIT)
                        .get()
                        .await()
                        .documents
                        .filter { it.getBoolean(UserNotificationFields.IS_READ) != true }
                        .map { it.reference }
                }
            }
            if (unreadRefs.isEmpty()) return@runCatching 0

            unreadRefs.chunked(BATCH_WRITE_LIMIT).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { ref ->
                    batch.update(
                        ref,
                        mapOf(
                            UserNotificationFields.IS_READ to true,
                            UserNotificationFields.READ_AT to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            unreadRefs.size
        }
    }

    override suspend fun deleteNotification(notificationId: String): Result<Unit> =
        deleteNotifications(listOf(notificationId)).map { Unit }

    override suspend fun deleteNotifications(notificationIds: Collection<String>): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val uid = firebaseAuth.currentUser?.uid?.trim().orEmpty()
                val cleanIds = notificationIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                if (uid.isEmpty() || cleanIds.isEmpty()) return@runCatching 0

                cleanIds.chunked(BATCH_WRITE_LIMIT).forEach { chunk ->
                    val batch = firestore.batch()
                    chunk.forEach { docId ->
                        val ref = firestore.collection(Collections.USER_NOTIFICATIONS).document(docId)
                        batch.delete(ref)
                    }
                    batch.commit().await()
                }
                cleanIds.size
            }
        }

    override suspend fun deleteAllNotifications(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = firebaseAuth.currentUser?.uid?.trim().orEmpty()
            if (uid.isEmpty()) return@runCatching 0

            val currentFeed = feedState.value
            val refs = if (currentFeed is NotificationFeedState.Success &&
                currentFeed.items.size < MAX_NOTIFICATIONS_LIMIT.toInt()
            ) {
                currentFeed.items.map { firestore.collection(Collections.USER_NOTIFICATIONS).document(it.id) }
            } else {
                firestore.collection(Collections.USER_NOTIFICATIONS)
                    .whereEqualTo(UserNotificationFields.USER_ID, uid)
                    .limit(MAX_CLEANUP_QUERY_LIMIT)
                    .get()
                    .await()
                    .documents
                    .map { it.reference }
            }
            if (refs.isEmpty()) return@runCatching 0
            refs.chunked(BATCH_WRITE_LIMIT).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { ref -> batch.delete(ref) }
                batch.commit().await()
            }
            refs.size
        }
    }

    private fun buildFallbackDedupKey(request: PushNavigationRequest): String {
        val raw = "${request.category.wireKey}_${request.title}_${request.body}_${request.songId}_${request.albumId}_${request.artistId}_${request.playlistId}"
        val hash = raw.hashCode().toUInt().toString(16)
        return "${request.category.wireKey}_$hash"
    }

    internal companion object {
        private const val BATCH_WRITE_LIMIT = 400
        private const val MAX_NOTIFICATIONS_LIMIT = 100L
        private const val MAX_CLEANUP_QUERY_LIMIT = 500L

        fun buildNotificationPayload(
            docId: String,
            targetUid: String,
            cleanDedup: String,
            request: PushNavigationRequest,
            source: String,
            actorUid: String,
            createdAtValue: Any
        ): Map<String, Any?> = hashMapOf(
            UserNotificationFields.ID to docId,
            UserNotificationFields.USER_ID to targetUid,
            UserNotificationFields.ACTOR_UID to actorUid,
            UserNotificationFields.DEDUP_KEY to cleanDedup,
            UserNotificationFields.TYPE to request.category.wireKey,
            UserNotificationFields.TITLE to request.title.ifBlank {
                PushNotificationParser.defaultTitleFor(request.category)
            },
            UserNotificationFields.BODY to request.body,
            UserNotificationFields.SONG_ID to request.songId,
            UserNotificationFields.ALBUM_ID to request.albumId,
            UserNotificationFields.ARTIST_ID to request.artistId,
            UserNotificationFields.PLAYLIST_ID to request.playlistId,
            UserNotificationFields.TARGET_ROUTE to request.targetRoute,
            UserNotificationFields.IS_CRITICAL to request.isCritical,
            UserNotificationFields.SOURCE to source,
            UserNotificationFields.IS_READ to false,
            UserNotificationFields.READ_AT to null,
            UserNotificationFields.CREATED_AT to createdAtValue
        )

        fun sanitizeDedupKey(raw: String): String =
            raw.trim()
                .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                .take(120)
                .ifBlank { "notif_${System.currentTimeMillis()}" }

        fun buildNotificationDocId(uid: String, cleanDedup: String): String =
            FirestoreSchema.compositeId(uid, cleanDedup).take(240)
    }
}
