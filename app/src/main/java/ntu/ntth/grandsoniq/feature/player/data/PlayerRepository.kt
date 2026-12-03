package ntu.ntth.grandsoniq.feature.player.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.auth.AccountStatus
import ntu.ntth.grandsoniq.core.auth.AppPermission
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.network.toPlaylistSafe
import ntu.ntth.grandsoniq.core.network.toSongSafe
import ntu.ntth.grandsoniq.core.network.toUserSafe
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Contract dữ liệu cho Luồng 4 (chi tiết bài hát, yêu thích, lịch sử nghe, thêm vào playlist).
 */
interface PlayerRepository {
    suspend fun getSongById(songId: String): Result<Song>
    fun observeFavoriteSongIds(): Flow<Set<String>>
    suspend fun toggleFavoriteSong(songId: String): Result<Boolean>
    suspend fun incrementPlayCount(songId: String)
    suspend fun recordRecentSong(songId: String)
    suspend fun loadEditablePlaylists(): Result<List<Playlist>>
    suspend fun addSongToPlaylist(playlistId: String, songId: String): Result<Boolean>
}

@Singleton
class PlayerRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val accessControlManager: AccessControlManager
) : PlayerRepository {

    private val activeUid: String?
        get() = auth.currentUser?.uid

    override suspend fun getSongById(songId: String): Result<Song> = withContext(Dispatchers.IO) {
        runCatching {
            val doc = firestore.collection(COLLECTION_SONGS)
                .document(songId)
                .get()
                .await()
            doc.toSongSafe() ?: error("Không tìm thấy bài hát trên Firestore")
        }
    }

    override fun observeFavoriteSongIds(): Flow<Set<String>> = callbackFlow {
        val uid = activeUid
        if (uid.isNullOrBlank()) {
            trySend(emptySet())
            awaitClose { }
            return@callbackFlow
        }
        val registration = firestore.collection(COLLECTION_USERS)
            .document(uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val favoriteIds = snapshot?.toUserSafe()?.favoriteSongIds?.toSet() ?: emptySet()
                trySend(favoriteIds)
            }
        awaitClose { registration.remove() }
    }.flowOn(Dispatchers.IO)

    override suspend fun toggleFavoriteSong(songId: String): Result<Boolean> =
        withContext(Dispatchers.IO) {
            runCatching {
                accessControlManager.requireFresh(AppPermission.MANAGE_PERSONAL_LIBRARY)
                val uid = activeUid ?: error("Chưa đăng nhập")
                val userRef = firestore.collection(COLLECTION_USERS).document(uid)
                val snapshot = userRef.get().await()
                val currentFavorites = snapshot.toUserSafe()?.favoriteSongIds ?: emptyList()
                val shouldFavorite = songId !in currentFavorites
                val fieldUpdate = if (shouldFavorite) {
                    FieldValue.arrayUnion(songId)
                } else {
                    FieldValue.arrayRemove(songId)
                }
                userRef.set(
                    mapOf(
                        "uid" to uid,
                        "favoriteSongIds" to fieldUpdate
                    ),
                    SetOptions.merge()
                ).await()
                shouldFavorite
            }
        }

    override suspend fun incrementPlayCount(songId: String) {
        withContext(Dispatchers.IO) {
            runCatching {
                firestore.collection(COLLECTION_SONGS)
                    .document(songId)
                    .update("playCount", FieldValue.increment(1L))
                    .await()
            }
        }
    }

    override suspend fun recordRecentSong(songId: String) {
        withContext(Dispatchers.IO) {
            runCatching {
                val uid = activeUid ?: return@withContext
                val summary = accessControlManager.currentAccessSummary()
                if (summary.accountStatus == AccountStatus.LOCKED) return@withContext
                val userRef = firestore.collection(COLLECTION_USERS).document(uid)
                val snapshot = userRef.get().await()
                val existing = snapshot.toUserSafe()?.recentSongIds ?: emptyList()
                val updated = (listOf(songId) + existing.filterNot { it == songId })
                    .take(MAX_RECENT_SONGS)
                userRef.set(
                    mapOf(
                        "uid" to uid,
                        "recentSongIds" to updated
                    ),
                    SetOptions.merge()
                ).await()
            }
        }
    }

    override suspend fun loadEditablePlaylists(): Result<List<Playlist>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val uid = activeUid ?: return@runCatching emptyList()
                val ownedQuery = firestore.collection(COLLECTION_PLAYLISTS)
                    .whereEqualTo("ownerId", uid)
                    .get()
                    .await()
                val collabQuery = firestore.collection(COLLECTION_PLAYLISTS)
                    .whereArrayContains("collaboratorIds", uid)
                    .get()
                    .await()

                val merged = linkedMapOf<String, Playlist>()
                (ownedQuery.documents + collabQuery.documents).forEach { doc ->
                    doc.toPlaylistSafe()?.let { playlist ->
                        if (playlist.id.isNotBlank()) {
                            merged[playlist.id] = playlist
                        }
                    }
                }
                merged.values.sortedBy { it.name.lowercase() }
            }
        }

    override suspend fun addSongToPlaylist(playlistId: String, songId: String): Result<Boolean> =
        withContext(Dispatchers.IO) {
            runCatching {
                val user = accessControlManager.requireFresh(AppPermission.MANAGE_PERSONAL_LIBRARY)
                val uid = activeUid ?: error("Chưa đăng nhập")
                val playlistRef = firestore.collection(COLLECTION_PLAYLISTS).document(playlistId)
                val snapshot = playlistRef.get().await()
                val playlist = snapshot.toPlaylistSafe() ?: error("Không tìm thấy playlist")
                val isOwnerOrCollab = playlist.ownerId == uid || uid in playlist.collaboratorIds
                if (!isOwnerOrCollab &&
                    PermissionChecker.check(user, AppPermission.EDIT_PLATFORM_CATALOG).isAllowed.not()
                ) {
                    accessControlManager.requireFresh(AppPermission.EDIT_PLATFORM_CATALOG)
                }
                if (songId in playlist.songIds) {
                    return@runCatching false
                }
                val batch = firestore.batch()
                batch.update(playlistRef, "songIds", FieldValue.arrayUnion(songId))
                if (songId.isNotBlank() && !songId.startsWith("local_")) {
                    val songRef = firestore.collection(COLLECTION_SONGS).document(songId)
                    if (songRef.get().await().exists()) {
                        batch.update(songRef, "playlistIds", FieldValue.arrayUnion(playlistId))
                    }
                }
                batch.commit().await()
                true
            }
        }

    companion object {
        private const val COLLECTION_SONGS = "songs"
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_PLAYLISTS = "playlists"
        private const val DEMO_UID = "user_demo_01"
        private const val MAX_RECENT_SONGS = 20
    }
}
