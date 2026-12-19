package ntu.ntth.grandsoniq.feature.governance.data

import android.net.Uri
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.auth.AdminRole
import ntu.ntth.grandsoniq.core.auth.AppPermission
import ntu.ntth.grandsoniq.core.auth.PermissionDeniedException
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.auth.TierQuotaConfig
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Album
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.ArtistAnalyticsSummary
import ntu.ntth.grandsoniq.core.model.AuditLogEntry
import ntu.ntth.grandsoniq.core.model.CatalogSubmission
import ntu.ntth.grandsoniq.core.model.FeedbackReport
import ntu.ntth.grandsoniq.core.model.HomeBanner
import ntu.ntth.grandsoniq.core.model.ModerationStatus
import ntu.ntth.grandsoniq.core.model.PaymentOrderRecord
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Publisher
import ntu.ntth.grandsoniq.core.model.PublisherAnalyticsSummary
import ntu.ntth.grandsoniq.core.model.PublisherStatus
import ntu.ntth.grandsoniq.core.model.ReportStatus
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.Subscription
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.network.CloudinaryImageUploader
import ntu.ntth.grandsoniq.core.network.FirestoreSchemaGuard
import ntu.ntth.grandsoniq.core.network.UploadedAudioMedia
import ntu.ntth.grandsoniq.core.network.toAlbumSafe
import ntu.ntth.grandsoniq.core.network.toArtistSafe
import ntu.ntth.grandsoniq.core.network.toAuditLogSafe
import ntu.ntth.grandsoniq.core.network.toFeedbackReportSafe
import ntu.ntth.grandsoniq.core.network.toHomeBannerSafe
import ntu.ntth.grandsoniq.core.network.toPaymentOrderSafe
import ntu.ntth.grandsoniq.core.network.toPlaylistSafe
import ntu.ntth.grandsoniq.core.network.toPublisherSafe
import ntu.ntth.grandsoniq.core.network.toSongSafe
import ntu.ntth.grandsoniq.core.network.toSubscriptionSafe
import ntu.ntth.grandsoniq.core.network.toUserRoleSafe
import ntu.ntth.grandsoniq.core.network.toUserSafe
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Service điều phối các nghiệp vụ Publisher, Editor và Admin theo đúng CSDL 31 bảng trên Firestore:
 * - Publisher: quản lý đơn vị phát hành đại diện (`publishers.representative_uid`) & gửi bài hát/album chờ duyệt (`pending`).
 * - Editor: kiểm duyệt nội dung (`songs`/`albums`), quản lý hồ sơ `artists`, xử lý `feedback_reports`.
 * - Admin: quản lý `users`, cấp/thu hồi `user_roles`, quản lý `publishers`, `artists`, `tier_policies`, `subscriptions` & `payment_orders`.
 */
data class GovernanceCatalogOptions(
    val genres: List<Pair<String, String>> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val albums: List<Album> = emptyList(),
    val songs: List<Song> = emptyList(),
    val playlists: List<Playlist> = emptyList()
)

@Singleton
class AdminGovernanceService @Inject constructor(
    private val accessControlManager: AccessControlManager,
    private val appLocaleManager: AppLocaleManager,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val cloudinaryImageUploader: CloudinaryImageUploader
) {

    suspend fun uploadImageMedia(
        imageUri: Uri,
        folder: String
    ): Result<String> = cloudinaryImageUploader.uploadImage(imageUri = imageUri, folder = folder)

    suspend fun uploadAudioMedia(
        audioUri: Uri,
        folder: String = "grandsoniq/songs"
    ): Result<UploadedAudioMedia> = cloudinaryImageUploader.uploadAudio(audioUri = audioUri, folder = folder)

    suspend fun loadGovernanceCatalogOptions(): Result<GovernanceCatalogOptions> = withContext(Dispatchers.IO) {
        runCatching {
            coroutineScope {
                val genresDeferred = async {
                    runCatching {
                        firestore.collection("genres").limit(40).get().await().documents.mapNotNull { doc ->
                            val id = (doc.getString("id") ?: doc.id).trim().lowercase()
                            val name = doc.getString("name")?.trim().orEmpty().ifBlank { id }
                            id.takeIf { it.isNotBlank() }?.let { it to name }
                        }
                    }.getOrDefault(emptyList())
                }
                val artistsDeferred = async {
                    runCatching {
                        firestore.collection("artists").limit(60).get().await().documents
                            .mapNotNull { it.toArtistSafe() }
                            .sortedBy { it.name.lowercase() }
                    }.getOrDefault(emptyList())
                }
                val albumsDeferred = async {
                    runCatching {
                        firestore.collection("albums").limit(60).get().await().documents
                            .mapNotNull { it.toAlbumSafe() }
                            .sortedBy { it.title.lowercase() }
                    }.getOrDefault(emptyList())
                }
                val songsDeferred = async {
                    runCatching {
                        firestore.collection("songs").limit(80).get().await().documents
                            .mapNotNull { it.toSongSafe() }
                            .sortedBy { it.title.lowercase() }
                    }.getOrDefault(emptyList())
                }
                val playlistsDeferred = async {
                    runCatching {
                        firestore.collection("playlists").limit(40).get().await().documents
                            .mapNotNull { it.toPlaylistSafe() }
                            .sortedBy { it.name.lowercase() }
                    }.getOrDefault(emptyList())
                }

                val loadedGenres = genresDeferred.await().ifEmpty {
                    listOf(
                        "vpop" to "V-Pop",
                        "pop" to "Pop",
                        "ballad" to "Ballad",
                        "rap" to "Rap / Hip-Hop",
                        "rnb" to "R&B",
                        "indie" to "Indie",
                        "edm" to "EDM"
                    )
                }.distinctBy { it.first }

                GovernanceCatalogOptions(
                    genres = loadedGenres,
                    artists = artistsDeferred.await(),
                    albums = albumsDeferred.await(),
                    songs = songsDeferred.await(),
                    playlists = playlistsDeferred.await()
                )
            }
        }
    }

    // region Artist Operations

    suspend fun loadMyArtistOverview(): Result<Pair<List<ArtistAnalyticsSummary>, List<CatalogSubmission>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val user = accessControlManager.requireFresh(AppPermission.VIEW_OWN_ARTIST_ANALYTICS)
                    ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))
                val isAdmin = PermissionChecker.hasAdminRole(user, AdminRole.ADMIN)
                val artistDocs = if (isAdmin && user.managedArtistIds.isEmpty()) {
                    firestore.collection("artists").limit(20).get().await().documents
                        .mapNotNull { it.toArtistSafe() }
                } else {
                    val byOwner = firestore.collection("artists")
                        .whereEqualTo("owner_uid", user.uid)
                        .get()
                        .await()
                        .documents
                        .mapNotNull { it.toArtistSafe() }
                    val extraIds = user.managedArtistIds.filter { id -> byOwner.none { it.id == id } }.take(10)
                    val byManaged = if (extraIds.isNotEmpty()) {
                        firestore.collection("artists")
                            .whereIn("id", extraIds)
                            .get()
                            .await()
                            .documents
                            .mapNotNull { it.toArtistSafe() }
                    } else {
                        emptyList()
                    }
                    (byOwner + byManaged).distinctBy { it.id }
                }
                if (artistDocs.isEmpty()) {
                    return@runCatching emptyList<ArtistAnalyticsSummary>() to emptyList()
                }

                val artistIds = artistDocs.map { it.id }.take(10)
                val songDocs = firestore.collection("songs")
                    .whereIn("artist_id", artistIds)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { it.toSongSafe() }
                val albumDocs = firestore.collection("albums")
                    .whereIn("artist_id", artistIds)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { it.toAlbumSafe() }

                val artistNames = artistDocs.associate { it.id to it.name }
                val summaries = artistDocs.map { art ->
                    val artSongs = songDocs.filter { it.artistId == art.id || art.id in it.artistIds }
                    val artAlbums = albumDocs.filter { it.artistId == art.id }
                    ArtistAnalyticsSummary(
                        artistId = art.id,
                        artistName = art.name,
                        avatarUrl = art.avatarUrl,
                        coverUrl = art.coverUrl,
                        bio = art.bio,
                        isVerified = art.isVerified,
                        totalSongs = artSongs.size,
                        approvedSongs = artSongs.count { it.moderationStatus == ModerationStatus.APPROVED },
                        pendingSongs = artSongs.count { it.moderationStatus == ModerationStatus.PENDING },
                        rejectedSongs = artSongs.count { it.moderationStatus == ModerationStatus.REJECTED },
                        removedSongs = artSongs.count { it.moderationStatus == ModerationStatus.REMOVED },
                        totalAlbums = artAlbums.size,
                        totalSongPlays = artSongs.sumOf { it.playCount },
                        topSongs = artSongs.sortedByDescending { it.playCount }.take(5)
                    )
                }

                val submissions = (songDocs.map { s ->
                    CatalogSubmission(
                        id = s.id,
                        type = "song",
                        title = s.title,
                        publisherId = s.publisherId,
                        publisherName = artistNames[s.artistId].orEmpty(),
                        artistId = s.artistId,
                        artistName = s.artistName.ifBlank { artistNames[s.artistId].orEmpty() },
                        submittedByUid = s.submittedByUid,
                        moderationStatus = s.moderationStatus,
                        reviewedBy = s.reviewedBy,
                        reviewedAt = s.reviewedAt,
                        reviewNote = s.reviewNote,
                        playCount = s.playCount,
                        createdAt = s.createdAt
                    )
                } + albumDocs.map { a ->
                    CatalogSubmission(
                        id = a.id,
                        type = "album",
                        title = a.title,
                        publisherId = a.publisherId,
                        publisherName = artistNames[a.artistId].orEmpty(),
                        artistId = a.artistId,
                        artistName = a.artistName.ifBlank { artistNames[a.artistId].orEmpty() },
                        submittedByUid = a.submittedByUid,
                        moderationStatus = a.moderationStatus,
                        reviewedBy = a.reviewedBy,
                        reviewedAt = a.reviewedAt,
                        reviewNote = a.reviewNote,
                        playCount = 0L,
                        createdAt = a.createdAt
                    )
                }).sortedByDescending { it.createdAt }

                summaries to submissions
            }
        }

    suspend fun updateOwnArtistProfile(
        artistId: String,
        bio: String,
        avatarUrl: String,
        coverUrl: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(artistId.isNotBlank()) { appLocaleManager.getString(R.string.gov_err_artist_id_required) }
            val freshUser = accessControlManager.requireFresh(
                permission = AppPermission.MANAGE_OWN_ARTIST_PROFILE,
                targetArtistId = artistId.trim()
            ) ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))

            val artistSnap = firestore.collection("artists").document(artistId.trim()).get().await()
            val artist = artistSnap.toArtistSafe()
            when (val check = PermissionChecker.checkArtistCanEditProfile(freshUser, artist)) {
                is ntu.ntth.grandsoniq.core.auth.PermissionCheckResult.Denied -> throw PermissionDeniedException(check)
                ntu.ntth.grandsoniq.core.auth.PermissionCheckResult.Allowed -> Unit
            }

            val payload = JSONObject().apply {
                put("artistId", artistId.trim())
                put("bio", bio.trim())
                put("avatarUrl", avatarUrl.trim())
                put("coverUrl", coverUrl.trim())
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("updateOwnArtistProfile", payload)) {
                is CloudCallOutcome.Success -> return@runCatching
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            firestore.collection("artists").document(artistId.trim()).update(
                mapOf(
                    "bio" to bio.trim(),
                    "avatar_url" to avatarUrl.trim().ifBlank { null },
                    "cover_url" to coverUrl.trim().ifBlank { null },
                    "updated_at" to Timestamp.now()
                )
            ).await()
            recordAuditLog(
                actor = freshUser,
                action = "UPDATE_OWN_ARTIST_PROFILE",
                targetType = "artist",
                targetId = artistId.trim(),
                summary = "Cập nhật hồ sơ nghệ sĩ ${artistId.trim()}"
            )
            Unit
        }
    }

    suspend fun submitArtistSong(
        artistId: String,
        title: String,
        genreId: String,
        audioUrl: String,
        coverUrl: String,
        lyrics: String = "",
        albumId: String = "",
        isPremium: Boolean = false,
        durationMs: Long = 210_000L
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(title.isNotBlank()) { appLocaleManager.getString(R.string.gov_err_empty_song_title) }
            val cleanArtistId = artistId.trim()
            require(cleanArtistId.isNotBlank()) { appLocaleManager.getString(R.string.gov_err_artist_id_required) }
            val freshUser = accessControlManager.requireFresh(
                permission = AppPermission.SUBMIT_ARTIST_CONTENT,
                targetArtistId = cleanArtistId
            ) ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))

            when (val check = PermissionChecker.checkArtistCanSubmitOrEditContent(freshUser, cleanArtistId)) {
                is ntu.ntth.grandsoniq.core.auth.PermissionCheckResult.Denied -> throw PermissionDeniedException(check)
                ntu.ntth.grandsoniq.core.auth.PermissionCheckResult.Allowed -> Unit
            }

            val cleanGenreId = genreId.trim().lowercase().ifBlank { "vpop" }
            val cleanDurationMs = durationMs.takeIf { it > 0L } ?: 210_000L
            val payload = JSONObject().apply {
                put("artistId", cleanArtistId)
                put("title", title.trim())
                put("genreId", cleanGenreId)
                put("albumId", albumId.trim())
                put("audioUrl", audioUrl.trim())
                put("coverUrl", coverUrl.trim())
                put("lyrics", lyrics)
                put("isPremium", isPremium)
                put("durationMs", cleanDurationMs)
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("submitArtistSong", payload)) {
                is CloudCallOutcome.Success -> {
                    val id = res.data.optString("songId")
                    if (id.isNotBlank()) return@runCatching id
                }
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            val artistName = firestore.collection("artists").document(cleanArtistId).get().await()
                .toArtistSafe()?.name.orEmpty()
            val docRef = firestore.collection("songs").document()
            val songId = docRef.id
            val now = Timestamp.now()
            firestore.runBatch { batch ->
                batch.set(
                    docRef,
                    hashMapOf(
                        "id" to songId,
                        "title" to title.trim(),
                        "title_lowercase" to title.trim().lowercase(),
                        "artist_id" to cleanArtistId,
                        "artist_ids" to listOf(cleanArtistId),
                        "artist_name" to artistName,
                        "genre_id" to cleanGenreId,
                        "album_id" to albumId.trim().ifBlank { null },
                        "track_number" to 0,
                        "publisher_id" to "",
                        "cover_url" to coverUrl.trim().ifBlank { null },
                        "duration_ms" to cleanDurationMs,
                        "play_count" to 0L,
                        "lyrics" to lyrics,
                        "is_premium" to isPremium,
                        "moderation_status" to ModerationStatus.PENDING.key,
                        "submitted_by_uid" to freshUser.uid,
                        "reviewed_by" to null,
                        "reviewed_at" to null,
                        "review_note" to null,
                        "created_at" to now,
                        "updated_at" to now
                    )
                )
                batch.set(
                    firestore.collection("song_artists").document("${songId}__${cleanArtistId}"),
                    mapOf(
                        "song_id" to songId,
                        "artist_id" to cleanArtistId,
                        "role" to "primary",
                        "position" to 1
                    )
                )
                val cleanAudio = audioUrl.trim()
                if (cleanAudio.isNotBlank()) {
                    batch.set(
                        firestore.collection("song_audio_tiers").document(songId),
                        mapOf(
                            "song_id" to songId,
                            "normal_url" to cleanAudio,
                            "high_url" to cleanAudio,
                            "lossless_url" to null,
                            "updated_at" to now
                        )
                    )
                }
            }.await()
            recordAuditLog(
                actor = freshUser,
                action = "SUBMIT_ARTIST_SONG",
                targetType = "song",
                targetId = songId,
                summary = "Đăng bài hát '${title.trim()}' chờ duyệt",
                details = mapOf("artist_id" to cleanArtistId)
            )
            songId
        }
    }

    suspend fun updateArtistSong(
        songId: String,
        title: String,
        genreId: String,
        audioUrl: String,
        coverUrl: String,
        lyrics: String = "",
        durationMs: Long? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanSongId = songId.trim()
            require(cleanSongId.isNotBlank()) { appLocaleManager.getString(R.string.gov_err_song_id_required) }
            val freshUser = accessControlManager.requireFresh(AppPermission.MANAGE_OWN_ARTIST_CONTENT)
                ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))

            val songSnap = firestore.collection("songs").document(cleanSongId).get().await()
            val song = songSnap.toSongSafe() ?: error(appLocaleManager.getString(R.string.gov_err_submission_not_found))
            when (val check = PermissionChecker.checkArtistCanSubmitOrEditContent(
                user = freshUser,
                artistId = song.artistId,
                submittedByUid = song.submittedByUid,
                isEdit = true
            )) {
                is ntu.ntth.grandsoniq.core.auth.PermissionCheckResult.Denied -> throw PermissionDeniedException(check)
                ntu.ntth.grandsoniq.core.auth.PermissionCheckResult.Allowed -> Unit
            }

            val payload = JSONObject().apply {
                put("songId", cleanSongId)
                if (title.isNotBlank()) put("title", title.trim())
                if (genreId.isNotBlank()) put("genreId", genreId.trim().lowercase())
                put("coverUrl", coverUrl.trim())
                put("lyrics", lyrics)
                if (audioUrl.isNotBlank()) put("audioUrl", audioUrl.trim())
                if (durationMs != null && durationMs > 0L) put("durationMs", durationMs)
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("updateArtistSong", payload)) {
                is CloudCallOutcome.Success -> return@runCatching
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            val updates = mutableMapOf<String, Any?>(
                "cover_url" to coverUrl.trim().ifBlank { null },
                "lyrics" to lyrics,
                "updated_at" to Timestamp.now()
            )
            if (title.isNotBlank()) {
                updates["title"] = title.trim()
                updates["title_lowercase"] = title.trim().lowercase()
            }
            if (genreId.isNotBlank()) {
                updates["genre_id"] = genreId.trim().lowercase()
            }
            if (durationMs != null && durationMs > 0L) {
                updates["duration_ms"] = durationMs
            }
            firestore.collection("songs").document(cleanSongId).update(updates).await()
            if (audioUrl.isNotBlank()) {
                firestore.collection("song_audio_tiers").document(cleanSongId).set(
                    mapOf(
                        "song_id" to cleanSongId,
                        "normal_url" to audioUrl.trim(),
                        "high_url" to audioUrl.trim(),
                        "updated_at" to Timestamp.now()
                    ),
                    SetOptions.merge()
                ).await()
            }
            recordAuditLog(
                actor = freshUser,
                action = "UPDATE_ARTIST_SONG",
                targetType = "song",
                targetId = cleanSongId,
                summary = "Cập nhật bài hát '${title.trim().ifBlank { song.title }}'"
            )
            Unit
        }
    }

    suspend fun submitArtistAlbum(
        artistId: String,
        title: String,
        coverUrl: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(title.isNotBlank()) { appLocaleManager.getString(R.string.gov_err_empty_album_title) }
            val cleanArtistId = artistId.trim()
            require(cleanArtistId.isNotBlank()) { appLocaleManager.getString(R.string.gov_err_artist_id_required) }
            val freshUser = accessControlManager.requireFresh(
                permission = AppPermission.SUBMIT_ARTIST_CONTENT,
                targetArtistId = cleanArtistId
            ) ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))

            when (val check = PermissionChecker.checkArtistCanSubmitOrEditContent(freshUser, cleanArtistId)) {
                is ntu.ntth.grandsoniq.core.auth.PermissionCheckResult.Denied -> throw PermissionDeniedException(check)
                ntu.ntth.grandsoniq.core.auth.PermissionCheckResult.Allowed -> Unit
            }

            val payload = JSONObject().apply {
                put("artistId", cleanArtistId)
                put("title", title.trim())
                put("coverUrl", coverUrl.trim())
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("submitArtistAlbum", payload)) {
                is CloudCallOutcome.Success -> {
                    val id = res.data.optString("albumId")
                    if (id.isNotBlank()) return@runCatching id
                }
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            val artistName = firestore.collection("artists").document(cleanArtistId).get().await()
                .toArtistSafe()?.name.orEmpty()
            val docRef = firestore.collection("albums").document()
            val now = Timestamp.now()
            docRef.set(
                hashMapOf(
                    "id" to docRef.id,
                    "title" to title.trim(),
                    "title_lowercase" to title.trim().lowercase(),
                    "artist_id" to cleanArtistId,
                    "artist_name" to artistName,
                    "publisher_id" to "",
                    "cover_url" to coverUrl.trim().ifBlank { null },
                    "release_date" to now,
                    "moderation_status" to ModerationStatus.PENDING.key,
                    "submitted_by_uid" to freshUser.uid,
                    "reviewed_by" to null,
                    "reviewed_at" to null,
                    "review_note" to null,
                    "created_at" to now,
                    "updated_at" to now
                )
            ).await()
            recordAuditLog(
                actor = freshUser,
                action = "SUBMIT_ARTIST_ALBUM",
                targetType = "album",
                targetId = docRef.id,
                summary = "Đăng album '${title.trim()}' chờ duyệt",
                details = mapOf("artist_id" to cleanArtistId)
            )
            docRef.id
        }
    }

    suspend fun updateArtistAlbum(
        albumId: String,
        title: String,
        coverUrl: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanAlbumId = albumId.trim()
            require(cleanAlbumId.isNotBlank()) { appLocaleManager.getString(R.string.gov_err_album_id_required) }
            val freshUser = accessControlManager.requireFresh(AppPermission.MANAGE_OWN_ARTIST_CONTENT)
                ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))

            val albumSnap = firestore.collection("albums").document(cleanAlbumId).get().await()
            val album = albumSnap.toAlbumSafe() ?: error(appLocaleManager.getString(R.string.gov_err_submission_not_found))
            when (val check = PermissionChecker.checkArtistCanSubmitOrEditContent(
                user = freshUser,
                artistId = album.artistId,
                submittedByUid = album.submittedByUid,
                isEdit = true
            )) {
                is ntu.ntth.grandsoniq.core.auth.PermissionCheckResult.Denied -> throw PermissionDeniedException(check)
                ntu.ntth.grandsoniq.core.auth.PermissionCheckResult.Allowed -> Unit
            }

            val payload = JSONObject().apply {
                put("albumId", cleanAlbumId)
                if (title.isNotBlank()) put("title", title.trim())
                put("coverUrl", coverUrl.trim())
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("updateArtistAlbum", payload)) {
                is CloudCallOutcome.Success -> return@runCatching
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            val updates = mutableMapOf<String, Any?>(
                "cover_url" to coverUrl.trim().ifBlank { null },
                "updated_at" to Timestamp.now()
            )
            if (title.isNotBlank()) {
                updates["title"] = title.trim()
                updates["title_lowercase"] = title.trim().lowercase()
            }
            firestore.collection("albums").document(cleanAlbumId).update(updates).await()
            recordAuditLog(
                actor = freshUser,
                action = "UPDATE_ARTIST_ALBUM",
                targetType = "album",
                targetId = cleanAlbumId,
                summary = "Cập nhật album '${title.trim().ifBlank { album.title }}'"
            )
            Unit
        }
    }

    // endregion

    // region Publisher Operations

    suspend fun loadMyPublishers(): Result<List<Publisher>> = withContext(Dispatchers.IO) {
        runCatching {
            val user = accessControlManager.requireFresh(AppPermission.VIEW_OWN_PUBLISHER_ANALYTICS)
            val uid = user?.uid ?: auth.currentUser?.uid ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))
            val isAdmin = PermissionChecker.hasAdminRole(user, AdminRole.ADMIN)
            val snap = if (isAdmin) {
                firestore.collection("publishers").limit(30).get().await()
            } else {
                firestore.collection("publishers")
                    .whereEqualTo("representative_uid", uid)
                    .get()
                    .await()
            }
            snap.documents.mapNotNull { it.toPublisherSafe() }
        }
    }

    suspend fun updatePublisherProfile(
        publisherId: String,
        name: String,
        logoUrl: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(publisherId.isNotBlank()) { appLocaleManager.getString(R.string.gov_err_missing_pub_id) }
            require(name.isNotBlank()) { appLocaleManager.getString(R.string.gov_err_empty_pub_name) }
            accessControlManager.requireFresh(
                permission = AppPermission.MANAGE_OWN_PUBLISHER_PROFILE,
                targetPublisherId = publisherId
            )

            val payload = JSONObject().apply {
                put("publisherId", publisherId)
                put("name", name.trim())
                if (!logoUrl.isNullOrBlank()) put("logoUrl", logoUrl.trim())
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("updatePublisherProfile", payload)) {
                is CloudCallOutcome.Success -> return@runCatching
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            val updates = mutableMapOf<String, Any?>("name" to name.trim())
            if (logoUrl != null) {
                updates["logo_url"] = logoUrl.trim().ifBlank { null }
            }
            firestore.collection("publishers").document(publisherId).update(updates).await()
            Unit
        }
    }

    suspend fun submitSongForReview(
        publisherId: String,
        artistId: String,
        title: String,
        genreId: String,
        audioUrl: String,
        coverUrl: String,
        isPremium: Boolean = false,
        durationMs: Long = 210_000L
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(title.isNotBlank()) { appLocaleManager.getString(R.string.gov_err_empty_song_title) }
            require(publisherId.isNotBlank()) { appLocaleManager.getString(R.string.gov_err_select_pub) }

            val freshUser = accessControlManager.requireFresh(
                permission = AppPermission.SUBMIT_PUBLISHER_CONTENT,
                targetPublisherId = publisherId
            ) ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))
            val publisher = firestore.collection("publishers")
                .document(publisherId)
                .get()
                .await()
                .toPublisherSafe()
            when (val submitCheck = PermissionChecker.checkPublisherCanSubmitContent(freshUser, publisher)) {
                is ntu.ntth.grandsoniq.core.auth.PermissionCheckResult.Denied ->
                    throw PermissionDeniedException(submitCheck)
                ntu.ntth.grandsoniq.core.auth.PermissionCheckResult.Allowed -> Unit
            }

            val uid = freshUser.uid
            val cleanGenreId = genreId.trim().lowercase().ifBlank { "vpop" }
            val cleanArtistId = artistId.trim()
            val cleanDurationMs = durationMs.takeIf { it > 0L } ?: 210_000L

            val payload = JSONObject().apply {
                put("publisherId", publisherId)
                put("artistId", cleanArtistId)
                put("title", title.trim())
                put("genreId", cleanGenreId)
                put("audioUrl", audioUrl.trim())
                put("coverUrl", coverUrl.trim())
                put("isPremium", isPremium)
                put("durationMs", cleanDurationMs)
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("submitPublisherSong", payload)) {
                is CloudCallOutcome.Success -> {
                    val id = res.data.optString("songId")
                    if (id.isNotBlank()) return@runCatching id
                }
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            val docRef = firestore.collection("songs").document()
            val songId = docRef.id
            val now = Timestamp.now()

            firestore.runBatch { batch ->
                batch.set(
                    docRef,
                    hashMapOf(
                        "id" to songId,
                        "title" to title.trim(),
                        "genre_id" to cleanGenreId,
                        "album_id" to null,
                        "track_number" to 0,
                        "publisher_id" to publisherId,
                        "cover_url" to coverUrl.trim().ifBlank { null },
                        "duration_ms" to cleanDurationMs,
                        "play_count" to 0L,
                        "lyrics" to "",
                        "is_premium" to isPremium,
                        "moderation_status" to ModerationStatus.PENDING.key,
                        "submitted_by_uid" to uid,
                        "reviewed_by" to null,
                        "reviewed_at" to null,
                        "review_note" to null,
                        "created_at" to now
                    )
                )
                if (cleanArtistId.isNotBlank()) {
                    batch.set(
                        firestore.collection("song_artists").document("${songId}__${cleanArtistId}"),
                        mapOf(
                            "song_id" to songId,
                            "artist_id" to cleanArtistId,
                            "role" to "main",
                            "position" to 1
                        )
                    )
                }
                val cleanAudio = audioUrl.trim()
                if (cleanAudio.isNotBlank()) {
                    batch.set(
                        firestore.collection("song_audio_tiers").document(songId),
                        mapOf(
                            "song_id" to songId,
                            "normal_url" to cleanAudio,
                            "high_url" to cleanAudio,
                            "lossless_url" to null,
                            "updated_at" to now
                        )
                    )
                }
            }.await()
            songId
        }
    }

    suspend fun submitAlbumForReview(
        publisherId: String,
        artistId: String,
        title: String,
        coverUrl: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(title.isNotBlank()) { appLocaleManager.getString(R.string.gov_err_empty_album_title) }
            require(publisherId.isNotBlank()) { appLocaleManager.getString(R.string.gov_err_select_pub) }

            val freshUser = accessControlManager.requireFresh(
                permission = AppPermission.SUBMIT_PUBLISHER_CONTENT,
                targetPublisherId = publisherId
            ) ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))
            val publisher = firestore.collection("publishers")
                .document(publisherId)
                .get()
                .await()
                .toPublisherSafe()
            when (val submitCheck = PermissionChecker.checkPublisherCanSubmitContent(freshUser, publisher)) {
                is ntu.ntth.grandsoniq.core.auth.PermissionCheckResult.Denied ->
                    throw PermissionDeniedException(submitCheck)
                ntu.ntth.grandsoniq.core.auth.PermissionCheckResult.Allowed -> Unit
            }

            val cleanArtistId = artistId.trim()
            val payload = JSONObject().apply {
                put("publisherId", publisherId)
                put("artistId", cleanArtistId)
                put("title", title.trim())
                put("coverUrl", coverUrl.trim())
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("submitPublisherAlbum", payload)) {
                is CloudCallOutcome.Success -> {
                    val id = res.data.optString("albumId")
                    if (id.isNotBlank()) return@runCatching id
                }
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            val docRef = firestore.collection("albums").document()
            val now = Timestamp.now()
            docRef.set(
                hashMapOf(
                    "id" to docRef.id,
                    "title" to title.trim(),
                    "artist_id" to cleanArtistId.ifBlank { null },
                    "publisher_id" to publisherId,
                    "cover_url" to coverUrl.trim().ifBlank { null },
                    "release_date" to now,
                    "moderation_status" to ModerationStatus.PENDING.key,
                    "submitted_by_uid" to freshUser.uid,
                    "reviewed_by" to null,
                    "reviewed_at" to null,
                    "review_note" to null,
                    "created_at" to now
                )
            ).await()
            docRef.id
        }
    }

    suspend fun loadMyPublisherOverview(): Result<Pair<List<PublisherAnalyticsSummary>, List<CatalogSubmission>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val user = accessControlManager.requireFresh(AppPermission.VIEW_OWN_PUBLISHER_ANALYTICS)
                    ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))
                val publishers = if (user.representedPublishers.isNotEmpty()) {
                    user.representedPublishers
                } else {
                    loadMyPublishers().getOrThrow()
                }
                if (publishers.isEmpty()) {
                    return@runCatching emptyList<PublisherAnalyticsSummary>() to emptyList()
                }

                val pubIds = publishers.map { it.id }.take(10)
                val songDocs = firestore.collection("songs")
                    .whereIn("publisher_id", pubIds)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { it.toSongSafe() }
                val albumDocs = firestore.collection("albums")
                    .whereIn("publisher_id", pubIds)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { it.toAlbumSafe() }

                val pubNames = publishers.associate { it.id to it.name }
                val summaries = publishers.map { pub ->
                    val pubSongs = songDocs.filter { it.publisherId == pub.id }
                    val pubAlbums = albumDocs.filter { it.publisherId == pub.id }
                    PublisherAnalyticsSummary(
                        publisherId = pub.id,
                        publisherName = pub.name,
                        status = pub.status,
                        isVerified = pub.isVerified,
                        totalSongs = pubSongs.size,
                        approvedSongs = pubSongs.count { it.moderationStatus == ModerationStatus.APPROVED },
                        pendingSongs = pubSongs.count { it.moderationStatus == ModerationStatus.PENDING },
                        rejectedSongs = pubSongs.count { it.moderationStatus == ModerationStatus.REJECTED },
                        totalAlbums = pubAlbums.size,
                        totalSongPlays = pubSongs.sumOf { it.playCount },
                        topSongs = pubSongs.sortedByDescending { it.playCount }.take(5)
                    )
                }

                val submissions = (songDocs.map { s ->
                    CatalogSubmission(
                        id = s.id,
                        type = "song",
                        title = s.title,
                        publisherId = s.publisherId,
                        publisherName = pubNames[s.publisherId].orEmpty(),
                        artistId = s.artistId,
                        artistName = s.artistName,
                        submittedByUid = s.submittedByUid,
                        moderationStatus = s.moderationStatus,
                        reviewedBy = s.reviewedBy,
                        reviewedAt = s.reviewedAt,
                        reviewNote = s.reviewNote,
                        playCount = s.playCount,
                        createdAt = s.createdAt
                    )
                } + albumDocs.map { a ->
                    CatalogSubmission(
                        id = a.id,
                        type = "album",
                        title = a.title,
                        publisherId = a.publisherId,
                        publisherName = pubNames[a.publisherId].orEmpty(),
                        artistId = a.artistId,
                        artistName = a.artistName,
                        submittedByUid = a.submittedByUid,
                        moderationStatus = a.moderationStatus,
                        reviewedBy = a.reviewedBy,
                        reviewedAt = a.reviewedAt,
                        reviewNote = a.reviewNote,
                        playCount = 0L,
                        createdAt = a.createdAt
                    )
                }).sortedByDescending { it.createdAt }

                summaries to submissions
            }
        }

    // endregion

    // region Editor & Moderation Operations

    suspend fun loadModerationQueue(): Result<List<CatalogSubmission>> = withContext(Dispatchers.IO) {
        runCatching {
            accessControlManager.requireFresh(AppPermission.REVIEW_SUBMISSIONS)
            val publishers = firestore.collection("publishers")
                .limit(100)
                .get()
                .await()
                .documents
                .mapNotNull { it.toPublisherSafe() }
                .associateBy { it.id }

            val pendingValues = listOf("pending", "pending_review", "rejected")
            val pendingSongs = firestore.collection("songs")
                .whereIn("moderation_status", pendingValues)
                .limit(40)
                .get()
                .await()
                .documents
                .mapNotNull { it.toSongSafe() }
                .map { s ->
                    CatalogSubmission(
                        id = s.id,
                        type = "song",
                        title = s.title,
                        publisherId = s.publisherId,
                        publisherName = publishers[s.publisherId]?.name ?: s.publisherId,
                        artistId = s.artistId,
                        artistName = s.artistName,
                        submittedByUid = s.submittedByUid,
                        moderationStatus = s.moderationStatus,
                        reviewedBy = s.reviewedBy,
                        reviewedAt = s.reviewedAt,
                        reviewNote = s.reviewNote,
                        playCount = s.playCount,
                        createdAt = s.createdAt
                    )
                }

            val pendingAlbums = firestore.collection("albums")
                .whereIn("moderation_status", pendingValues)
                .limit(20)
                .get()
                .await()
                .documents
                .mapNotNull { it.toAlbumSafe() }
                .map { a ->
                    CatalogSubmission(
                        id = a.id,
                        type = "album",
                        title = a.title,
                        publisherId = a.publisherId,
                        publisherName = publishers[a.publisherId]?.name ?: a.publisherId,
                        artistId = a.artistId,
                        artistName = a.artistName,
                        submittedByUid = a.submittedByUid,
                        moderationStatus = a.moderationStatus,
                        reviewedBy = a.reviewedBy,
                        reviewedAt = a.reviewedAt,
                        reviewNote = a.reviewNote,
                        createdAt = a.createdAt
                    )
                }

            (pendingSongs + pendingAlbums).sortedWith(
                compareBy<CatalogSubmission> {
                    if (it.moderationStatus == ModerationStatus.PENDING) 0 else 1
                }.thenByDescending { it.createdAt }
            )
        }
    }

    suspend fun reviewSubmission(
        type: String,
        targetId: String,
        decision: ModerationStatus,
        reviewNote: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val reviewer = accessControlManager.requireFresh(AppPermission.REVIEW_SUBMISSIONS)
                ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))
            val collection = if (type == "album") "albums" else "songs"
            val docSnap = firestore.collection(collection).document(targetId).get().await()
            if (!docSnap.exists()) error(appLocaleManager.getString(R.string.gov_err_submission_not_found))

            val submittedByUid = docSnap.getString("submitted_by_uid")
                ?: docSnap.getString("submittedByUid").orEmpty()
            val publisherId = docSnap.getString("publisher_id")
                ?: docSnap.getString("publisherId").orEmpty()

            val artistId = docSnap.getString("artist_id")
                ?: docSnap.getString("artistId").orEmpty()

            when (val check = PermissionChecker.checkCanReviewSubmission(
                reviewer = reviewer,
                submittedByUid = submittedByUid,
                targetPublisherId = publisherId,
                nextStatus = decision,
                reviewNote = reviewNote,
                targetArtistId = artistId
            )) {
                is ntu.ntth.grandsoniq.core.auth.PermissionCheckResult.Denied ->
                    throw PermissionDeniedException(check)
                ntu.ntth.grandsoniq.core.auth.PermissionCheckResult.Allowed -> Unit
            }

            val payload = JSONObject().apply {
                put("targetType", type)
                put("targetId", targetId)
                put("moderationStatus", decision.key)
                put("reviewNote", reviewNote.trim())
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("reviewCatalogSubmission", payload)) {
                is CloudCallOutcome.Success -> return@runCatching
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            val reviewUpdates = FirestoreSchemaGuard.assertSnakeCasePayload(
                mapOf(
                    "moderation_status" to decision.key,
                    "reviewed_by" to reviewer.uid,
                    "reviewed_at" to Timestamp.now(),
                    "review_note" to reviewNote.trim().ifBlank { null }
                ),
                "$collection/$targetId"
            )
            firestore.collection(collection).document(targetId).update(reviewUpdates).await()
            recordAuditLog(
                actor = reviewer,
                action = if (decision == ModerationStatus.REMOVED) "REMOVE_VIOLATING_CONTENT" else "REVIEW_SUBMISSION",
                targetType = type,
                targetId = targetId,
                summary = "Kiểm duyệt $type $targetId -> ${decision.key}",
                details = mapOf("moderation_status" to decision.key, "review_note" to reviewNote.trim())
            )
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
                ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))
            val cleanId = targetId.trim()
            val cleanReason = reason.trim()
            require(cleanId.isNotBlank() && cleanReason.isNotBlank()) {
                appLocaleManager.getString(R.string.denial_msg_review_reject_note)
            }
            val collection = when (targetType.trim().lowercase()) {
                "song" -> "songs"
                "album" -> "albums"
                "playlist" -> "playlists"
                "comment" -> "comments"
                else -> error(appLocaleManager.getString(R.string.gov_err_submission_not_found))
            }

            val payload = JSONObject().apply {
                put("targetType", targetType.trim().lowercase())
                put("targetId", cleanId)
                put("reason", cleanReason)
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("removeViolatingContent", payload)) {
                is CloudCallOutcome.Success -> return@runCatching
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            val updates = mutableMapOf<String, Any?>(
                "moderation_status" to ModerationStatus.REMOVED.key,
                "review_note" to cleanReason,
                "reviewed_by" to actor.uid,
                "reviewed_at" to Timestamp.now()
            )
            if (collection == "playlists") {
                updates["is_public"] = false
            }
            firestore.collection(collection).document(cleanId).update(updates).await()
            recordAuditLog(
                actor = actor,
                action = "REMOVE_VIOLATING_CONTENT",
                targetType = targetType.trim().lowercase(),
                targetId = cleanId,
                summary = "Gỡ nội dung vi phạm ($targetType:$cleanId)",
                details = mapOf("reason" to cleanReason)
            )
            Unit
        }
    }

    suspend fun loadArtists(): Result<List<Artist>> = withContext(Dispatchers.IO) {
        runCatching {
            accessControlManager.requireFresh(AppPermission.EDIT_ARTIST_PROFILES)
            firestore.collection("artists")
                .limit(50)
                .get()
                .await()
                .documents
                .mapNotNull { it.toArtistSafe() }
                .sortedBy { it.name.lowercase() }
        }
    }

    suspend fun upsertArtist(
        artistId: String?,
        name: String,
        bio: String,
        avatarUrl: String,
        coverUrl: String,
        isVerified: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(name.isNotBlank()) { appLocaleManager.getString(R.string.gov_err_empty_artist_name) }
            val actor = accessControlManager.requireFresh(AppPermission.EDIT_ARTIST_PROFILES)
                ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))

            val payload = JSONObject().apply {
                put("artistId", artistId.orEmpty().trim())
                put("name", name.trim())
                put("bio", bio.trim())
                put("avatarUrl", avatarUrl.trim())
                put("coverUrl", coverUrl.trim())
                put("isVerified", isVerified)
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("upsertArtistProfile", payload)) {
                is CloudCallOutcome.Success -> {
                    val id = res.data.optString("artistId")
                    if (id.isNotBlank()) return@runCatching id
                }
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            val docRef = if (artistId.isNullOrBlank()) {
                firestore.collection("artists").document()
            } else {
                firestore.collection("artists").document(artistId.trim())
            }
            val now = Timestamp.now()
            docRef.set(
                mapOf(
                    "id" to docRef.id,
                    "name" to name.trim(),
                    "name_lowercase" to name.trim().lowercase(),
                    "bio" to bio.trim(),
                    "avatar_url" to avatarUrl.trim().ifBlank { null },
                    "cover_url" to coverUrl.trim().ifBlank { null },
                    "is_verified" to isVerified,
                    "updated_at" to now
                ),
                SetOptions.merge()
            ).await()
            recordAuditLog(
                actor = actor,
                action = "UPSERT_ARTIST_PROFILE",
                targetType = "artist",
                targetId = docRef.id,
                summary = "Lưu hồ sơ nghệ sĩ '${name.trim()}'"
            )
            docRef.id
        }
    }

    suspend fun loadEditorialPlaylists(): Result<List<Playlist>> = withContext(Dispatchers.IO) {
        runCatching {
            accessControlManager.requireFresh(AppPermission.MANAGE_EDITORIAL_PLAYLISTS)
            firestore.collection("playlists")
                .whereEqualTo("category", "editorial")
                .limit(30)
                .get()
                .await()
                .documents
                .mapNotNull { it.toPlaylistSafe() }
                .sortedByDescending { it.updatedAt }
        }
    }

    suspend fun upsertEditorialPlaylist(
        playlistId: String?,
        name: String,
        description: String,
        coverUrl: String,
        isPublic: Boolean,
        songIds: List<String>
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = name.trim()
            require(cleanName.isNotBlank()) { appLocaleManager.getString(R.string.gov_err_playlist_name_required) }
            val actor = accessControlManager.requireFresh(AppPermission.MANAGE_EDITORIAL_PLAYLISTS)
                ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))

            val cleanSongIds = songIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            val cleanId = playlistId?.trim().orEmpty()
            val payload = JSONObject().apply {
                put("playlistId", cleanId)
                put("name", cleanName)
                put("description", description.trim())
                put("coverUrl", coverUrl.trim())
                put("isPublic", isPublic)
                put("songIds", JSONArray(cleanSongIds))
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("upsertEditorialPlaylist", payload)) {
                is CloudCallOutcome.Success -> {
                    val id = res.data.optString("playlistId")
                    if (id.isNotBlank()) return@runCatching id
                }
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            val docRef = if (cleanId.isBlank()) {
                firestore.collection("playlists").document()
            } else {
                firestore.collection("playlists").document(cleanId)
            }
            val now = Timestamp.now()
            val data = mutableMapOf<String, Any?>(
                "id" to docRef.id,
                "name" to cleanName,
                "description" to description.trim().ifBlank { null },
                "cover_url" to coverUrl.trim().ifBlank { null },
                "category" to "editorial",
                "is_public" to isPublic,
                "is_collaborative" to false,
                "last_edited_by" to actor.uid,
                "updated_at" to now
            )
            if (cleanId.isBlank()) {
                data["owner_id"] = actor.uid
                data["created_at"] = now
            }
            val oldLinks = if (cleanId.isNotBlank()) {
                firestore.collection("playlist_songs").whereEqualTo("playlist_id", cleanId).get().await().documents
            } else {
                emptyList()
            }
            firestore.runBatch { batch ->
                batch.set(docRef, data, SetOptions.merge())
                oldLinks.forEach { link ->
                    if (link.getString("song_id") !in cleanSongIds) {
                        batch.delete(link.reference)
                    }
                }
                cleanSongIds.forEachIndexed { idx, sid ->
                    batch.set(
                        firestore.collection("playlist_songs").document("${docRef.id}__${sid}"),
                        mapOf(
                            "playlist_id" to docRef.id,
                            "song_id" to sid,
                            "position" to idx + 1,
                            "added_by" to actor.uid,
                            "added_at" to now
                        ),
                        SetOptions.merge()
                    )
                }
            }.await()
            recordAuditLog(
                actor = actor,
                action = "UPSERT_EDITORIAL_PLAYLIST",
                targetType = "playlist",
                targetId = docRef.id,
                summary = "Lưu playlist biên tập '$cleanName' (${cleanSongIds.size} bài)"
            )
            docRef.id
        }
    }

    suspend fun deleteEditorialPlaylist(playlistId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = playlistId.trim()
            val actor = accessControlManager.requireFresh(AppPermission.MANAGE_EDITORIAL_PLAYLISTS)
                ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))

            val payload = JSONObject().put("playlistId", cleanId)
            when (val res = callCloudFunctionOrCheckNotDeployed("deleteEditorialPlaylist", payload)) {
                is CloudCallOutcome.Success -> return@runCatching
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            firestore.collection("playlists").document(cleanId).delete().await()
            val links = firestore.collection("playlist_songs").whereEqualTo("playlist_id", cleanId).get().await().documents
            if (links.isNotEmpty()) {
                firestore.runBatch { batch -> links.forEach { batch.delete(it.reference) } }.await()
            }
            recordAuditLog(
                actor = actor,
                action = "DELETE_EDITORIAL_PLAYLIST",
                targetType = "playlist",
                targetId = cleanId,
                summary = "Xóa playlist biên tập $cleanId"
            )
            Unit
        }
    }

    suspend fun loadHomeBanners(): Result<List<HomeBanner>> = withContext(Dispatchers.IO) {
        runCatching {
            accessControlManager.requireFresh(AppPermission.MANAGE_HOME_BANNERS)
            firestore.collection("home_banners")
                .limit(30)
                .get()
                .await()
                .documents
                .mapNotNull { it.toHomeBannerSafe() }
                .sortedByDescending { it.priority }
        }
    }

    suspend fun upsertHomeBanner(
        bannerId: String?,
        title: String,
        subtitle: String,
        imageUrl: String,
        targetType: String,
        targetId: String,
        priority: Int,
        isActive: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = title.trim()
            require(cleanTitle.isNotBlank()) { appLocaleManager.getString(R.string.gov_err_banner_title_required) }
            val actor = accessControlManager.requireFresh(AppPermission.MANAGE_HOME_BANNERS)
                ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))

            val cleanId = bannerId?.trim().orEmpty()
            val payload = JSONObject().apply {
                put("bannerId", cleanId)
                put("title", cleanTitle)
                put("subtitle", subtitle.trim())
                put("imageUrl", imageUrl.trim())
                put("targetType", targetType.trim().lowercase().ifBlank { "playlist" })
                put("targetId", targetId.trim())
                put("priority", priority)
                put("isActive", isActive)
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("upsertHomeBanner", payload)) {
                is CloudCallOutcome.Success -> {
                    val id = res.data.optString("bannerId")
                    if (id.isNotBlank()) return@runCatching id
                }
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            val docRef = if (cleanId.isBlank()) {
                firestore.collection("home_banners").document()
            } else {
                firestore.collection("home_banners").document(cleanId)
            }
            docRef.set(
                mapOf(
                    "id" to docRef.id,
                    "title" to cleanTitle,
                    "subtitle" to subtitle.trim(),
                    "image_url" to imageUrl.trim(),
                    "target_type" to targetType.trim().lowercase().ifBlank { "playlist" },
                    "target_id" to targetId.trim(),
                    "priority" to priority,
                    "is_active" to isActive,
                    "updated_by" to actor.uid,
                    "updated_at" to Timestamp.now()
                ),
                SetOptions.merge()
            ).await()
            recordAuditLog(
                actor = actor,
                action = "UPSERT_HOME_BANNER",
                targetType = "home_banner",
                targetId = docRef.id,
                summary = "Lưu banner trang chủ '$cleanTitle'"
            )
            docRef.id
        }
    }

    suspend fun deleteHomeBanner(bannerId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = bannerId.trim()
            val actor = accessControlManager.requireFresh(AppPermission.MANAGE_HOME_BANNERS)
                ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))

            val payload = JSONObject().put("bannerId", cleanId)
            when (val res = callCloudFunctionOrCheckNotDeployed("deleteHomeBanner", payload)) {
                is CloudCallOutcome.Success -> return@runCatching
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            firestore.collection("home_banners").document(cleanId).delete().await()
            recordAuditLog(
                actor = actor,
                action = "DELETE_HOME_BANNER",
                targetType = "home_banner",
                targetId = cleanId,
                summary = "Xóa banner trang chủ $cleanId"
            )
            Unit
        }
    }

    suspend fun submitFeedbackReport(
        category: String,
        targetType: String,
        targetId: String,
        title: String,
        content: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val user = accessControlManager.requireFresh(AppPermission.SUBMIT_FEEDBACK_REPORT)
                ?: error(appLocaleManager.getString(R.string.gov_err_login_to_report))
            require(content.isNotBlank()) { appLocaleManager.getString(R.string.gov_err_empty_report) }
            val docRef = firestore.collection("feedback_reports").document()
            val now = Timestamp.now()
            docRef.set(
                mapOf(
                    "id" to docRef.id,
                    "user_id" to user.uid,
                    "category" to category.ifBlank { "feedback" },
                    "target_type" to targetType.ifBlank { "app" },
                    "target_id" to targetId.trim(),
                    "title" to title.trim(),
                    "content" to content.trim(),
                    "status" to ReportStatus.OPEN.key,
                    "resolution_note" to null,
                    "handled_by" to null,
                    "created_at" to now,
                    "updated_at" to now
                )
            ).await()
            docRef.id
        }
    }

    suspend fun loadFeedbackReports(): Result<List<FeedbackReport>> = withContext(Dispatchers.IO) {
        runCatching {
            accessControlManager.requireFresh(AppPermission.HANDLE_FEEDBACK_REPORTS)
            firestore.collection("feedback_reports")
                .orderBy("created_at", Query.Direction.DESCENDING)
                .limit(30)
                .get()
                .await()
                .documents
                .mapNotNull { it.toFeedbackReportSafe() }
        }
    }

    suspend fun handleFeedbackReport(
        reportId: String,
        status: ReportStatus,
        resolutionNote: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val actor = accessControlManager.requireFresh(AppPermission.HANDLE_FEEDBACK_REPORTS)
                ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))

            val payload = JSONObject().apply {
                put("reportId", reportId)
                put("status", status.key)
                put("resolutionNote", resolutionNote.trim())
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("handleFeedbackReport", payload)) {
                is CloudCallOutcome.Success -> return@runCatching
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            val reportUpdates = FirestoreSchemaGuard.assertSnakeCasePayload(
                mapOf(
                    "status" to status.key,
                    "resolution_note" to resolutionNote.trim().ifBlank { null },
                    "handled_by" to actor.uid,
                    "updated_at" to Timestamp.now()
                ),
                "feedback_reports/$reportId"
            )
            firestore.collection("feedback_reports").document(reportId).update(reportUpdates).await()
            recordAuditLog(
                actor = actor,
                action = "HANDLE_FEEDBACK_REPORT",
                targetType = "feedback_report",
                targetId = reportId,
                summary = "Xử lý báo cáo $reportId -> ${status.key}",
                details = mapOf("status" to status.key, "resolution_note" to resolutionNote.trim())
            )
            Unit
        }
    }

    // endregion

    // region Admin Operations

    suspend fun loadManagedUsers(): Result<List<User>> = withContext(Dispatchers.IO) {
        runCatching {
            accessControlManager.requireFresh(AppPermission.MANAGE_USERS_AND_ROLES)
            coroutineScope {
                val usersDeferred = async { firestore.collection("users").limit(60).get().await() }
                val rolesDeferred = async { firestore.collection("user_roles").limit(120).get().await() }
                val pubsDeferred = async { firestore.collection("publishers").limit(100).get().await() }

                val users = usersDeferred.await().documents.mapNotNull { it.toUserSafe() }
                val rolesByUid = rolesDeferred.await().documents
                    .mapNotNull { it.toUserRoleSafe() }
                    .groupBy { it.userId }
                val pubsByRepUid = pubsDeferred.await().documents
                    .mapNotNull { it.toPublisherSafe() }
                    .groupBy { it.representativeUid }

                users.map { u ->
                    val hydratedRoles = rolesByUid[u.uid]?.map { it.roleCode }?.distinct() ?: u.adminRoles
                    val hydratedPubs = pubsByRepUid[u.uid].orEmpty()
                    u.copy(
                        adminRoles = hydratedRoles,
                        representedPublishers = hydratedPubs
                    )
                }
            }
        }
    }

    suspend fun setAccountLocked(
        targetUid: String,
        locked: Boolean,
        reason: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val actor = accessControlManager.requireFresh(AppPermission.LOCK_UNLOCK_ACCOUNTS)
                ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))
            require(targetUid != actor.uid) { appLocaleManager.getString(R.string.gov_err_cannot_lock_self) }
            val nextStatus = if (locked) "locked" else "active"
            val payload = JSONObject().apply {
                put("targetUid", targetUid)
                put("accountStatus", nextStatus)
                put("lockReason", reason.trim())
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("setAccountRoleAndTier", payload)) {
                is CloudCallOutcome.Success -> return@runCatching
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }
            val lockUpdates = FirestoreSchemaGuard.assertSnakeCasePayload(
                mapOf(
                    "account_status" to nextStatus,
                    "lock_reason" to if (locked) reason.trim() else null,
                    "locked_at" to if (locked) Timestamp.now() else null
                ),
                "users/$targetUid"
            )
            firestore.collection("users").document(targetUid).update(lockUpdates).await()
            recordAuditLog(
                actor = actor,
                action = if (locked) "LOCK_ACCOUNT" else "UNLOCK_ACCOUNT",
                targetType = "user",
                targetId = targetUid,
                summary = "${if (locked) "Khóa" else "Mở khóa"} tài khoản $targetUid",
                details = mapOf("account_status" to nextStatus, "lock_reason" to reason.trim())
            )
            Unit
        }
    }

    suspend fun updateUserRoles(
        targetUid: String,
        roles: Set<AdminRole>,
        managedArtistIds: List<String>? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val actor = accessControlManager.requireFresh(AppPermission.ASSIGN_REVOKE_ROLES)
                ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))
            require(targetUid.isNotBlank()) { appLocaleManager.getString(R.string.gov_err_missing_uid) }
            val roleKeys = roles.map { it.key }.sorted()
            val cleanArtistIds = managedArtistIds?.map { it.trim() }?.filter { it.isNotBlank() }?.distinct()

            val payload = JSONObject().apply {
                put("targetUid", targetUid)
                put("roles", JSONArray(roleKeys))
                if (cleanArtistIds != null) {
                    put("managedArtistIds", JSONArray(cleanArtistIds))
                }
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("setAccountRoleAndTier", payload)) {
                is CloudCallOutcome.Success -> return@runCatching
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            val existing = firestore.collection("user_roles")
                .whereEqualTo("user_id", targetUid)
                .get()
                .await()
            val now = Timestamp.now()

            firestore.runBatch { batch ->
                existing.documents.forEach { doc ->
                    val role = doc.toUserRoleSafe()?.roleCode
                    if (role == null || role !in roles) {
                        batch.delete(doc.reference)
                    }
                }
                roles.forEach { role ->
                    val docRef = firestore.collection("user_roles").document("${targetUid}__${role.key}")
                    batch.set(
                        docRef,
                        mapOf(
                            "user_id" to targetUid,
                            "role_code" to role.key,
                            "granted_by" to actor.uid,
                            "granted_at" to now
                        ),
                        SetOptions.merge()
                    )
                }
                val userUpdates = mutableMapOf<String, Any>("admin_roles" to roleKeys)
                if (cleanArtistIds != null) {
                    userUpdates["managed_artist_ids"] = cleanArtistIds
                }
                FirestoreSchemaGuard.assertSnakeCasePayload(userUpdates, "users/$targetUid")
                batch.update(firestore.collection("users").document(targetUid), userUpdates)
                cleanArtistIds?.forEach { aid ->
                    batch.set(
                        firestore.collection("artists").document(aid),
                        mapOf("owner_uid" to targetUid),
                        SetOptions.merge()
                    )
                }
            }.await()
            recordAuditLog(
                actor = actor,
                action = "ASSIGN_REVOKE_ROLES",
                targetType = "user",
                targetId = targetUid,
                summary = "Cập nhật vai trò [${roleKeys.joinToString(",")}] cho $targetUid",
                details = buildMap {
                    put("roles", roleKeys.joinToString(","))
                    if (cleanArtistIds != null) put("managed_artist_ids", cleanArtistIds.joinToString(","))
                }
            )
            Unit
        }
    }

    suspend fun loadAllPublishers(): Result<List<Publisher>> = withContext(Dispatchers.IO) {
        runCatching {
            accessControlManager.requireFresh(AppPermission.MANAGE_PUBLISHERS)
            firestore.collection("publishers")
                .limit(100)
                .get()
                .await()
                .documents
                .mapNotNull { it.toPublisherSafe() }
                .sortedBy { it.name.lowercase() }
        }
    }

    suspend fun upsertPublisher(
        publisherId: String?,
        name: String,
        representativeUid: String,
        logoUrl: String,
        isVerified: Boolean,
        status: PublisherStatus
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(name.isNotBlank()) { appLocaleManager.getString(R.string.gov_err_empty_pub_name) }
            require(representativeUid.isNotBlank()) { appLocaleManager.getString(R.string.gov_err_missing_rep_uid) }
            val actor = accessControlManager.requireFresh(AppPermission.MANAGE_PUBLISHERS)
                ?: error(appLocaleManager.getString(R.string.gov_err_not_signed_in))

            val docRef = if (publisherId.isNullOrBlank()) {
                firestore.collection("publishers").document()
            } else {
                firestore.collection("publishers").document(publisherId.trim())
            }
            val now = Timestamp.now()
            firestore.runBatch { batch ->
                batch.set(
                    docRef,
                    mapOf(
                        "id" to docRef.id,
                        "name" to name.trim(),
                        "representative_uid" to representativeUid.trim(),
                        "logo_url" to logoUrl.trim().ifBlank { null },
                        "is_verified" to isVerified,
                        "status" to status.key,
                        "created_at" to now
                    ),
                    SetOptions.merge()
                )
                // Đảm bảo User đại diện có bản ghi role `publisher` trong `user_roles`
                batch.set(
                    firestore.collection("user_roles").document("${representativeUid.trim()}__publisher"),
                    mapOf(
                        "user_id" to representativeUid.trim(),
                        "role_code" to AdminRole.PUBLISHER.key,
                        "granted_by" to actor.uid,
                        "granted_at" to now
                    ),
                    SetOptions.merge()
                )
            }.await()
            docRef.id
        }
    }

    suspend fun setPublisherStatus(
        publisherId: String,
        status: PublisherStatus,
        isVerified: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            accessControlManager.requireFresh(AppPermission.MANAGE_PUBLISHERS)
            firestore.collection("publishers").document(publisherId).update(
                mapOf(
                    "status" to status.key,
                    "is_verified" to isVerified
                )
            ).await()
            Unit
        }
    }

    suspend fun updateTierPolicies(config: TierQuotaConfig): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            accessControlManager.requireFresh(AppPermission.CONFIGURE_TIER_QUOTAS)
            val nextVersion = config.version + 1L
            val payload = JSONObject().apply {
                put("freePreviewSeconds", config.freePreviewSeconds)
                put("freeDailySkipLimit", config.freeDailySkipLimit)
                put("freeDailyAiPlaylistLimit", config.freeDailyAiPlaylistLimit)
                put("premiumDailyAiPlaylistLimit", config.premiumDailyAiPlaylistLimit)
                put("freeCanUseMusicDna", config.freeCanUseMusicDna)
                put("freeCanCreateLiveJam", config.freeCanCreateLiveJam)
                put("freeCanJoinLiveJam", config.freeCanJoinLiveJam)
                put("freeCanMultiDeviceSync", config.freeCanMultiDeviceSync)
                put("version", nextVersion)
            }
            when (val res = callCloudFunctionOrCheckNotDeployed("updateTierQuotaConfig", payload)) {
                is CloudCallOutcome.Success -> return@runCatching
                is CloudCallOutcome.ServerRejected -> throw IllegalStateException(res.message)
                CloudCallOutcome.NotDeployed -> Unit
            }

            firestore.runBatch { batch ->
                batch.set(
                    firestore.collection("tier_policies").document("free"),
                    mapOf(
                        "tier_code" to "free",
                        "preview_seconds" to config.freePreviewSeconds,
                        "daily_skip_limit" to config.freeDailySkipLimit,
                        "daily_ai_playlist_limit" to config.freeDailyAiPlaylistLimit,
                        "can_stream_normal" to (ntu.ntth.grandsoniq.core.audio.AudioQuality.NORMAL in config.freeAllowedQualities),
                        "can_stream_high" to (ntu.ntth.grandsoniq.core.audio.AudioQuality.HIGH in config.freeAllowedQualities),
                        "can_stream_lossless" to (ntu.ntth.grandsoniq.core.audio.AudioQuality.LOSSLESS in config.freeAllowedQualities),
                        "can_create_live_jam" to config.freeCanCreateLiveJam,
                        "can_join_live_jam" to config.freeCanJoinLiveJam,
                        "can_use_music_dna" to config.freeCanUseMusicDna,
                        "can_multi_device_sync" to config.freeCanMultiDeviceSync,
                        "version" to nextVersion
                    ),
                    SetOptions.merge()
                )
                batch.set(
                    firestore.collection("tier_policies").document("premium"),
                    mapOf(
                        "tier_code" to "premium",
                        "preview_seconds" to config.premiumPreviewSeconds,
                        "daily_ai_playlist_limit" to config.premiumDailyAiPlaylistLimit,
                        "can_stream_normal" to (ntu.ntth.grandsoniq.core.audio.AudioQuality.NORMAL in config.premiumAllowedQualities),
                        "can_stream_high" to (ntu.ntth.grandsoniq.core.audio.AudioQuality.HIGH in config.premiumAllowedQualities),
                        "can_stream_lossless" to (ntu.ntth.grandsoniq.core.audio.AudioQuality.LOSSLESS in config.premiumAllowedQualities),
                        "can_create_live_jam" to config.premiumCanCreateLiveJam,
                        "can_join_live_jam" to config.premiumCanJoinLiveJam,
                        "can_use_music_dna" to config.premiumCanUseMusicDna,
                        "can_multi_device_sync" to config.premiumCanMultiDeviceSync,
                        "version" to nextVersion
                    ),
                    SetOptions.merge()
                )
            }.await()
            val actor = accessControlManager.currentUser.value
            if (actor != null) {
                recordAuditLog(
                    actor = actor,
                    action = "UPDATE_TIER_POLICY",
                    targetType = "tier_policy",
                    targetId = "free_premium",
                    summary = "Cập nhật cấu hình tier_policies v$nextVersion",
                    details = mapOf(
                        "free_daily_skip_limit" to config.freeDailySkipLimit,
                        "free_daily_ai_playlist_limit" to config.freeDailyAiPlaylistLimit,
                        "premium_daily_ai_playlist_limit" to config.premiumDailyAiPlaylistLimit
                    )
                )
            }
            Unit
        }
    }

    suspend fun loadAuditLogs(limit: Long = 50): Result<List<AuditLogEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            accessControlManager.requireFresh(AppPermission.VIEW_AUDIT_LOGS)
            firestore.collection("audit_logs")
                .orderBy("created_at", Query.Direction.DESCENDING)
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { it.toAuditLogSafe() }
        }
    }

    private suspend fun recordAuditLog(
        actor: User,
        action: String,
        targetType: String,
        targetId: String,
        summary: String,
        details: Map<String, Any?> = emptyMap()
    ) {
        runCatching {
            val docRef = firestore.collection("audit_logs").document()
            val payload = FirestoreSchemaGuard.assertSnakeCasePayload(
                mapOf(
                    "id" to docRef.id,
                    "actor_uid" to actor.uid,
                    "actor_email" to actor.email,
                    "actor_roles" to actor.adminRoles.map { it.key },
                    "action" to action,
                    "target_type" to targetType,
                    "target_id" to targetId,
                    "summary" to summary,
                    "details" to details,
                    "created_at" to Timestamp.now()
                ),
                "audit_logs/${docRef.id}"
            )
            docRef.set(payload).await()
        }
    }

    suspend fun loadSubscriptionsAndOrders(): Result<Pair<List<Subscription>, List<PaymentOrderRecord>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                accessControlManager.requireFresh(AppPermission.VIEW_SUBSCRIPTIONS_AND_ORDERS)
                coroutineScope {
                    val subsDeferred = async {
                        firestore.collection("subscriptions").limit(30).get().await()
                            .documents.mapNotNull { it.toSubscriptionSafe() }
                    }
                    val ordersDeferred = async {
                        firestore.collection("payment_orders").limit(30).get().await()
                            .documents.mapNotNull { it.toPaymentOrderSafe() }
                    }
                    subsDeferred.await() to ordersDeferred.await()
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
                ?: return@withContext CloudCallOutcome.ServerRejected(appLocaleManager.getString(R.string.gov_err_not_logged_in_short))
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
                    }.getOrDefault("").ifBlank { appLocaleManager.getString(R.string.gov_err_server_http, code) }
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
