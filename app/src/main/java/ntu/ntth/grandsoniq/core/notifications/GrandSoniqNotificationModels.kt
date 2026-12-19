package ntu.ntth.grandsoniq.core.notifications

import android.content.Intent
import ntu.ntth.grandsoniq.core.database.NotificationPreferences

object GrandSoniqNotificationChannels {
    const val CHANNEL_ACCOUNT_SECURITY = "grandsoniq_account_security"
    const val CHANNEL_MUSIC_RELEASES = "grandsoniq_music_releases"
    const val CHANNEL_PREMIUM = "grandsoniq_premium"
    const val CHANNEL_SOCIAL = "grandsoniq_social"
    const val CHANNEL_SYSTEM = "grandsoniq_system"
}

enum class PushNotificationCategory(
    val wireKey: String,
    val channelId: String
) {
    ACCOUNT("account", GrandSoniqNotificationChannels.CHANNEL_ACCOUNT_SECURITY),
    SECURITY("security", GrandSoniqNotificationChannels.CHANNEL_ACCOUNT_SECURITY),
    NEW_SONG("new_song", GrandSoniqNotificationChannels.CHANNEL_MUSIC_RELEASES),
    NEW_ALBUM("new_album", GrandSoniqNotificationChannels.CHANNEL_MUSIC_RELEASES),
    PREMIUM("premium", GrandSoniqNotificationChannels.CHANNEL_PREMIUM),
    SOCIAL("social", GrandSoniqNotificationChannels.CHANNEL_SOCIAL),
    SYSTEM("system", GrandSoniqNotificationChannels.CHANNEL_SYSTEM);

    companion object {
        fun fromWireKey(raw: String?): PushNotificationCategory {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return when (normalized) {
                "follow", "social", "collab", "live_jam", "reaction" -> SOCIAL
                else -> entries.firstOrNull { it.wireKey == normalized } ?: SYSTEM
            }
        }
    }
}

data class PushNavigationRequest(
    val seq: Long = 0L,
    val notificationId: String = "",
    val category: PushNotificationCategory = PushNotificationCategory.SYSTEM,
    val title: String = "",
    val body: String = "",
    val songId: String = "",
    val albumId: String = "",
    val artistId: String = "",
    val playlistId: String = "",
    val actorUid: String = "",
    val targetRoute: String = "",
    val isCritical: Boolean = false
)

object PushNotificationParser {
    const val EXTRA_NOTIF_ID = "notificationId"
    const val EXTRA_NOTIF_TYPE = "type"
    const val EXTRA_TITLE = "title"
    const val EXTRA_BODY = "body"
    const val EXTRA_SONG_ID = "songId"
    const val EXTRA_ALBUM_ID = "albumId"
    const val EXTRA_ARTIST_ID = "artistId"
    const val EXTRA_PLAYLIST_ID = "playlistId"
    const val EXTRA_ACTOR_UID = "actorUid"
    const val EXTRA_TARGET_ROUTE = "targetRoute"
    const val EXTRA_CRITICAL = "critical"

    fun fromDataMap(
        data: Map<String, String>,
        fallbackTitle: String = "",
        fallbackBody: String = "",
        seq: Long = System.nanoTime()
    ): PushNavigationRequest {
        val category = PushNotificationCategory.fromWireKey(data[EXTRA_NOTIF_TYPE])
        val title = data[EXTRA_TITLE]?.trim().orEmpty().ifBlank { fallbackTitle.trim() }
        val body = data[EXTRA_BODY]?.trim().orEmpty().ifBlank { fallbackBody.trim() }
        val rawId = data[EXTRA_NOTIF_ID]?.trim().orEmpty()
        val dedupId = rawId.ifBlank { "${category.wireKey}:$title:$body:${data[EXTRA_SONG_ID].orEmpty()}:${data[EXTRA_ALBUM_ID].orEmpty()}" }
        return PushNavigationRequest(
            seq = seq,
            notificationId = dedupId,
            category = category,
            title = title.ifBlank { defaultTitleFor(category) },
            body = body,
            songId = data[EXTRA_SONG_ID]?.trim().orEmpty(),
            albumId = data[EXTRA_ALBUM_ID]?.trim().orEmpty(),
            artistId = data[EXTRA_ARTIST_ID]?.trim().orEmpty(),
            playlistId = data[EXTRA_PLAYLIST_ID]?.trim().orEmpty(),
            actorUid = data[EXTRA_ACTOR_UID]?.trim().orEmpty(),
            targetRoute = data[EXTRA_TARGET_ROUTE]?.trim().orEmpty(),
            isCritical = data[EXTRA_CRITICAL].equals("true", ignoreCase = true)
        )
    }

    fun fromIntent(intent: Intent?, seq: Long = System.nanoTime()): PushNavigationRequest? {
        val extras = intent?.extras ?: return null
        val type = extras.getString(EXTRA_NOTIF_TYPE)?.trim().orEmpty()
        val songId = extras.getString(EXTRA_SONG_ID)?.trim().orEmpty()
        val albumId = extras.getString(EXTRA_ALBUM_ID)?.trim().orEmpty()
        val artistId = extras.getString(EXTRA_ARTIST_ID)?.trim().orEmpty()
        val playlistId = extras.getString(EXTRA_PLAYLIST_ID)?.trim().orEmpty()
        val actorUid = extras.getString(EXTRA_ACTOR_UID)?.trim().orEmpty()
        val targetRoute = extras.getString(EXTRA_TARGET_ROUTE)?.trim().orEmpty()
        if (type.isBlank() && songId.isBlank() && albumId.isBlank() && artistId.isBlank() && playlistId.isBlank() && actorUid.isBlank() && targetRoute.isBlank()) {
            return null
        }
        val map = buildMap {
            if (type.isNotBlank()) put(EXTRA_NOTIF_TYPE, type)
            extras.getString(EXTRA_NOTIF_ID)?.let { put(EXTRA_NOTIF_ID, it) }
            extras.getString(EXTRA_TITLE)?.let { put(EXTRA_TITLE, it) }
            extras.getString(EXTRA_BODY)?.let { put(EXTRA_BODY, it) }
            extras.getString(EXTRA_CRITICAL)?.let { put(EXTRA_CRITICAL, it) }
            if (songId.isNotBlank()) put(EXTRA_SONG_ID, songId)
            if (albumId.isNotBlank()) put(EXTRA_ALBUM_ID, albumId)
            if (artistId.isNotBlank()) put(EXTRA_ARTIST_ID, artistId)
            if (playlistId.isNotBlank()) put(EXTRA_PLAYLIST_ID, playlistId)
            if (actorUid.isNotBlank()) put(EXTRA_ACTOR_UID, actorUid)
            if (targetRoute.isNotBlank()) put(EXTRA_TARGET_ROUTE, targetRoute)
        }
        return fromDataMap(map, seq = seq)
    }

    fun isCategoryAllowed(
        category: PushNotificationCategory,
        prefs: NotificationPreferences,
        isCritical: Boolean = false
    ): Boolean {
        if (isCritical && category == PushNotificationCategory.SECURITY) return true
        return when (category) {
            PushNotificationCategory.ACCOUNT,
            PushNotificationCategory.SECURITY,
            PushNotificationCategory.SOCIAL -> prefs.accountSecurityEnabled
            PushNotificationCategory.NEW_SONG,
            PushNotificationCategory.NEW_ALBUM -> prefs.newReleasesEnabled
            PushNotificationCategory.PREMIUM -> prefs.premiumUpdatesEnabled
            PushNotificationCategory.SYSTEM -> prefs.systemAnnouncementsEnabled
        }
    }

    fun defaultTitleFor(category: PushNotificationCategory): String = when (category) {
        PushNotificationCategory.ACCOUNT -> "Thông báo tài khoản"
        PushNotificationCategory.SECURITY -> "Cảnh báo bảo mật GrandSoniq"
        PushNotificationCategory.NEW_SONG -> "Bài hát mới phát hành"
        PushNotificationCategory.NEW_ALBUM -> "Album mới phát hành"
        PushNotificationCategory.PREMIUM -> "GrandSoniq Premium"
        PushNotificationCategory.SOCIAL -> "Hoạt động bạn bè"
        PushNotificationCategory.SYSTEM -> "Thông báo từ GrandSoniq"
    }
}
