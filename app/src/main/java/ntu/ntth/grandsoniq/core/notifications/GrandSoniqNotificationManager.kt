package ntu.ntth.grandsoniq.core.notifications

import android.Manifest
import android.app.ActivityManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.MainActivity
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.database.UserPreferences
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.network.FirestoreSchema
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Quản lý Notification Channel, chống trùng lặp và điều phối Push Notification
 * ở cả trạng thái mở (foreground), chạy nền (background) và đã đóng (terminated).
 */
@Singleton
class GrandSoniqNotificationManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val userPreferences: UserPreferences,
    private val appLocaleManager: AppLocaleManager,
    private val firebaseAuth: FirebaseAuth,
    private val userNotificationRepository: UserNotificationRepository
) {
    private val recentIds = LinkedHashMap<String, Long>()
    private val dedupLock = Any()
    private val feedObserverStarted = AtomicBoolean(false)
    private val feedObserverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _inAppEvents = MutableSharedFlow<PushNavigationRequest>(extraBufferCapacity = 8)
    val inAppEvents: SharedFlow<PushNavigationRequest> = _inAppEvents.asSharedFlow()

    /**
     * Lắng nghe thông báo mới đổ vào `user_notifications` theo thời gian thực (Follow, Live Jam,
     * Reaction, kiểm duyệt nội dung...) để hiển thị banner/thông báo hệ thống ngay cả khi
     * chưa triển khai Cloud Functions FCM.
     */
    fun startObservingIncomingFeed() {
        if (!feedObserverStarted.compareAndSet(false, true)) return
        feedObserverScope.launch {
            var observedUid: String? = null
            var seededForUid = false
            val knownDocStates = HashMap<String, Pair<Boolean, Long>>()
            var sessionStartedAtMs = System.currentTimeMillis()

            userNotificationRepository.feedState.collect { state ->
                val currentUid = firebaseAuth.currentUser?.uid?.trim()
                if (currentUid != observedUid) {
                    observedUid = currentUid
                    seededForUid = false
                    knownDocStates.clear()
                    sessionStartedAtMs = System.currentTimeMillis()
                }
                if (state !is NotificationFeedState.Success) {
                    if (state is NotificationFeedState.Guest) {
                        seededForUid = false
                        knownDocStates.clear()
                    }
                    return@collect
                }
                if (!seededForUid) {
                    state.items.forEach { knownDocStates[it.id] = it.isRead to it.createdAtMs }
                    seededForUid = true
                    return@collect
                }
                val newlyArrived = state.items.filter { item ->
                    if (item.isRead || item.pendingServerWrite) return@filter false
                    val prev = knownDocStates[item.id]
                    val isNewOrRetriggered = prev == null || prev.first || item.createdAtMs > prev.second
                    isNewOrRetriggered &&
                        (item.createdAtMs == 0L || item.createdAtMs >= sessionStartedAtMs - 60_000L)
                }
                state.items.forEach { knownDocStates[it.id] = it.isRead to it.createdAtMs }
                if (newlyArrived.isEmpty()) return@collect

                val prefs = userPreferences.notificationPreferences.first()
                for (item in newlyArrived) {
                    if (item.source == FirestoreSchema.NotificationSources.FCM ||
                        item.source == FirestoreSchema.NotificationSources.RELEASE_MONITOR
                    ) {
                        continue
                    }
                    val request = item.toPushNavigationRequest()
                    val localized = NotificationTextLocalizer.localize(appLocaleManager, request)
                    val localizedReq = request.copy(
                        title = localized.title,
                        body = localized.body
                    )
                    if (!PushNotificationParser.isCategoryAllowed(localizedReq.category, prefs, localizedReq.isCritical)) {
                        continue
                    }
                    val dedupToken = "${localizedReq.notificationId}_${item.createdAtMs}"
                    if (isDuplicateNotification(dedupToken)) {
                        continue
                    }
                    if (isAppInForeground()) {
                        _inAppEvents.tryEmit(localizedReq)
                    } else {
                        showSystemNotification(localizedReq)
                    }
                }
            }
        }
    }

    fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val channels = listOf(
            NotificationChannel(
                GrandSoniqNotificationChannels.CHANNEL_ACCOUNT_SECURITY,
                appLocaleManager.getString(R.string.notif_channel_security_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = appLocaleManager.getString(R.string.notif_channel_security_desc)
            },
            NotificationChannel(
                GrandSoniqNotificationChannels.CHANNEL_MUSIC_RELEASES,
                appLocaleManager.getString(R.string.notif_channel_releases_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = appLocaleManager.getString(R.string.notif_channel_releases_desc)
            },
            NotificationChannel(
                GrandSoniqNotificationChannels.CHANNEL_PREMIUM,
                appLocaleManager.getString(R.string.notif_channel_premium_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = appLocaleManager.getString(R.string.notif_channel_premium_desc)
            },
            NotificationChannel(
                GrandSoniqNotificationChannels.CHANNEL_SOCIAL,
                appLocaleManager.getString(R.string.notif_channel_social_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = appLocaleManager.getString(R.string.notif_channel_social_desc)
            },
            NotificationChannel(
                GrandSoniqNotificationChannels.CHANNEL_SYSTEM,
                appLocaleManager.getString(R.string.notif_channel_system_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = appLocaleManager.getString(R.string.notif_channel_system_desc)
            }
        )
        manager.createNotificationChannels(channels)
    }

    suspend fun handleIncomingMessage(
        data: Map<String, String>,
        fallbackTitle: String? = null,
        fallbackBody: String? = null,
        source: String = FirestoreSchema.NotificationSources.FCM
    ) {
        ensureNotificationChannels()
        val rawPayload = PushNotificationParser.fromDataMap(
            data = data,
            fallbackTitle = fallbackTitle.orEmpty(),
            fallbackBody = fallbackBody.orEmpty()
        )
        val localized = NotificationTextLocalizer.localize(appLocaleManager, rawPayload)
        val payload = rawPayload.copy(
            title = localized.title,
            body = localized.body
        )
        val prefs = userPreferences.notificationPreferences.first()
        if (!PushNotificationParser.isCategoryAllowed(payload.category, prefs, payload.isCritical)) {
            return
        }
        val uid = firebaseAuth.currentUser?.uid?.trim().orEmpty()
        if (uid.isNotEmpty()) {
            userNotificationRepository.recordNotification(
                uid = uid,
                request = payload,
                source = source
            )
        }
        if (isDuplicateNotification(payload.notificationId)) {
            return
        }

        if (isAppInForeground()) {
            _inAppEvents.tryEmit(payload)
            return
        }

        showSystemNotification(payload)
    }

    fun showSystemNotification(payload: PushNavigationRequest) {
        ensureNotificationChannels()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(PushNotificationParser.EXTRA_NOTIF_ID, payload.notificationId)
            putExtra(PushNotificationParser.EXTRA_NOTIF_TYPE, payload.category.wireKey)
            putExtra(PushNotificationParser.EXTRA_TITLE, payload.title)
            putExtra(PushNotificationParser.EXTRA_BODY, payload.body)
            putExtra(PushNotificationParser.EXTRA_CRITICAL, payload.isCritical.toString())
            if (payload.songId.isNotBlank()) putExtra(PushNotificationParser.EXTRA_SONG_ID, payload.songId)
            if (payload.albumId.isNotBlank()) putExtra(PushNotificationParser.EXTRA_ALBUM_ID, payload.albumId)
            if (payload.artistId.isNotBlank()) putExtra(PushNotificationParser.EXTRA_ARTIST_ID, payload.artistId)
            if (payload.playlistId.isNotBlank()) putExtra(PushNotificationParser.EXTRA_PLAYLIST_ID, payload.playlistId)
            if (payload.actorUid.isNotBlank()) putExtra(PushNotificationParser.EXTRA_ACTOR_UID, payload.actorUid)
            if (payload.targetRoute.isNotBlank()) putExtra(PushNotificationParser.EXTRA_TARGET_ROUTE, payload.targetRoute)
        }

        val requestCode = payload.notificationId.hashCode()
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val priority = when (payload.category) {
            PushNotificationCategory.ACCOUNT,
            PushNotificationCategory.SECURITY,
            PushNotificationCategory.PREMIUM -> NotificationCompat.PRIORITY_HIGH
            PushNotificationCategory.NEW_SONG,
            PushNotificationCategory.NEW_ALBUM,
            PushNotificationCategory.SOCIAL -> NotificationCompat.PRIORITY_DEFAULT
            PushNotificationCategory.SYSTEM -> NotificationCompat.PRIORITY_LOW
        }

        val notification = NotificationCompat.Builder(context, payload.category.channelId)
            .setSmallIcon(R.drawable.ic_notification_grandsoniq)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle(payload.title)
            .setContentText(payload.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(payload.body))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(requestCode, notification)
        }
    }

    internal fun isDuplicateNotification(
        notificationId: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val clean = notificationId.trim()
        if (clean.isEmpty()) return false
        synchronized(dedupLock) {
            val iterator = recentIds.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (nowMs - entry.value > DEDUP_TTL_MS) {
                    iterator.remove()
                }
            }
            if (recentIds.containsKey(clean)) {
                return true
            }
            recentIds[clean] = nowMs
            while (recentIds.size > MAX_RECENT_IDS) {
                val eldestKey = recentIds.keys.firstOrNull() ?: break
                recentIds.remove(eldestKey)
            }
            return false
        }
    }

    private fun isAppInForeground(): Boolean {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return false
        val appProcesses = manager.runningAppProcesses ?: return false
        val packageName = context.packageName
        return appProcesses.any { proc ->
            proc.processName == packageName &&
                proc.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
        }
    }

    companion object {
        private const val DEDUP_TTL_MS = 15 * 60 * 1000L
        private const val MAX_RECENT_IDS = 80
    }
}
