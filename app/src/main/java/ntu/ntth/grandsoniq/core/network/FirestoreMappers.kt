package ntu.ntth.grandsoniq.core.network

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import ntu.ntth.grandsoniq.core.auth.AdminRole
import ntu.ntth.grandsoniq.core.locale.AppLanguage
import ntu.ntth.grandsoniq.core.model.Album
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.AudioUrls
import ntu.ntth.grandsoniq.core.model.AuditLogEntry
import ntu.ntth.grandsoniq.core.model.Comment
import ntu.ntth.grandsoniq.core.model.DeviceSession
import ntu.ntth.grandsoniq.core.model.FeedbackReport
import ntu.ntth.grandsoniq.core.model.HomeBanner
import ntu.ntth.grandsoniq.core.model.ListeningRoom
import ntu.ntth.grandsoniq.core.model.ModerationStatus
import ntu.ntth.grandsoniq.core.model.PaymentOrderRecord
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Publisher
import ntu.ntth.grandsoniq.core.model.PublisherStatus
import ntu.ntth.grandsoniq.core.model.ReportStatus
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.Subscription
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.model.UserNotification
import ntu.ntth.grandsoniq.core.model.UserRoleAssignment
import ntu.ntth.grandsoniq.core.model.UserSettings
import ntu.ntth.grandsoniq.core.model.isPlaceholderAvatarUrl
import ntu.ntth.grandsoniq.core.notifications.PushNotificationCategory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Chuyển đổi an toàn giá trị thời gian từ Firestore (`Timestamp`, `Date`, hoặc `Number` epoch ms)
 * sang epoch milliseconds (`Long`), tránh crash `CustomClassMapper` khi gọi `toObject()`.
 */
internal fun Any?.toEpochMillis(default: Long = 0L): Long =
    toEpochMillisOrNull() ?: default

internal fun Any?.toEpochMillisOrNull(): Long? = when (this) {
    is Timestamp -> seconds * 1000L + nanoseconds / 1_000_000L
    is Date -> time
    is Number -> toLong()
    is String -> parseIsoDateMillisOrNull(this)
    else -> null
}

private fun parseIsoDateMillisOrNull(raw: String): Long? {
    val clean = raw.trim()
    if (clean.isEmpty()) return null
    clean.toLongOrNull()?.let { return it }
    val patterns = arrayOf("yyyy-MM-dd'T'HH:mm:ss'Z'", "yyyy-MM-dd")
    for (pattern in patterns) {
        val parsed = runCatching {
            SimpleDateFormat(pattern, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }.parse(clean)?.time
        }.getOrNull()
        if (parsed != null) return parsed
    }
    return null
}

private fun Map<String, Any?>.str(key: String, default: String = ""): String =
    (this[key] as? String) ?: default

private fun Map<String, Any?>.schemaStr(current: String, legacy: String, default: String = ""): String =
    (schemaValue(current, legacy) as? String) ?: default

private fun Map<String, Any?>.numLong(key: String, default: Long = 0L): Long =
    (this[key] as? Number)?.toLong() ?: default

private fun Map<String, Any?>.schemaNumLong(current: String, legacy: String, default: Long = 0L): Long =
    (schemaValue(current, legacy) as? Number)?.toLong() ?: default

private fun Map<String, Any?>.bool(key: String, default: Boolean = false): Boolean =
    (this[key] as? Boolean) ?: default

private fun Map<String, Any?>.schemaBool(current: String, legacy: String, default: Boolean = false): Boolean =
    (schemaValue(current, legacy) as? Boolean) ?: default

private fun Map<String, Any?>.schemaStrList(current: String, legacy: String): List<String> =
    (schemaValue(current, legacy) as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

private fun Map<String, Any?>.schemaStrMap(current: String, legacy: String): Map<String, String> =
    (schemaValue(current, legacy) as? Map<*, *>)?.entries
        ?.mapNotNull { (k, v) ->
            val keyStr = k as? String ?: return@mapNotNull null
            val valStr = v as? String ?: return@mapNotNull null
            keyStr to valStr
        }
        ?.toMap()
        ?: emptyMap()

private fun Map<String, Any?>.strList(key: String): List<String> =
    (this[key] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

private fun Map<String, Any?>.strMap(key: String): Map<String, String> =
    (this[key] as? Map<*, *>)?.entries
        ?.mapNotNull { (k, v) ->
            val keyStr = k as? String ?: return@mapNotNull null
            val valStr = v as? String ?: return@mapNotNull null
            keyStr to valStr
        }
        ?.toMap()
        ?: emptyMap()

@Suppress("UNCHECKED_CAST")
private fun Map<String, Any?>.subMap(key: String): Map<String, Any?> =
    (this[key] as? Map<String, Any?>) ?: emptyMap()

private inline fun <T> DocumentSnapshot.mapSafely(
    mapper: (docId: String, data: Map<String, Any?>) -> T
): T? {
    if (!exists()) return null
    val rawData = data ?: return null
    return mapper(id, rawData)
}

fun DocumentSnapshot.toUserSafe(): User? = mapSafely(::mapToUser)
fun DocumentSnapshot.toUserSettingsSafe(): UserSettings? = mapSafely { _, data -> mapToUserSettings(data) }
fun DocumentSnapshot.toUserNotificationSafe(): UserNotification? = mapSafely { docId, data ->
    mapToUserNotification(docId, data, pendingServerWrite = metadata.hasPendingWrites())
}
fun DocumentSnapshot.toSongSafe(): Song? = mapSafely(::mapToSong)
fun DocumentSnapshot.toPlaylistSafe(): Playlist? = mapSafely(::mapToPlaylist)
fun DocumentSnapshot.toArtistSafe(): Artist? = mapSafely(::mapToArtist)
fun DocumentSnapshot.toAlbumSafe(): Album? = mapSafely(::mapToAlbum)
fun DocumentSnapshot.toPublisherSafe(): Publisher? = mapSafely(::mapToPublisher)
fun DocumentSnapshot.toUserRoleSafe(): UserRoleAssignment? = mapSafely(::mapToUserRoleAssignment)
fun DocumentSnapshot.toFeedbackReportSafe(): FeedbackReport? = mapSafely(::mapToFeedbackReport)
fun DocumentSnapshot.toCommentSafe(): Comment? = mapSafely(::mapToComment)
fun DocumentSnapshot.toListeningRoomSafe(): ListeningRoom? = mapSafely(::mapToListeningRoom)
fun DocumentSnapshot.toSubscriptionSafe(): Subscription? = mapSafely(::mapToSubscription)
fun DocumentSnapshot.toPaymentOrderSafe(): PaymentOrderRecord? = mapSafely(::mapToPaymentOrder)
fun DocumentSnapshot.toHomeBannerSafe(): HomeBanner? = mapSafely(::mapToHomeBanner)
fun DocumentSnapshot.toAuditLogSafe(): AuditLogEntry? = mapSafely(::mapToAuditLog)
fun DocumentSnapshot.toDeviceSessionSafe(): DeviceSession? = mapSafely(::mapToDeviceSession)

internal fun mapToDeviceSession(docId: String, data: Map<String, Any?>): DeviceSession {
    val updatedAt = data.schemaValue("updated_at", "updatedAt").toEpochMillis()
    val signedInAt = data.schemaValue("signed_in_at", "signedInAt").toEpochMillis(default = updatedAt)
    val lastActiveAt = data.schemaValue("last_active_at", "lastActiveAt").toEpochMillis(default = updatedAt)
    val revokedAt = data.schemaValue("revoked_at", "revokedAt").toEpochMillis()
    return DeviceSession(
        deviceId = data.str("device_id", docId).ifBlank { docId },
        userId = data.schemaStr("user_id", "userId"),
        sessionToken = data.str("session_token"),
        deviceName = data.str("device_name"),
        manufacturer = data.str("manufacturer"),
        model = data.str("model"),
        osVersion = data.str("os_version"),
        appVersion = data.str("app_version"),
        platform = data.str("platform", DeviceSession.PLATFORM_ANDROID).ifBlank { DeviceSession.PLATFORM_ANDROID },
        sessionStatus = data.str("session_status", DeviceSession.STATUS_ACTIVE).ifBlank { DeviceSession.STATUS_ACTIVE },
        signedInAt = signedInAt,
        lastActiveAt = lastActiveAt,
        revokedAt = revokedAt,
        revokedByDeviceId = data.str("revoked_by_device_id"),
        revokedByDeviceName = data.str("revoked_by_device_name")
    )
}

internal fun mapToUser(docId: String, data: Map<String, Any?>): User {
    val rawSettings = data.subMap("settings")
    val normalizedTier = data["listening_tier"] as? String
    val isPremiumFlag = normalizedTier?.equals("premium", ignoreCase = true) ?: data.bool("isPremium")
    val rawTier = normalizedTier ?: data.str("listeningTier")
        .ifBlank { data.str("plan") }
        .ifBlank { if (isPremiumFlag) "premium" else "free" }
    val explicitRoles = data.schemaStrList("admin_roles", "adminRoles") + data.strList("roles")
    val singularRole = data.schemaStr("admin_role", "adminRole").ifBlank { data.str("role") }
    val mergedRoles = (explicitRoles + listOfNotNull(
        singularRole.takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) && !it.equals("user", ignoreCase = true) }
    ))
        .map { it.trim().lowercase() }
        .filter { it.isNotBlank() }
        .distinct()
    val rawStatus = data.str("account_status", data.str("accountStatus"))
        .ifBlank { if (data.bool("isLocked") || data.bool("disabled")) "locked" else "active" }

    val singleArtistId = data.schemaStr("artist_id", "artistId")
    val managedArtistIds = (
        data.schemaStrList("managed_artist_ids", "managedArtistIds") +
            listOfNotNull(singleArtistId.takeIf { it.isNotBlank() })
        )
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()

    return User(
        uid = data.str("uid", docId),
        displayName = data.str("display_name", data.str("displayName")),
        email = data.str("email"),
        emailVerified = data.schemaBool("email_verified", "emailVerified"),
        emailVerifiedAt = data.schemaValue("email_verified_at", "emailVerifiedAt").toEpochMillisOrNull(),
        twoFactorEnabled = data.schemaBool("two_factor_enabled", "mfa_enabled"),
        avatarUrl = (data.schemaValue("avatar_url", "avatarUrl") as? String).orEmpty(),
        gender = data.str("gender", "unspecified"),
        birthDate = data.schemaValue("birth_date", "birthDate").toEpochMillisOrNull(),
        onboardingStatus = data.schemaStr("onboarding_status", "onboardingStatus", "pending"),
        listeningTier = rawTier.lowercase(),
        isPremium = isPremiumFlag || rawTier.equals("premium", ignoreCase = true),
        premiumActivatedAt = data.schemaValue("premium_activated_at", "premiumActivatedAt").toEpochMillisOrNull(),
        premiumUntil = data.schemaValue("premium_until", "premiumUntil").toEpochMillisOrNull(),
        accountStatus = rawStatus.lowercase(),
        lockReason = (data.schemaValue("lock_reason", "lockReason") as? String).orEmpty(),
        lockedAt = data.schemaValue("locked_at", "lockedAt").toEpochMillisOrNull(),
        createdAt = data.schemaValue("created_at", "createdAt").toEpochMillis(),
        adminRoles = mergedRoles.mapNotNull(AdminRole::fromKey).distinct(),
        managedArtistIds = managedArtistIds,
        favoriteSongIds = data.schemaStrList("favorite_song_ids", "favoriteSongIds"),
        recentSongIds = data.schemaStrList("recent_song_ids", "recentSongIds"),
        favoriteArtistIds = data.schemaStrList("favorite_artist_ids", "favoriteArtistIds"),
        followingArtistIds = data.schemaStrList("following_artist_ids", "followingArtistIds"),
        followingUserIds = data.schemaStrList("following_user_ids", "followingUserIds"),
        savedAlbumIds = data.schemaStrList("saved_album_ids", "savedAlbumIds"),
        settings = mapToUserSettings(rawSettings)
    )
}

internal fun mapToUserSettings(data: Map<String, Any?>): UserSettings = UserSettings(
    languageCode = AppLanguage.fromCode(
        data.schemaStr("language_code", "languageCode", AppLanguage.DEFAULT_CODE)
    ).code,
    audioQuality = data.schemaStr("audio_quality", "audioQuality", "high"),
    wifiOnlyDownload = data.schemaBool("wifi_only_download", "wifiOnlyDownload", true),
    dataSaver = data.schemaBool("data_saver", "dataSaver", false),
    notifAccountSecurity = data.schemaBool("notif_account_security", "notifAccountSecurity", true),
    notifNewReleases = data.schemaBool("notif_new_releases", "notifNewReleases", true),
    notifPremiumUpdates = data.schemaBool("notif_premium_updates", "notifPremiumUpdates", true),
    notifSystemAnnouncements = data.schemaBool("notif_system_announcements", "notifSystemAnnouncements", true)
)

private fun Map<String, Any?>.schemaValue(current: String, legacy: String): Any? =
    if (containsKey(current)) this[current] else this[legacy]

internal fun mapToSong(docId: String, data: Map<String, Any?>): Song {
    val rawUrls = data.subMap("audio_urls").ifEmpty { data.subMap("audioUrls") }
    val rawArtistId = data.schemaStr("artist_id", "artistId")
    val rawArtistName = data.schemaStr("artist_name", "artistName")
    val explicitArtistIds = data.schemaStrList("artist_ids", "artistIds").filter { it.isNotBlank() }.distinct()
    val explicitArtistNames = data.schemaStrList("artist_names", "artistNames").filter { it.isNotBlank() }.distinct()
    val parsedArtistIds = explicitArtistIds
        .ifEmpty { listOfNotNull(rawArtistId.takeIf { it.isNotBlank() }) }
    val parsedArtistNames = explicitArtistNames
        .ifEmpty {
            rawArtistName.split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }
    val title = data.str("title")
    val rawModeration = data.schemaStr("moderation_status", "moderationStatus", "approved")
    return Song(
        releaseAt = data.schemaValue("release_at", "releaseAt").toEpochMillis(),
        id = data.str("id", docId),
        title = title,
        titleLowercase = data.schemaStr("title_lowercase", "titleLowercase").ifBlank { title.lowercase() },
        artistId = rawArtistId.ifBlank { parsedArtistIds.firstOrNull().orEmpty() },
        artistIds = parsedArtistIds,
        artistName = if (explicitArtistNames.isNotEmpty()) {
            explicitArtistNames.joinToString(", ")
        } else {
            rawArtistName.ifBlank { parsedArtistNames.joinToString(", ") }
        },
        artistNames = parsedArtistNames,
        albumId = data.schemaStr("album_id", "albumId"),
        trackNumber = data.schemaNumLong("track_number", "trackNumber", 0L).toInt(),
        publisherId = data.schemaStr("publisher_id", "publisherId"),
        playlistIds = data.schemaStrList("playlist_ids", "playlistIds").filter { it.isNotBlank() }.distinct(),
        genre = data.str("genre"),
        genreID = data.str("genre_id").ifBlank { data.str("genreId") }.ifBlank { data.str("genreID") },
        mood = data.str("mood"),
        bpm = (data.schemaValue("bpm", "tempo_bpm") as? Number)?.toInt()?.takeIf { it in 40..220 },
        vibeTags = data.schemaStrList("vibe_tags", "vibeTags")
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
            .distinct(),
        audioUrl = data.schemaStr("audio_url", "audioUrl"),
        audioUrls = AudioUrls(
            normal = rawUrls.str("normal"),
            high = rawUrls.str("high"),
            lossless = rawUrls.str("lossless")
        ),
        coverUrl = data.schemaStr("cover_url", "coverUrl"),
        mvUrl = data.schemaStr("mv_url", "mvUrl"),
        shortVideoUrl = data.schemaStr("short_video_url", "shortVideoUrl").ifBlank { data.str("video_url") },
        duration = data.schemaNumLong("duration_ms", "duration"),
        playCount = data.schemaNumLong("play_count", "playCount"),
        lyrics = data.str("lyrics"),
        replayGainDb = (data.schemaValue("replay_gain_db", "replayGainDb") as? Number)?.toFloat(),
        isPremium = data.schemaBool("is_premium", "isPremium"),
        moderationStatus = ModerationStatus.fromKey(rawModeration),
        submittedByUid = data.schemaStr("submitted_by_uid", "submittedByUid"),
        reviewedBy = data.schemaStr("reviewed_by", "reviewedBy"),
        reviewedAt = data.schemaValue("reviewed_at", "reviewedAt").toEpochMillisOrNull(),
        reviewNote = data.schemaStr("review_note", "reviewNote"),
        createdAt = data.schemaValue("created_at", "createdAt").toEpochMillis()
    )
}

internal fun mapToPlaylist(docId: String, data: Map<String, Any?>): Playlist {
    val ownerId = data.schemaStr("owner_id", "ownerId")
    val isPublic = data.schemaBool("is_public", "isPublic", true)
    val accessVersion = data.numLong("access_version", 0L)
    val rawCategory = data.str("category").trim()
    val isSystemOwner = ownerId.equals("demo_admin_01", ignoreCase = true) ||
        ownerId.equals("demo_editor_free_01", ignoreCase = true) ||
        ownerId.equals("system", ignoreCase = true) ||
        ownerId.isBlank()
    val resolvedCategory = when {
        rawCategory.isNotBlank() -> rawCategory
        isPublic && isSystemOwner -> "curated"
        else -> "user"
    }
    return Playlist(
        id = data.str("id", docId),
        name = data.str("name"),
        description = data.str("description"),
        ownerId = ownerId,
        ownerName = data.schemaStr("owner_name", "ownerName"),
        coverUrl = data.schemaStr("cover_url", "coverUrl"),
        category = resolvedCategory,
        songIds = data.schemaStrList("song_ids", "songIds"),
        isPublic = isPublic,
        isCollaborative = data.schemaBool("is_collaborative", "isCollaborative", false),
        accessVersion = accessVersion,
        friendsOnly = !isPublic && data["friends_only"] == true,
        collaboratorIds = if (accessVersion > 0) emptyList() else data.schemaStrList("collaborator_ids", "collaboratorIds"),
        memberRoles = if (accessVersion > 0) emptyMap() else
            data.schemaStrMap("members", "members") + data.schemaStrMap("member_roles", "memberRoles"),
        version = data.numLong("version", 0L),
        updatedAt = data.schemaValue("updated_at", "updatedAt").toEpochMillis(),
        lastEditedBy = data.schemaStr("last_edited_by", "lastEditedBy"),
        createdAt = data.schemaValue("created_at", "createdAt").toEpochMillis()
    )
}

internal fun mapToArtist(docId: String, data: Map<String, Any?>): Artist {
    val name = data.str("name")
    return Artist(
        id = data.str("id", docId),
        name = name,
        nameLowercase = data.schemaStr("name_lowercase", "nameLowercase").ifBlank { name.lowercase() },
        avatarUrl = data.schemaStr("avatar_url", "avatarUrl").takeUnless { isPlaceholderAvatarUrl(it) }.orEmpty(),
        coverUrl = data.schemaStr("cover_url", "coverUrl").takeUnless { isPlaceholderAvatarUrl(it) }.orEmpty(),
        bio = data.str("bio"),
        followerCount = data.schemaNumLong("follower_count", "followerCount"),
        isVerified = data.schemaBool("is_verified", "isVerified"),
        ownerUid = data.schemaStr("owner_uid", "ownerUid").ifBlank { data.str("managed_by_uid") }
    )
}

internal fun mapToAlbum(docId: String, data: Map<String, Any?>): Album {
    val title = data.str("title")
    val rawModeration = data.schemaStr("moderation_status", "moderationStatus", "approved")
    return Album(
        id = data.str("id", docId),
        title = title,
        titleLowercase = data.schemaStr("title_lowercase", "titleLowercase").ifBlank { title.lowercase() },
        artistId = data.schemaStr("artist_id", "artistId"),
        artistName = data.schemaStr("artist_name", "artistName"),
        publisherId = data.schemaStr("publisher_id", "publisherId"),
        coverUrl = data.schemaStr("cover_url", "coverUrl"),
        songIds = data.schemaStrList("song_ids", "songIds"),
        releaseDate = data.schemaValue("release_date", "releaseDate").toEpochMillis(),
        moderationStatus = ModerationStatus.fromKey(rawModeration),
        submittedByUid = data.schemaStr("submitted_by_uid", "submittedByUid"),
        reviewedBy = data.schemaStr("reviewed_by", "reviewedBy"),
        reviewedAt = data.schemaValue("reviewed_at", "reviewedAt").toEpochMillisOrNull(),
        reviewNote = data.schemaStr("review_note", "reviewNote"),
        createdAt = data.schemaValue("created_at", "createdAt").toEpochMillis()
    )
}

internal fun mapToPublisher(docId: String, data: Map<String, Any?>): Publisher = Publisher(
    id = data.str("id", docId),
    name = data.str("name"),
    representativeUid = data.schemaStr("representative_uid", "representativeUid"),
    logoUrl = (data.schemaValue("logo_url", "logoUrl") as? String).orEmpty(),
    coverUrl = data.schemaStr("cover_url", "coverUrl").takeUnless { isPlaceholderAvatarUrl(it) }.orEmpty(),
    isVerified = data.schemaBool("is_verified", "isVerified"),
    status = PublisherStatus.fromKey(data.str("status", "active")),
    createdAt = data.schemaValue("created_at", "createdAt").toEpochMillis(),
    followerCount = data.schemaNumLong("follower_count", "followerCount")
)

internal fun mapToUserRoleAssignment(docId: String, data: Map<String, Any?>): UserRoleAssignment? {
    val rawCode = data.schemaStr("role_code", "roleCode").ifBlank { data.str("role") }
    val role = AdminRole.fromKey(rawCode) ?: return null
    val uidFromId = docId.substringBefore("__", "")
    return UserRoleAssignment(
        id = docId,
        userId = data.schemaStr("user_id", "userId").ifBlank { uidFromId },
        roleCode = role,
        grantedBy = data.schemaStr("granted_by", "grantedBy"),
        grantedAt = data.schemaValue("granted_at", "grantedAt").toEpochMillis()
    )
}

internal fun mapToFeedbackReport(docId: String, data: Map<String, Any?>): FeedbackReport {
    val category = data.str("category", "feedback")
    val targetType = data.schemaStr("target_type", "targetType", "app")
    val targetId = data.schemaStr("target_id", "targetId")
    val feedbackType = data.schemaStr("feedback_type", "feedbackType").ifBlank { category }
    val relatedSongId = data.schemaStr("related_song_id", "relatedSongId")
        .ifBlank { if (targetType == "song") targetId else "" }
    val resolutionNote = data.schemaStr("resolution_note", "resolutionNote")
    val adminReply = data.schemaStr("admin_reply", "adminReply").ifBlank { resolutionNote }
    return FeedbackReport(
        id = data.str("id", docId),
        userId = data.schemaStr("user_id", "reporterUid"),
        category = category,
        feedbackType = feedbackType,
        relatedSongId = relatedSongId,
        targetType = targetType,
        targetId = targetId,
        publisherId = data.schemaStr("publisher_id", "publisherId"),
        title = data.schemaStr("title", "reason"),
        content = data.schemaStr("content", "detail").ifBlank { data.str("message") },
        status = ReportStatus.fromKey(data.str("status", "open")),
        resolutionNote = resolutionNote,
        adminReply = adminReply,
        handledBy = data.schemaStr("handled_by", "handledBy"),
        createdAt = data.schemaValue("created_at", "createdAt").toEpochMillis(),
        updatedAt = data.schemaValue("updated_at", "updatedAt").toEpochMillis()
    )
}

internal fun mapToComment(docId: String, data: Map<String, Any?>): Comment = Comment(
    id = data.str("id", docId),
    targetId = data.schemaStr("target_id", "targetId"),
    targetType = data.schemaStr("target_type", "targetType", "song"),
    userId = data.schemaStr("user_id", "userId"),
    userName = data.schemaStr("user_name", "userName"),
    userAvatar = data.schemaStr("user_avatar", "userAvatar"),
    content = data.str("content"),
    songPositionMs = (data.schemaValue("song_position_ms", "songPositionMs") as? Number)?.toLong(),
    createdAt = data.schemaValue("created_at", "createdAt").toEpochMillis()
)

internal fun mapToListeningRoom(docId: String, data: Map<String, Any?>): ListeningRoom = ListeningRoom(
    id = data.str("id", docId),
    hostId = data.schemaStr("host_id", "hostId"),
    roomName = data.schemaStr("room_name", "roomName"),
    isActive = data.schemaBool("is_active", "isActive", true),
    memberIds = data.schemaStrList("member_ids", "memberIds"),
    currentSongId = data.schemaStr("current_song_id", "currentSongId"),
    isPlaying = data.schemaBool("is_playing", "isPlaying"),
    positionMs = data.schemaNumLong("position_ms", "positionMs"),
    queueSongIds = data.schemaStrList("queue_song_ids", "queueSongIds"),
    updatedAt = data.schemaValue("updated_at", "updatedAt").toEpochMillis()
)

internal fun mapToSubscription(docId: String, data: Map<String, Any?>): Subscription = Subscription(
    id = data.str("id", docId),
    userId = data.str("user_id", data.str("userId")),
    planType = data.schemaStr("plan_type", "planType", "monthly"),
    amount = data.numLong("amount"),
    currency = data.str("currency", "VND"),
    provider = data.str("provider", "google_play"),
    status = data.str("status", "active"),
    startDate = data.schemaValue("start_date", "startDate").toEpochMillis(),
    endDate = data.schemaValue("end_date", "endDate").toEpochMillis(),
    orderId = data.str("order_id", data.str("orderId")),
    cancelledAt = data.schemaValue("cancelled_at", "cancelledAt").toEpochMillisOrNull(),
    cancellationReason = data.schemaValue("cancellation_reason", "cancellationReason") as? String
)

internal fun mapToPaymentOrder(docId: String, data: Map<String, Any?>): PaymentOrderRecord = PaymentOrderRecord(
    id = data.str("id", docId),
    userId = data.schemaStr("user_id", "userId"),
    planType = data.schemaStr("plan_type", "planType", "monthly"),
    amount = data.numLong("amount"),
    status = data.str("status", "pending"),
    provider = data.str("provider", "vnpay"),
    createdAt = data.schemaValue("created_at", "createdAt").toEpochMillis(),
    paidAt = data.schemaValue("paid_at", "paidAt").toEpochMillisOrNull()
)

internal fun mapToUserNotification(
    docId: String,
    data: Map<String, Any?>,
    pendingServerWrite: Boolean = false
): UserNotification {
    val rawCreated = data.schemaValue("created_at", "createdAt").toEpochMillisOrNull()
    val resolvedCreated = when {
        rawCreated != null && rawCreated > 0L -> rawCreated
        pendingServerWrite -> System.currentTimeMillis()
        else -> 0L
    }
    return UserNotification(
        id = data.str("id", docId),
        userId = data.schemaStr("user_id", "userId"),
        actorUid = data.schemaStr("actor_uid", "actorUid"),
        dedupKey = data.schemaStr("dedup_key", "dedupKey"),
        category = PushNotificationCategory.fromWireKey(data.str("type")),
        title = data.str("title"),
        body = data.str("body"),
        songId = data.schemaStr("song_id", "songId"),
        albumId = data.schemaStr("album_id", "albumId"),
        artistId = data.schemaStr("artist_id", "artistId"),
        playlistId = data.schemaStr("playlist_id", "playlistId"),
        targetRoute = data.schemaStr("target_route", "targetRoute"),
        isCritical = data.schemaBool("is_critical", "isCritical"),
        source = data.str("source", "system"),
        isRead = data.schemaBool("is_read", "isRead"),
        readAtMs = data.schemaValue("read_at", "readAt").toEpochMillisOrNull(),
        createdAtMs = resolvedCreated,
        pendingServerWrite = pendingServerWrite
    )
}

internal fun mapToHomeBanner(docId: String, data: Map<String, Any?>): HomeBanner = HomeBanner(
    id = data.str("id", docId),
    title = data.str("title"),
    subtitle = data.str("subtitle"),
    detailContent = data.schemaStr("detail_content", "detailContent", "content"),
    imageUrl = data.schemaStr("image_url", "imageUrl"),
    attachmentUrl = data.schemaStr("attachment_url", "attachmentUrl"),
    attachmentName = data.schemaStr("attachment_name", "attachmentName"),
    attachmentMimeType = data.schemaStr("attachment_mime_type", "attachmentMimeType"),
    targetType = HomeBanner.normalizeTargetType(data.schemaStr("target_type", "targetType", HomeBanner.TARGET_PLAYLIST)),
    targetId = data.schemaStr("target_id", "targetId"),
    priority = data.numLong("priority").toInt(),
    isActive = data.schemaBool("is_active", "isActive", true),
    updatedBy = data.schemaStr("updated_by", "updatedBy"),
    updatedAt = data.schemaValue("updated_at", "updatedAt").toEpochMillis()
)

internal fun mapToAuditLog(docId: String, data: Map<String, Any?>): AuditLogEntry {
    val rawDetails = (data["details"] as? Map<*, *>)?.entries
        ?.mapNotNull { (k, v) ->
            val keyStr = k as? String ?: return@mapNotNull null
            val valStr = v?.toString() ?: return@mapNotNull null
            keyStr to valStr
        }
        ?.toMap()
        ?: emptyMap()
    return AuditLogEntry(
        id = data.str("id", docId),
        actorUid = data.schemaStr("actor_uid", "actorUid"),
        actorEmail = data.schemaStr("actor_email", "actorEmail"),
        actorRoles = data.schemaStrList("actor_roles", "actorRoles"),
        action = data.str("action"),
        targetType = data.schemaStr("target_type", "targetType"),
        targetId = data.schemaStr("target_id", "targetId"),
        summary = data.str("summary"),
        details = rawDetails,
        createdAt = data.schemaValue("created_at", "createdAt").toEpochMillis()
    )
}
