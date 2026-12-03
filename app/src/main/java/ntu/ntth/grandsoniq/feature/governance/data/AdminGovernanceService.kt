package ntu.ntth.grandsoniq.feature.governance.data

import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.auth.AdminRole
import ntu.ntth.grandsoniq.core.auth.AppPermission
import ntu.ntth.grandsoniq.core.auth.TierQuotaConfig
import ntu.ntth.grandsoniq.core.model.ArtistAnalyticsSummary
import ntu.ntth.grandsoniq.core.model.AuditLogEntry
import ntu.ntth.grandsoniq.core.model.CatalogSubmission
import ntu.ntth.grandsoniq.core.model.ContentReport
import ntu.ntth.grandsoniq.core.model.HomeBanner
import ntu.ntth.grandsoniq.core.model.ModerationStatus
import ntu.ntth.grandsoniq.core.model.ReportStatus
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.network.toAlbumSafe
import ntu.ntth.grandsoniq.core.network.toArtistSafe
import ntu.ntth.grandsoniq.core.network.toEpochMillis
import ntu.ntth.grandsoniq.core.network.toSongSafe
import ntu.ntth.grandsoniq.core.network.toUserSafe
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Service điều phối các thao tác quản trị (Artist, Editor, Admin):
 * - Luôn kiểm tra quyền trước bằng [AccessControlManager.requireFresh].
 * - Gọi Cloud Function xác thực phía máy chủ (kèm Firebase ID Token) và chỉ fallback sang Firestore
 *   (được bảo vệ bởi Security Rules) khi Cloud Function chưa được deploy ở môi trường dev.
 */
@Singleton
class AdminGovernanceService @Inject constructor(
    private val accessControlManager: AccessControlManager,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {

    // region Artist Operations

    suspend fun updateOwnArtistProfile(
        artistId: String,
        bio: String,
        avatarUrl: String? = null,
        coverUrl: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(artistId.isNotBlank()) { "Thiếu mã nghệ sĩ" }
            accessControlManager.requireFresh(
                permission = AppPermission.EDIT_OWN_ARTIST_PROFILE,
                targetArtistId = artistId
            )

            val payload = JSONObject().apply {
                put("artistId", artistId)
                put("bio", bio.trim())
                if (!avatarUrl.isNullOrBlank()) put("avatarUrl", avatarUrl.trim())
                if (!coverUrl.isNullOrBlank()) put("coverUrl", coverUrl.trim())
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("updateOwnArtistProfile", payload)) {
                is CloudCallOutcome.Success -> return@runCatching
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            val updates = mutableMapOf<String, Any>(
                "bio" to bio.trim(),
                "updatedAt" to Timestamp.now()
            )
            if (!avatarUrl.isNullOrBlank()) updates["avatarUrl"] = avatarUrl.trim()
            if (!coverUrl.isNullOrBlank()) updates["coverUrl"] = coverUrl.trim()
            firestore.collection("artists").document(artistId).update(updates).await()
            Unit
        }
    }

    suspend fun submitSongForReview(
        artistId: String,
        title: String,
        genre: String,
        audioUrl: String,
        coverUrl: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(title.isNotBlank()) { "Vui lòng nhập tên bài hát" }
            val user = accessControlManager.requireFresh(
                permission = AppPermission.MANAGE_OWN_ARTIST_CATALOG,
                targetArtistId = artistId
            )
            val uid = user?.uid ?: auth.currentUser?.uid ?: error("Chưa đăng nhập")

            val payload = JSONObject().apply {
                put("artistId", artistId)
                put("title", title.trim())
                put("genre", genre.ifBlank { "V-Pop" })
                put("audioUrl", audioUrl.trim())
                put("coverUrl", coverUrl.trim())
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("submitArtistSong", payload)) {
                is CloudCallOutcome.Success -> {
                    val id = res.data.optString("songId")
                    if (id.isNotBlank()) return@runCatching id
                }
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            val artist = firestore.collection("artists").document(artistId).get().await().toArtistSafe()
            val artistName = artist?.name?.ifBlank { artistId } ?: artistId
            val docRef = firestore.collection("songs").document()
            val cleanTitle = title.trim()
            val songPayload = hashMapOf(
                "id" to docRef.id,
                "title" to cleanTitle,
                "titleLowercase" to cleanTitle.lowercase(),
                "artistId" to artistId,
                "artistIds" to listOf(artistId),
                "artistName" to artistName,
                "artistNames" to listOf(artistName),
                "albumId" to "",
                "playlistIds" to emptyList<String>(),
                "genre" to genre.ifBlank { "V-Pop" },
                "mood" to "Chill",
                "audioUrl" to audioUrl.trim(),
                "audioUrls" to mapOf(
                    "normal" to audioUrl.trim(),
                    "high" to audioUrl.trim(),
                    "lossless" to ""
                ),
                "coverUrl" to coverUrl.trim().ifBlank { artist?.avatarUrl.orEmpty() },
                "duration" to 180_000L,
                "playCount" to 0L,
                "lyrics" to "",
                "isPremium" to false,
                "moderationStatus" to ModerationStatus.PENDING_REVIEW.key,
                "submittedByUid" to uid,
                "createdAt" to Timestamp.now()
            )
            docRef.set(songPayload).await()
            docRef.id
        }
    }

    suspend fun loadMyArtistAnalytics(artistId: String? = null): Result<ArtistAnalyticsSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val user = accessControlManager.requireFresh(
                    permission = AppPermission.VIEW_OWN_ARTIST_ANALYTICS,
                    targetArtistId = artistId
                )
                val targetId = artistId?.takeIf { it.isNotBlank() }
                    ?: user?.managedArtistIds?.firstOrNull()
                    ?: error("Tài khoản chưa gắn artistId sở hữu")

                val artist = firestore.collection("artists").document(targetId).get().await().toArtistSafe()
                val songsByArray = firestore.collection("songs")
                    .whereArrayContains("artistIds", targetId)
                    .get()
                    .await()
                val songsByPrimary = firestore.collection("songs")
                    .whereEqualTo("artistId", targetId)
                    .get()
                    .await()

                val uniqueSongDocs = (songsByArray.documents + songsByPrimary.documents).distinctBy { it.id }
                val songs = uniqueSongDocs.mapNotNull { it.toSongSafe() }
                val pendingCount = uniqueSongDocs.count { doc ->
                    ModerationStatus.fromKey(doc.getString("moderationStatus")) == ModerationStatus.PENDING_REVIEW
                }
                val approvedCount = uniqueSongDocs.count { doc ->
                    ModerationStatus.fromKey(doc.getString("moderationStatus")) == ModerationStatus.APPROVED
                }
                val albumsCount = firestore.collection("albums")
                    .whereEqualTo("artistId", targetId)
                    .get()
                    .await()
                    .size()

                ArtistAnalyticsSummary(
                    artistId = targetId,
                    artistName = artist?.name ?: targetId,
                    followerCount = artist?.followerCount ?: 0L,
                    totalSongs = songs.size,
                    approvedSongs = approvedCount,
                    pendingSongs = pendingCount,
                    totalAlbums = albumsCount,
                    totalSongPlays = songs.sumOf { it.playCount },
                    topSongs = songs.sortedByDescending { it.playCount }.take(5)
                )
            }
        }

    // endregion

    // region Editor & Admin Catalog Moderation

    suspend fun loadPendingSubmissions(): Result<List<CatalogSubmission>> =
        withContext(Dispatchers.IO) {
            runCatching {
                accessControlManager.requireFresh(AppPermission.REVIEW_SUBMISSIONS)
                val songSnap = firestore.collection("songs")
                    .whereIn("moderationStatus", listOf("pending_review", "rejected", "removed"))
                    .limit(30)
                    .get()
                    .await()
                val albumSnap = firestore.collection("albums")
                    .whereIn("moderationStatus", listOf("pending_review", "rejected", "removed"))
                    .limit(20)
                    .get()
                    .await()

                val songItems = songSnap.documents.mapNotNull { doc ->
                    val song = doc.toSongSafe() ?: return@mapNotNull null
                    CatalogSubmission(
                        id = doc.id,
                        type = "song",
                        title = song.title,
                        artistId = song.artistId,
                        artistName = song.artistName,
                        submittedByUid = doc.getString("submittedByUid").orEmpty(),
                        moderationStatus = ModerationStatus.fromKey(doc.getString("moderationStatus")),
                        reviewNote = doc.getString("reviewNote").orEmpty(),
                        playCount = song.playCount,
                        createdAt = song.createdAt
                    )
                }
                val albumItems = albumSnap.documents.mapNotNull { doc ->
                    val album = doc.toAlbumSafe() ?: return@mapNotNull null
                    CatalogSubmission(
                        id = doc.id,
                        type = "album",
                        title = album.title,
                        artistId = album.artistId,
                        artistName = album.artistName,
                        submittedByUid = doc.getString("submittedByUid").orEmpty(),
                        moderationStatus = ModerationStatus.fromKey(doc.getString("moderationStatus")),
                        reviewNote = doc.getString("reviewNote").orEmpty(),
                        createdAt = album.releaseDate
                    )
                }
                (songItems + albumItems).sortedByDescending { it.createdAt }
            }
        }

    suspend fun reviewSubmission(
        type: String,
        targetId: String,
        approve: Boolean,
        note: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val actor = accessControlManager.requireFresh(AppPermission.REVIEW_SUBMISSIONS)
            val status = if (approve) ModerationStatus.APPROVED else ModerationStatus.REJECTED

            val payload = JSONObject().apply {
                put("targetType", type)
                put("targetId", targetId)
                put("moderationStatus", status.key)
                put("reviewNote", note.trim())
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("reviewCatalogSubmission", payload)) {
                is CloudCallOutcome.Success -> return@runCatching
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            val collection = if (type == "album") "albums" else "songs"
            firestore.collection(collection).document(targetId).update(
                mapOf(
                    "moderationStatus" to status.key,
                    "reviewNote" to note.trim(),
                    "reviewedBy" to (actor?.uid ?: auth.currentUser?.uid.orEmpty()),
                    "reviewedAt" to Timestamp.now()
                )
            ).await()
            Unit
        }
    }

    suspend fun removeViolatingContent(
        targetType: String,
        targetId: String,
        reason: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val actor = accessControlManager.requireFresh(AppPermission.REMOVE_VIOLATING_CONTENT)
            val payload = JSONObject().apply {
                put("targetType", targetType)
                put("targetId", targetId)
                put("moderationStatus", ModerationStatus.REMOVED.key)
                put("reviewNote", reason.trim())
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("reviewCatalogSubmission", payload)) {
                is CloudCallOutcome.Success -> return@runCatching
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            val collection = when (targetType) {
                "album" -> "albums"
                "playlist" -> "playlists"
                "comment" -> "comments"
                else -> "songs"
            }
            if (collection == "comments") {
                firestore.collection(collection).document(targetId).delete().await()
            } else {
                firestore.collection(collection).document(targetId).update(
                    mapOf(
                        "moderationStatus" to ModerationStatus.REMOVED.key,
                        "removalReason" to reason.trim(),
                        "reviewedBy" to (actor?.uid ?: auth.currentUser?.uid.orEmpty()),
                        "reviewedAt" to Timestamp.now()
                    )
                ).await()
            }
            Unit
        }
    }

    suspend fun loadHomeBanners(): Result<List<HomeBanner>> = withContext(Dispatchers.IO) {
        runCatching {
            val docs = firestore.collection("home_banners")
                .orderBy("priority", Query.Direction.DESCENDING)
                .limit(20)
                .get()
                .await()
                .documents
            docs.map { doc ->
                HomeBanner(
                    id = doc.id,
                    title = doc.getString("title").orEmpty(),
                    subtitle = doc.getString("subtitle").orEmpty(),
                    imageUrl = doc.getString("imageUrl").orEmpty(),
                    targetType = doc.getString("targetType").orEmpty(),
                    targetId = doc.getString("targetId").orEmpty(),
                    priority = (doc.getLong("priority") ?: 0L).toInt(),
                    isActive = doc.getBoolean("isActive") ?: true,
                    updatedBy = doc.getString("updatedBy").orEmpty(),
                    updatedAt = doc.get("updatedAt").toEpochMillis()
                )
            }
        }
    }

    suspend fun upsertHomeBanner(banner: HomeBanner): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val actor = accessControlManager.requireFresh(AppPermission.MANAGE_HOME_BANNERS)
            val col = firestore.collection("home_banners")
            val docRef = if (banner.id.isBlank()) col.document() else col.document(banner.id)
            val uid = actor?.uid ?: auth.currentUser?.uid.orEmpty()

            val payload = mapOf(
                "id" to docRef.id,
                "title" to banner.title.trim(),
                "subtitle" to banner.subtitle.trim(),
                "imageUrl" to banner.imageUrl.trim(),
                "targetType" to banner.targetType.ifBlank { "playlist" },
                "targetId" to banner.targetId.trim(),
                "priority" to banner.priority,
                "isActive" to banner.isActive,
                "updatedBy" to uid,
                "updatedAt" to Timestamp.now()
            )
            docRef.set(payload, SetOptions.merge()).await()
            docRef.id
        }
    }

    suspend fun loadContentReports(): Result<List<ContentReport>> = withContext(Dispatchers.IO) {
        runCatching {
            accessControlManager.requireFresh(AppPermission.HANDLE_USER_REPORTS)
            val docs = firestore.collection("content_reports")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(40)
                .get()
                .await()
                .documents
            docs.map { doc ->
                ContentReport(
                    id = doc.id,
                    reporterUid = doc.getString("reporterUid").orEmpty(),
                    targetType = doc.getString("targetType").orEmpty(),
                    targetId = doc.getString("targetId").orEmpty(),
                    reason = doc.getString("reason").orEmpty(),
                    detail = doc.getString("detail").orEmpty(),
                    status = ReportStatus.fromKey(doc.getString("status")),
                    resolutionNote = doc.getString("resolutionNote").orEmpty(),
                    handledBy = doc.getString("handledBy").orEmpty(),
                    createdAt = doc.get("createdAt").toEpochMillis(),
                    updatedAt = doc.get("updatedAt").toEpochMillis()
                )
            }
        }
    }

    suspend fun handleContentReport(
        reportId: String,
        status: ReportStatus,
        resolutionNote: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val actor = accessControlManager.requireFresh(AppPermission.HANDLE_USER_REPORTS)
            val uid = actor?.uid ?: auth.currentUser?.uid.orEmpty()
            firestore.collection("content_reports").document(reportId).update(
                mapOf(
                    "status" to status.key,
                    "resolutionNote" to resolutionNote.trim(),
                    "handledBy" to uid,
                    "updatedAt" to Timestamp.now()
                )
            ).await()
            Unit
        }
    }

    suspend fun submitUserReport(
        targetType: String,
        targetId: String,
        reason: String,
        detail: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val actor = accessControlManager.requireFresh(AppPermission.SOCIAL_INTERACT)
            val uid = actor?.uid ?: auth.currentUser?.uid ?: error("Cần đăng nhập để gửi báo cáo")
            val docRef = firestore.collection("content_reports").document()
            docRef.set(
                mapOf(
                    "id" to docRef.id,
                    "reporterUid" to uid,
                    "targetType" to targetType,
                    "targetId" to targetId,
                    "reason" to reason.trim(),
                    "detail" to detail.trim(),
                    "status" to ReportStatus.OPEN.key,
                    "resolutionNote" to "",
                    "handledBy" to "",
                    "createdAt" to Timestamp.now(),
                    "updatedAt" to Timestamp.now()
                )
            ).await()
            docRef.id
        }
    }

    // endregion

    // region Admin System Governance

    suspend fun loadManagedUsers(): Result<List<User>> = withContext(Dispatchers.IO) {
        runCatching {
            accessControlManager.requireFresh(AppPermission.MANAGE_USERS_AND_ROLES)
            firestore.collection("users")
                .limit(50)
                .get()
                .await()
                .documents
                .mapNotNull { it.toUserSafe() }
        }
    }

    suspend fun setAccountLocked(
        targetUid: String,
        locked: Boolean,
        reason: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            accessControlManager.requireFresh(AppPermission.LOCK_UNLOCK_ACCOUNTS)
            val payload = JSONObject().apply {
                put("targetUid", targetUid)
                put("accountStatus", if (locked) "locked" else "active")
                put("lockReason", reason.trim())
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("setAccountRoleAndTier", payload)) {
                is CloudCallOutcome.Success -> return@runCatching
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }
            firestore.collection("users").document(targetUid).update(
                mapOf(
                    "accountStatus" to if (locked) "locked" else "active",
                    "lockReason" to if (locked) reason.trim() else "",
                    "lockedAt" to if (locked) Timestamp.now() else null
                )
            ).await()
            Unit
        }
    }

    suspend fun updateUserAdminRoles(
        targetUid: String,
        roles: Set<AdminRole>,
        managedArtistIds: List<String> = emptyList()
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            accessControlManager.requireFresh(AppPermission.ASSIGN_REVOKE_ROLES)
            val roleKeys = roles.map { it.key }.sorted()
            val payload = JSONObject().apply {
                put("targetUid", targetUid)
                put("adminRoles", JSONArray(roleKeys))
                put("managedArtistIds", JSONArray(managedArtistIds))
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("setAccountRoleAndTier", payload)) {
                is CloudCallOutcome.Success -> return@runCatching
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }
            firestore.collection("users").document(targetUid).update(
                mapOf(
                    "adminRoles" to roleKeys,
                    "managedArtistIds" to managedArtistIds
                )
            ).await()
            Unit
        }
    }

    suspend fun updateTierQuotaConfig(config: TierQuotaConfig): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val actor = accessControlManager.requireFresh(AppPermission.CONFIGURE_TIER_QUOTAS)
                val uid = actor?.uid ?: auth.currentUser?.uid.orEmpty()
                val nextVersion = config.version + 1L
                val payload = JSONObject().apply {
                    put("guestPreviewSeconds", config.guestPreviewSeconds)
                    put("freeDailySkipLimit", config.freeDailySkipLimit)
                    put("freeDailyAiPlaylistLimit", config.freeDailyAiPlaylistLimit)
                    put("premiumDailyAiPlaylistLimit", config.premiumDailyAiPlaylistLimit)
                    put("freeAllowedQualities", JSONArray(config.freeAllowedQualities.map { it.key }))
                    put("premiumAllowedQualities", JSONArray(config.premiumAllowedQualities.map { it.key }))
                    put("version", nextVersion)
                }
                when (val res = callCloudFunctionOrCheckNotDeployed("updateTierQuotaConfig", payload)) {
                    is CloudCallOutcome.Success -> return@runCatching
                    is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                    CloudCallOutcome.NotDeployed -> Unit
                }
                firestore.collection("app_config").document("listening_tiers").set(
                    mapOf(
                        "guestPreviewSeconds" to config.guestPreviewSeconds,
                        "freeDailySkipLimit" to config.freeDailySkipLimit,
                        "freeDailyAiPlaylistLimit" to config.freeDailyAiPlaylistLimit,
                        "premiumDailyAiPlaylistLimit" to config.premiumDailyAiPlaylistLimit,
                        "freeAllowedQualities" to config.freeAllowedQualities.map { it.key },
                        "premiumAllowedQualities" to config.premiumAllowedQualities.map { it.key },
                        "version" to nextVersion,
                        "updatedBy" to uid,
                        "updatedAt" to Timestamp.now()
                    ),
                    SetOptions.merge()
                ).await()
                Unit
            }
        }

    suspend fun loadAuditLogs(limit: Long = 30L): Result<List<AuditLogEntry>> =
        withContext(Dispatchers.IO) {
            runCatching {
                accessControlManager.requireFresh(AppPermission.VIEW_AUDIT_LOGS)
                val docs = firestore.collection("audit_logs")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(limit)
                    .get()
                    .await()
                    .documents
                docs.map { doc ->
                    @Suppress("UNCHECKED_CAST")
                    val roles = (doc.get("actorRoles") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?: emptyList()
                    AuditLogEntry(
                        id = doc.id,
                        action = doc.getString("action").orEmpty(),
                        actorUid = doc.getString("actorUid").orEmpty(),
                        actorRoles = roles,
                        targetType = doc.getString("targetType").orEmpty(),
                        targetId = doc.getString("targetId")
                            ?: doc.getString("targetUid").orEmpty(),
                        summary = doc.getString("summary").orEmpty(),
                        createdAt = doc.get("createdAt").toEpochMillis()
                    )
                }
            }
        }

    // endregion

    private sealed interface CloudCallOutcome {
        data class Success(val data: JSONObject) : CloudCallOutcome
        data class ServerRejected(val message: String) : CloudCallOutcome
        data object NotDeployed : CloudCallOutcome
    }

    private suspend fun callCloudFunctionOrCheckNotDeployed(
        functionName: String,
        payload: JSONObject
    ): CloudCallOutcome = withContext(Dispatchers.IO) {
        try {
            val projectId = FirebaseApp.getInstance().options.projectId
                ?.takeIf { it.isNotBlank() }
                ?: return@withContext CloudCallOutcome.NotDeployed
            val token = auth.currentUser?.getIdToken(false)?.await()?.token
                ?: return@withContext CloudCallOutcome.ServerRejected("Bạn chưa đăng nhập")
            val url = URL("https://$FUNCTIONS_REGION-$projectId.cloudfunctions.net/$functionName")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 8_000
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Authorization", "Bearer $token")
            }
            try {
                val wrapped = JSONObject().put("data", payload).toString()
                conn.outputStream.use { it.write(wrapped.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                    return@withContext CloudCallOutcome.NotDeployed
                }
                if (code !in 200..299) {
                    val errBody = runCatching {
                        conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    }.getOrDefault("")
                    val message = runCatching {
                        JSONObject(errBody).optJSONObject("error")?.optString("message").orEmpty()
                    }.getOrDefault("").ifBlank { "Máy chủ từ chối thao tác (HTTP $code)" }
                    return@withContext CloudCallOutcome.ServerRejected(message)
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val parsed = JSONObject(body)
                CloudCallOutcome.Success(parsed.optJSONObject("result") ?: parsed)
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            CloudCallOutcome.NotDeployed
        }
    }

    companion object {
        private const val FUNCTIONS_REGION = "us-central1"
    }
}
