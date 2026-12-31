package ntu.ntth.grandsoniq.core.notifications

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.network.FirestoreSchema
import ntu.ntth.grandsoniq.navigation.AppDestination

/**
 * Helper dùng chung để tạo và gửi thông báo tới `user_notifications` cho các sự kiện trong app
 * (follow nghệ sĩ, cộng tác playlist, kiểm duyệt, khóa/mở tài khoản, xử lý báo cáo...).
 */
internal object AppNotificationTriggers {

    suspend fun resolveDisplayName(
        firestore: FirebaseFirestore,
        auth: FirebaseAuth,
        uid: String,
        appLocaleManager: AppLocaleManager?
    ): String {
        val authName = auth.currentUser?.displayName?.trim().orEmpty()
        if (authName.isNotEmpty()) return authName
        val doc = runCatching {
            firestore.collection(FirestoreSchema.Collections.USERS).document(uid).get().await()
        }.getOrNull()
        val resolved = listOf("display_name", "name", "displayName", "username")
            .firstNotNullOfOrNull { key -> doc?.getString(key)?.trim()?.takeIf { it.isNotEmpty() } }
            .orEmpty()
        return resolved.ifBlank {
            appLocaleManager?.getString(R.string.notif_user_follow_fallback) ?: "Một người dùng"
        }
    }

    suspend fun notifyArtistOwnerOnFollow(
        firestore: FirebaseFirestore,
        auth: FirebaseAuth,
        userNotificationRepository: UserNotificationRepository?,
        appLocaleManager: AppLocaleManager?,
        followerUid: String,
        artistId: String
    ) {
        if (userNotificationRepository == null || followerUid.isBlank() || artistId.isBlank()) return
        runCatching {
            val artistSnap = firestore.collection(FirestoreSchema.Collections.ARTISTS)
                .document(artistId)
                .get()
                .await()
            val ownerUid = (artistSnap.getString("owner_uid") ?: artistSnap.getString("ownerUid"))
                .orEmpty()
                .trim()
            if (ownerUid.isBlank() || ownerUid == followerUid) return@runCatching
            val artistName = (artistSnap.getString("name") ?: "").trim().ifBlank { artistId }
            val followerName = resolveDisplayName(firestore, auth, followerUid, appLocaleManager)
            val title = appLocaleManager?.getString(R.string.notif_artist_follow_title, followerName, artistName)
                ?: "$followerName đã theo dõi hồ sơ nghệ sĩ $artistName"
            val body = appLocaleManager?.getString(R.string.notif_artist_follow_body)
                ?: "Lượt theo dõi nghệ sĩ của bạn vừa tăng thêm."
            userNotificationRepository.recordNotification(
                uid = ownerUid,
                request = PushNavigationRequest(
                    notificationId = "artist_follow_${artistId}_$followerUid",
                    category = PushNotificationCategory.SOCIAL,
                    title = title,
                    body = body,
                    artistId = artistId,
                    actorUid = followerUid,
                    targetRoute = AppDestination.ArtistDetail.createRoute(artistId)
                ),
                source = FirestoreSchema.NotificationSources.SOCIAL
            )
        }
    }

    suspend fun notifyPublisherOwnerOnFollow(
        firestore: FirebaseFirestore,
        auth: FirebaseAuth,
        userNotificationRepository: UserNotificationRepository?,
        appLocaleManager: AppLocaleManager?,
        followerUid: String,
        publisherId: String
    ) {
        if (userNotificationRepository == null || followerUid.isBlank() || publisherId.isBlank()) return
        runCatching {
            val pubSnap = firestore.collection(FirestoreSchema.Collections.PUBLISHERS)
                .document(publisherId)
                .get()
                .await()
            val ownerUid = (pubSnap.getString("representative_uid") ?: pubSnap.getString("representativeUid"))
                .orEmpty()
                .trim()
            if (ownerUid.isBlank() || ownerUid == followerUid) return@runCatching
            val publisherName = (pubSnap.getString("name") ?: "").trim().ifBlank { publisherId }
            val followerName = resolveDisplayName(firestore, auth, followerUid, appLocaleManager)
            val title = appLocaleManager?.getString(R.string.notif_publisher_follow_title, followerName, publisherName)
                ?: "$followerName đã theo dõi nhà phát hành $publisherName"
            val body = appLocaleManager?.getString(R.string.notif_publisher_follow_body)
                ?: "Lượt theo dõi kênh phát hành của bạn vừa tăng thêm."
            userNotificationRepository.recordNotification(
                uid = ownerUid,
                request = PushNavigationRequest(
                    notificationId = "publisher_follow_${publisherId}_$followerUid",
                    category = PushNotificationCategory.SOCIAL,
                    title = title,
                    body = body,
                    actorUid = followerUid,
                    targetRoute = AppDestination.PublisherDetail.createRoute(publisherId)
                ),
                source = FirestoreSchema.NotificationSources.SOCIAL
            )
        }
    }

    suspend fun notifyEditorsForModerationReview(
        firestore: FirebaseFirestore,
        userNotificationRepository: UserNotificationRepository?,
        appLocaleManager: AppLocaleManager?,
        actorUid: String,
        targetType: String,
        targetId: String,
        targetTitle: String,
        publisherName: String,
        isUpdate: Boolean
    ) {
        if (userNotificationRepository == null || targetId.isBlank()) return
        runCatching {
            val editorUids = linkedSetOf<String>()
            runCatching {
                firestore.collection(FirestoreSchema.Collections.USER_ROLES)
                    .whereEqualTo("role_code", "editor")
                    .get()
                    .await()
                    .documents
                    .forEach { doc ->
                        val uid = (doc.getString("user_id") ?: doc.getString("userId")
                            ?: doc.id.substringBefore("__")).trim()
                        if (uid.isNotBlank()) editorUids.add(uid)
                    }
            }
            runCatching {
                firestore.collection(FirestoreSchema.Collections.USERS)
                    .whereArrayContains("admin_roles", "editor")
                    .get()
                    .await()
                    .documents
                    .forEach { doc ->
                        val uid = doc.id.trim()
                        if (uid.isNotBlank()) editorUids.add(uid)
                    }
            }
            editorUids.remove(actorUid.trim())
            if (editorUids.isEmpty()) return@runCatching

            val typeLabel = when (targetType.lowercase()) {
                "album" -> appLocaleManager?.getString(R.string.home_banner_badge_album) ?: "Album"
                "playlist" -> appLocaleManager?.getString(R.string.home_banner_badge_playlist) ?: "Playlist"
                else -> appLocaleManager?.getString(R.string.search_badge_song) ?: "Bài hát"
            }
            val safeTitle = targetTitle.trim().ifBlank { typeLabel }
            val safePub = publisherName.trim().ifBlank { "Nhà phát hành" }
            val title = if (isUpdate) {
                appLocaleManager?.getString(R.string.notif_editor_review_updated_title, typeLabel, safeTitle)
                    ?: "Cần duyệt lại $typeLabel: $safeTitle"
            } else {
                appLocaleManager?.getString(R.string.notif_editor_review_new_title, typeLabel, safeTitle)
                    ?: "Cần duyệt $typeLabel mới: $safeTitle"
            }
            val body = appLocaleManager?.getString(R.string.notif_editor_review_body, safePub, typeLabel)
                ?: "$safePub đã gửi/chỉnh sửa $typeLabel và đang chờ kiểm duyệt."
            val stamp = System.currentTimeMillis()
            editorUids.forEach { editorUid ->
                notifySafely(
                    userNotificationRepository = userNotificationRepository,
                    targetUid = editorUid,
                    request = PushNavigationRequest(
                        notificationId = "editor_review_${targetType}_${targetId}_$stamp",
                        category = PushNotificationCategory.SYSTEM,
                        title = title,
                        body = body,
                        actorUid = actorUid,
                        targetRoute = AppDestination.Governance.route
                    ),
                    source = FirestoreSchema.NotificationSources.GOVERNANCE
                )
            }
        }
    }

    suspend fun notifySafely(
        userNotificationRepository: UserNotificationRepository?,
        targetUid: String,
        request: PushNavigationRequest,
        source: String
    ) {
        val cleanUid = targetUid.trim()
        if (userNotificationRepository == null || cleanUid.isEmpty()) return
        runCatching {
            userNotificationRepository.recordNotification(
                uid = cleanUid,
                request = request,
                source = source
            )
        }
    }
}
