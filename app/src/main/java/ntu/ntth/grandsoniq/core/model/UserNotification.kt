package ntu.ntth.grandsoniq.core.model

import ntu.ntth.grandsoniq.core.notifications.PushNavigationRequest
import ntu.ntth.grandsoniq.core.notifications.PushNotificationCategory

/**
 * Bản ghi lịch sử thông báo của người dùng (`user_notifications/{user_id}__{dedup_key}`).
 * Tách biệt với FCM push transport (`user_devices`) và tùy chọn nhận thông báo (`user_settings`).
 */
data class UserNotification(
    val id: String = "",
    val userId: String = "",
    val actorUid: String = "",
    val dedupKey: String = "",
    val category: PushNotificationCategory = PushNotificationCategory.SYSTEM,
    val title: String = "",
    val body: String = "",
    val songId: String = "",
    val albumId: String = "",
    val artistId: String = "",
    val playlistId: String = "",
    val targetRoute: String = "",
    val isCritical: Boolean = false,
    val source: String = "system",
    val isRead: Boolean = false,
    val readAtMs: Long? = null,
    val createdAtMs: Long = 0L,
    val pendingServerWrite: Boolean = false
) {
    fun toPushNavigationRequest(seq: Long = System.nanoTime()): PushNavigationRequest =
        PushNavigationRequest(
            seq = seq,
            notificationId = dedupKey.ifBlank { id },
            category = category,
            title = title,
            body = body,
            songId = songId,
            albumId = albumId,
            artistId = artistId,
            playlistId = playlistId,
            actorUid = actorUid,
            targetRoute = targetRoute,
            isCritical = isCritical
        )
}
