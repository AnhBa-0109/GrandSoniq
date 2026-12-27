package ntu.ntth.grandsoniq.core.network

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.WriteBatch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.PlaylistAccessChange
import ntu.ntth.grandsoniq.core.notifications.*
import ntu.ntth.grandsoniq.navigation.AppDestination

// Commit the initial grants and the playlist together. A failed invite must not leave a partial playlist.
internal fun WriteBatch.addPlaylistGrants(
    ref: DocumentReference, owner: String, choice: PlaylistAccessChange, now: Timestamp
) {
    require(owner !in choice.grants)
    val members = ref.firestore.collection(FirestoreSchema.Collections.PLAYLIST_MEMBERS)
    for ((uid, role) in choice.grants) {
        set(members.document(FirestoreSchema.compositeId(ref.id, uid)), mapOf(
            "playlist_id" to ref.id, "user_id" to uid, "member_role" to role.firestoreValue, "joined_at" to now
        ))
    }
}

internal suspend fun notifyPlaylistInvites(
    original: Playlist, recipients: Set<String>, userNotificationRepository: UserNotificationRepository?,
    appLocaleManager: AppLocaleManager
) {
    if (userNotificationRepository == null) return
    val id = original.id
    val uid = original.ownerId
    for (person in recipients) {
        AppNotificationTriggers.notifySafely(
            userNotificationRepository = userNotificationRepository,
            targetUid = person,
            request = PushNavigationRequest(
                notificationId = "playlist_access_" + id + "_" + person,
                category = PushNotificationCategory.SOCIAL,
                title = appLocaleManager.getString(R.string.playlist_access_invite),
                body = appLocaleManager.getString(R.string.playlist_access_body,
                    original.ownerName, original.name),
                playlistId = id, actorUid = uid,
                targetRoute = AppDestination.PlaylistDetail.createRoute(id, isCollabInvite = false)
            ),
            source = FirestoreSchema.NotificationSources.SOCIAL
        )
    }
}
