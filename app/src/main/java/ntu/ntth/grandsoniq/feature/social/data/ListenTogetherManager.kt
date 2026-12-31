package ntu.ntth.grandsoniq.feature.social.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.integration.widget.LiveJamNotificationManager

// Quản lý phiên nghe chung (listeningRooms) đồng bộ trạng thái phát và bù độ trễ mạng theo thời gian thực.

/**
 * Giữ phòng Live Jam đang tham gia theo vòng đời ứng dụng (không theo màn hình),
 * và nhớ mã phòng để vào lại khi hệ thống tắt tiến trình.
 */
@Singleton
internal class LiveJamSessionStore private constructor(
    private val prefs: SharedPreferences?,
    private val appContext: Context?
) {
    @Inject
    constructor(@ApplicationContext context: Context) :
        this(context.getSharedPreferences("live_jam_session", Context.MODE_PRIVATE), context)

    /** Chỉ giữ trong bộ nhớ, dùng cho preview và test. */
    constructor() : this(prefs = null, appContext = null)

    private var appInForeground = true

    fun setAppInForeground(foreground: Boolean) {
        appInForeground = foreground
        updateRoomNotification()
    }

    private fun updateRoomNotification() {
        val context = appContext ?: return
        val activeRoom = _room.value
        if (appInForeground || activeRoom == null || ownerUid != FirebaseAuth.getInstance().currentUser?.uid) {
            LiveJamNotificationManager.dismissOngoingRoom(context)
            return
        }
        LiveJamNotificationManager.showOngoingRoom(
            context = AppLocaleManager.wrapBaseContext(context),
            room = activeRoom,
            listeningAlong = activeRoom.isPlaying && !localPaused && !listeningSolo
        )
    }

    val scope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }

    private val _room = MutableStateFlow<LiveJamRoom?>(null)
    val room: StateFlow<LiveJamRoom?> = _room.asStateFlow()

    var minimizedRoomId by mutableStateOf<String?>(null)

    /** Tăng lên khi thành viên yêu cầu phát tiếp theo vị trí của phòng. */
    var resyncTick by mutableIntStateOf(0)
    var localPaused by mutableStateOf(false)
    var listeningSolo by mutableStateOf(false)
    var resyncing by mutableStateOf(false)
    var hostDisconnected by mutableStateOf(false)
    var pendingInviteIds by mutableStateOf(emptySet<String>())
        private set

    fun recordSentInvite(roomId: String, uid: String) {
        if (this.roomId == roomId && uid !in _room.value?.memberIds.orEmpty()) {
            pendingInviteIds = pendingInviteIds + uid
        }
    }
    fun requestGuestResync(): Boolean {
        if (resyncing) return false
        resyncing = true
        resyncTick++
        return true
    }

    fun finishGuestResync(success: Boolean) {
        if (!resyncing) return
        resyncing = false
        if (success) {
            localPaused = false
            listeningSolo = false
        }
    }

    private var heartbeatJob: Job? = null

    /** Mã phòng đang theo dõi, có giá trị ngay cả khi snapshot đầu tiên chưa về. */
    var roomId: String? = null
        private set
    private var ownerUid: String? = null
    private var observeJob: Job? = null
    private var restoreJob: Job? = null
    private var cleanupJob: Job? = null
    private val cleanupMutex = Mutex()

    suspend fun closeRoom(roomId: String, uid: String, repository: SocialCollabRepository): Result<Unit> =
        cleanupMutex.withLock {
            rememberCleanup(uid, roomId, pending = true)
            retryRoomCleanup { repository.closeLiveJamRoom(roomId) }.onSuccess {
                rememberCleanup(uid, roomId, pending = false)
            }
        }

    private suspend fun retryRoomCleanup(operation: suspend () -> Result<Unit>): Result<Unit> {
        val result = operation()
        val code = (result.exceptionOrNull() as? FirebaseFirestoreException)?.code
        if (code != FirebaseFirestoreException.Code.UNAVAILABLE &&
            code != FirebaseFirestoreException.Code.DEADLINE_EXCEEDED &&
            code != FirebaseFirestoreException.Code.ABORTED
        ) return result
        delay(750)
        return operation()
    }

    private fun rememberCleanup(uid: String, roomId: String, pending: Boolean) {
        val preferences = prefs ?: return
        val key = "closed_rooms_$uid"
        val rooms = preferences.getStringSet(key, emptySet()).orEmpty()
        val updated = if (pending) rooms + roomId else rooms - roomId
        preferences.edit().putStringSet(key, updated).apply()
    }

    private fun resumeRoomCleanup(uid: String, repository: SocialCollabRepository) {
        if (cleanupJob?.isActive == true) return
        val rooms = prefs?.getStringSet("closed_rooms_$uid", emptySet()).orEmpty().toList()
        if (rooms.isEmpty()) return
        cleanupJob = scope.launch {
            rooms.forEach { roomId ->
                cleanupMutex.withLock {
                    if (repository.myUid != uid) return@launch
                    retryRoomCleanup { repository.purgeClosedLiveJamRoom(roomId) }
                        .onSuccess { rememberCleanup(uid, roomId, pending = false) }
                        .onFailure { android.util.Log.w("LiveJamStore", "Room cleanup failed", it) }
                }
            }
        }
    }

    fun attach(newRoomId: String, uid: String, repository: SocialCollabRepository) {
        restoreJob?.cancel()
        observeJob?.cancel()
        heartbeatJob?.cancel()
        if (roomId != newRoomId) {
            localPaused = false
            listeningSolo = false
            resyncing = false
            hostDisconnected = false
            pendingInviteIds = emptySet()
            _room.value = null
            clearRoomNotification()
        }
        roomId = newRoomId
        ownerUid = uid
        prefs?.edit()?.putString(KEY_ROOM, newRoomId)?.putString(KEY_UID, uid)?.apply()

        heartbeatJob = scope.launch {
            while (isActive) {
                repository.heartbeatLiveJam(newRoomId)
                    .onSuccess {
                        val current = _room.value
                        if (current?.roomId == newRoomId && current.hostId == uid) {
                            current.staleMemberIds.firstOrNull()?.let {
                                repository.pruneStaleLiveJamMember(newRoomId, it)
                                    .onFailure { error -> android.util.Log.w("LiveJamStore", "Member cleanup failed", error) }
                            }
                        }
                    }
                    .onFailure { android.util.Log.w("LiveJamStore", "Heartbeat failed", it) }
                delay(20_000L)
            }
        }

        observeJob = scope.launch {
            repository.syncServerClock()
            repository.observeLiveJamRoom(newRoomId, requireServerSnapshot = true)
                .catch { android.util.Log.e("LiveJamStore", "Room listener stopped", it) }
                .collect { snapshot ->
                    if (snapshot == null || uid !in snapshot.memberIds) {
                        forget()
                    } else {
                        pendingInviteIds = pendingInviteIds - snapshot.memberIds.toSet()
                        _room.value = snapshot
                        if (!appInForeground) updateRoomNotification()
                    }
                }
        }
    }

    /** Gọi khi tạo ViewModel: vào lại phòng đã lưu nếu mình vẫn còn trong đó. */
    fun restore(uid: String?, repository: SocialCollabRepository) {
        if (uid == null) return
        resumeRoomCleanup(uid, repository)
        if (ownerUid != null && ownerUid != uid) forget() // đổi tài khoản
        if (roomId != null || restoreJob?.isActive == true) return
        val saved = prefs?.getString(KEY_ROOM, null) ?: return
        if (prefs?.getString(KEY_UID, null) != uid) return forget()
        restoreJob = scope.launch {
            repository.syncServerClock()
            // Lỗi mạng (null) thì vẫn gắn lại, listener sẽ cập nhật khi có mạng
            if (repository.isLiveJamMember(saved).getOrNull() == false) {
                forget()
            } else {
                restoreJob = null
                minimizedRoomId = saved
                attach(saved, uid, repository)
            }
        }
    }

    fun forget() {
        val job = observeJob
        observeJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        roomId = null
        ownerUid = null
        localPaused = false
        listeningSolo = false
        resyncing = false
        hostDisconnected = false
        pendingInviteIds = emptySet()
        _room.value = null
        clearRoomNotification()
        prefs?.edit()?.remove(KEY_ROOM)?.remove(KEY_UID)?.apply()
        job?.cancel()
    }

    private fun clearRoomNotification() {
        val context = appContext ?: return
        LiveJamNotificationManager.dismissedOngoingRoomId = null
        LiveJamNotificationManager.dismissOngoingRoom(context)
    }

    private companion object {
        const val KEY_ROOM = "room_id"
        const val KEY_UID = "uid"
    }
}
