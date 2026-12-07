package ntu.ntth.grandsoniq.feature.library.data

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.auth.AccountStatus
import ntu.ntth.grandsoniq.core.auth.AppPermission
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.model.Album
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.PlaylistAction
import ntu.ntth.grandsoniq.core.model.PlaylistConcurrentModificationException
import ntu.ntth.grandsoniq.core.model.PlaylistMember
import ntu.ntth.grandsoniq.core.model.PlaylistPermissionChecker
import ntu.ntth.grandsoniq.core.model.PlaylistRole
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.network.toAlbumSafe
import ntu.ntth.grandsoniq.core.network.toArtistSafe
import ntu.ntth.grandsoniq.core.network.toPlaylistSafe
import ntu.ntth.grandsoniq.core.network.toSongSafe
import ntu.ntth.grandsoniq.core.network.toUserSafe
import javax.inject.Inject
import javax.inject.Singleton

data class LibraryOverviewData(
    val user: User,
    val playlists: List<Playlist>,
    val favoriteSongs: List<Song>,
    val recentSongs: List<Song>,
    val savedAlbums: List<Album>,
    val followingArtists: List<Artist>,
    val savedPlaylistIds: Set<String>
)

data class PlaylistDetailData(
    val playlist: Playlist,
    val ownerAvatarUrl: String,
    val songs: List<Song>,
    val isSaved: Boolean,
    val favoriteSongIds: Set<String>,
    val availableSongs: List<Song>,
    val members: List<PlaylistMember> = emptyList()
)

data class AlbumDetailData(
    val album: Album,
    val artist: Artist?,
    val songs: List<Song>,
    val isSaved: Boolean,
    val favoriteSongIds: Set<String>
)

data class ArtistProfileData(
    val artist: Artist,
    val topSongs: List<Song>,
    val albums: List<Album>,
    val relatedPlaylists: List<Playlist>,
    val isFollowing: Boolean,
    val favoriteSongIds: Set<String>
)

data class ProfileOverviewData(
    val user: User,
    val myPlaylists: List<Playlist>,
    val recentSongs: List<Song>,
    val recentArtists: List<Artist>
)

@Singleton
class LibraryRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val accessControlManager: AccessControlManager
) {
    fun currentUid(): String = auth.currentUser?.uid.orEmpty()

    private fun guestUserFallback(): User = User(
        uid = "",
        displayName = "Khách",
        listeningTier = "guest"
    )

    suspend fun loadLibraryOverview(): LibraryOverviewData = coroutineScope {
        val uid = currentUid()
        val userDocDeferred = if (uid.isNotBlank()) {
            async { firestore.collection("users").document(uid).get().await() }
        } else {
            null
        }
        val allPlaylistsDeferred = async {
            firestore.collection("playlists").limit(50).get().await()
        }

        val userDoc = userDocDeferred?.await()
        val parsedUser = userDoc?.toUserSafe() ?: if (uid.isBlank()) guestUserFallback() else User(uid = uid, displayName = "Người dùng")
        val firebaseUser = auth.currentUser
        val user = if (firebaseUser != null && firebaseUser.uid == uid) {
            val firestoreAvatar = parsedUser.avatarUrl.trim()
            val firebasePhoto = firebaseUser.photoUrl?.toString()?.trim().orEmpty()
            val usableFirestoreAvatar = firestoreAvatar.takeUnless {
                it.contains("graph.facebook.com", ignoreCase = true) &&
                    !it.contains("access_token=", ignoreCase = true)
            }.orEmpty()
            parsedUser.copy(
                displayName = parsedUser.displayName.ifBlank { firebaseUser.displayName.orEmpty() },
                email = parsedUser.email.ifBlank { firebaseUser.email.orEmpty() },
                avatarUrl = usableFirestoreAvatar.ifBlank { firebasePhoto }.ifBlank { firestoreAvatar }
            )
        } else {
            parsedUser
        }
        @Suppress("UNCHECKED_CAST")
        val savedPlaylistIds = ((userDoc?.get("savedPlaylistIds") as? List<*>)
            ?.mapNotNull { it as? String } ?: emptyList()).toSet()

        val allPlaylists = allPlaylistsDeferred.await().documents.mapNotNull { it.toPlaylistSafe() }
        val userPlaylists = if (uid.isBlank()) {
            emptyList() // Khách (chưa đăng nhập) sẽ có thư viện trống
        } else {
            allPlaylists.filter { playlist ->
                playlist.ownerId == uid ||
                    playlist.collaboratorIds.contains(uid) ||
                    playlist.memberRoles.containsKey(uid) ||
                    savedPlaylistIds.contains(playlist.id)
            }.sortedWith(
                compareByDescending<Playlist> { it.ownerId == uid || it.collaboratorIds.contains(uid) }
                    .thenByDescending { it.createdAt }
            )
        }

        val favDeferred = async { fetchSongsByIds(user.favoriteSongIds) }
        val recentDeferred = async { fetchSongsByIds(user.recentSongIds) }
        val albumsDeferred = async { fetchAlbumsByIds(user.savedAlbumIds) }
        val artistsDeferred = async { fetchArtistsByIds(user.followingArtistIds) }

        LibraryOverviewData(
            user = user,
            playlists = userPlaylists,
            favoriteSongs = favDeferred.await(),
            recentSongs = recentDeferred.await(),
            savedAlbums = albumsDeferred.await(),
            followingArtists = artistsDeferred.await(),
            savedPlaylistIds = savedPlaylistIds
        )
    }

    suspend fun loadPlaylistDetail(playlistId: String): PlaylistDetailData = coroutineScope {
        val uid = currentUid()
        val playlistDeferred = async {
            firestore.collection("playlists").document(playlistId).get().await().toPlaylistSafe()
        }
        val userDeferred = if (uid.isNotBlank()) {
            async { firestore.collection("users").document(uid).get().await() }
        } else {
            null
        }
        val catalogDeferred = async {
            firestore.collection("songs").limit(50).get().await().documents.mapNotNull { it.toSongSafe() }
        }

        val playlist = playlistDeferred.await()
            ?: throw IllegalStateException("Không tìm thấy playlist")
        return@coroutineScope hydratePlaylistDetail(
            playlist = playlist,
            uid = uid,
            userDoc = userDeferred?.await(),
            catalogSongs = catalogDeferred.await()
        )
    }

    /**
     * Đồng bộ chi tiết playlist cộng tác theo thời gian thực qua Firestore `addSnapshotListener`.
     */
    fun observePlaylistDetail(playlistId: String): Flow<PlaylistDetailData> = callbackFlow {
        val docRef = firestore.collection("playlists").document(playlistId)
        var refreshJob: Job? = null
        var cachedCatalog: List<Song>? = null

        val registration = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot == null || !snapshot.exists()) {
                close(IllegalStateException("Playlist không còn tồn tại hoặc đã bị xóa"))
                return@addSnapshotListener
            }
            val playlist = snapshot.toPlaylistSafe() ?: return@addSnapshotListener
            refreshJob?.cancel()
            refreshJob = launch {
                runCatching {
                    val uid = currentUid()
                    val userDoc = if (uid.isNotBlank()) {
                        firestore.collection("users").document(uid).get().await()
                    } else {
                        null
                    }
                    val catalog = cachedCatalog ?: firestore.collection("songs")
                        .limit(50)
                        .get()
                        .await()
                        .documents
                        .mapNotNull { it.toSongSafe() }
                        .also { cachedCatalog = it }

                    hydratePlaylistDetail(
                        playlist = playlist,
                        uid = uid,
                        userDoc = userDoc,
                        catalogSongs = catalog
                    )
                }.onSuccess { detail ->
                    trySend(detail)
                }.onFailure { err ->
                    close(err)
                }
            }
        }

        awaitClose {
            refreshJob?.cancel()
            registration.remove()
        }
    }

    private suspend fun hydratePlaylistDetail(
        playlist: Playlist,
        uid: String,
        userDoc: DocumentSnapshot?,
        catalogSongs: List<Song>
    ): PlaylistDetailData = coroutineScope {
        val platformUser = accessControlManager.currentUser.value
        val canPlatformModerate = PermissionChecker.check(platformUser, AppPermission.EDIT_PLATFORM_CATALOG).isAllowed
        if (!canPlatformModerate) {
            PlaylistPermissionChecker.requireCanPerform(playlist, uid, PlaylistAction.VIEW_AND_LISTEN)
        }

        val user = userDoc?.toUserSafe() ?: if (uid.isBlank()) guestUserFallback() else User(uid = uid)
        @Suppress("UNCHECKED_CAST")
        val savedPlaylistIds = ((userDoc?.get("savedPlaylistIds") as? List<*>)
            ?.mapNotNull { it as? String } ?: emptyList()).toSet()

        val songsByListDeferred = async {
            if (playlist.songIds.isNotEmpty()) {
                fetchSongsByIds(playlist.songIds)
            } else {
                emptyList()
            }
        }
        val songsByBackRefDeferred = async {
            runCatching {
                firestore.collection("songs")
                    .whereArrayContains("playlistIds", playlist.id)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { it.toSongSafe() }
            }.getOrDefault(emptyList())
        }
        val membersDeferred = async { loadPlaylistMembers(playlist, uid, user) }

        val listSongs = songsByListDeferred.await()
        val listSongIds = playlist.songIds.toSet()
        val extraBackRefSongs = songsByBackRefDeferred.await().filter { it.id !in listSongIds }
        val songs = (listSongs + extraBackRefSongs).distinctBy { it.id }

        val isMember = PlaylistPermissionChecker.resolveRole(playlist, uid) != PlaylistRole.NONE
        val isSaved = isMember || savedPlaylistIds.contains(playlist.id)
        val members = membersDeferred.await()
        val ownerAvatarUrl = members.firstOrNull { it.uid == playlist.ownerId }?.avatarUrl
            ?: if (playlist.ownerId == uid) {
                user.avatarUrl.ifBlank { auth.currentUser?.photoUrl?.toString().orEmpty() }
            } else {
                ""
            }

        PlaylistDetailData(
            playlist = playlist,
            ownerAvatarUrl = ownerAvatarUrl,
            songs = songs,
            isSaved = isSaved,
            favoriteSongIds = user.favoriteSongIds.toSet(),
            availableSongs = catalogSongs,
            members = members
        )
    }

    private suspend fun loadPlaylistMembers(
        playlist: Playlist,
        currentUid: String,
        currentUser: User
    ): List<PlaylistMember> {
        val memberUids = buildList {
            if (playlist.ownerId.isNotBlank()) add(playlist.ownerId)
            addAll(playlist.memberRoles.keys)
            addAll(playlist.collaboratorIds)
        }.filter { it.isNotBlank() }.distinct()

        if (memberUids.isEmpty()) return emptyList()

        val userMap = runCatching {
            fetchByDocumentIds("users", memberUids) { it.toUserSafe() }
        }.getOrDefault(emptyMap())

        return memberUids.map { memberUid ->
            val fetched = userMap[memberUid] ?: if (memberUid == currentUid) currentUser else null
            val role = PlaylistPermissionChecker.resolveRole(playlist, memberUid)
            val fallbackName = when (role) {
                PlaylistRole.OWNER -> playlist.ownerName.ifBlank { "Chủ playlist" }
                else -> "Thành viên (${memberUid.take(6)})"
            }
            PlaylistMember(
                uid = memberUid,
                displayName = fetched?.displayName?.takeIf { it.isNotBlank() } ?: fallbackName,
                email = fetched?.email.orEmpty(),
                avatarUrl = fetched?.avatarUrl.orEmpty(),
                role = role
            )
        }.sortedWith(
            compareBy<PlaylistMember>(
                {
                    when (it.role) {
                        PlaylistRole.OWNER -> 0
                        PlaylistRole.EDITOR -> 1
                        PlaylistRole.VIEWER -> 2
                        PlaylistRole.NONE -> 3
                    }
                },
                { it.displayName.lowercase() }
            )
        )
    }

    suspend fun loadOwnedPlaylists(): List<Playlist> {
        val uid = currentUid()
        if (uid.isBlank()) return emptyList()
        return firestore.collection("playlists")
            .whereEqualTo("ownerId", uid)
            .get()
            .await()
            .documents
            .mapNotNull { it.toPlaylistSafe() }
            .sortedByDescending { it.createdAt }
    }

    suspend fun loadProfileOverview(): ProfileOverviewData = coroutineScope {
        val uid = currentUid()
        if (uid.isBlank()) {
            return@coroutineScope ProfileOverviewData(
                user = guestUserFallback(),
                myPlaylists = emptyList(),
                recentSongs = emptyList(),
                recentArtists = emptyList()
            )
        }
        val userDocDeferred = async {
            firestore.collection("users").document(uid).get().await()
        }
        val ownedPlaylistsDeferred = async {
            firestore.collection("playlists")
                .whereEqualTo("ownerId", uid)
                .get()
                .await()
                .documents
                .mapNotNull { it.toPlaylistSafe() }
                .sortedByDescending { it.createdAt }
        }

        val parsedUser = userDocDeferred.await().toUserSafe() ?: User(uid = uid, displayName = "Người dùng")
        val firebaseUser = auth.currentUser
        val user = if (firebaseUser != null && firebaseUser.uid == uid) {
            val firestoreAvatar = parsedUser.avatarUrl.trim()
            val firebasePhoto = firebaseUser.photoUrl?.toString()?.trim().orEmpty()
            val usableFirestoreAvatar = firestoreAvatar.takeUnless {
                it.contains("graph.facebook.com", ignoreCase = true) &&
                    !it.contains("access_token=", ignoreCase = true)
            }.orEmpty()
            parsedUser.copy(
                displayName = parsedUser.displayName.ifBlank { firebaseUser.displayName.orEmpty() },
                email = parsedUser.email.ifBlank { firebaseUser.email.orEmpty() },
                avatarUrl = usableFirestoreAvatar.ifBlank { firebasePhoto }.ifBlank { firestoreAvatar }
            )
        } else {
            parsedUser
        }

        val recentSongs = fetchSongsByIds(user.recentSongIds)
        val recentArtistIds = recentSongs
            .flatMap { it.resolvedArtistIds() }
            .ifEmpty { user.followingArtistIds }
            .distinct()
        val recentArtists = fetchArtistsByIds(recentArtistIds)

        ProfileOverviewData(
            user = user,
            myPlaylists = ownedPlaylistsDeferred.await(),
            recentSongs = recentSongs,
            recentArtists = recentArtists
        )
    }

    suspend fun loadAlbumDetail(albumId: String): AlbumDetailData = coroutineScope {
        val uid = currentUid()
        val albumDeferred = async {
            firestore.collection("albums").document(albumId).get().await().toAlbumSafe()
        }
        val userDeferred = if (uid.isNotBlank()) {
            async { firestore.collection("users").document(uid).get().await().toUserSafe() ?: User(uid = uid) }
        } else {
            null
        }

        val album = albumDeferred.await()
            ?: throw IllegalStateException("Không tìm thấy album")
        val user = userDeferred?.await() ?: guestUserFallback()

        val artistDeferred = async {
            if (album.artistId.isNotBlank()) {
                firestore.collection("artists").document(album.artistId).get().await().toArtistSafe()
            } else {
                null
            }
        }
        val songsDeferred = async {
            if (album.songIds.isNotEmpty()) {
                fetchSongsByIds(album.songIds)
            } else {
                firestore.collection("songs")
                    .whereEqualTo("albumId", albumId)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { it.toSongSafe() }
            }
        }

        AlbumDetailData(
            album = album,
            artist = artistDeferred.await(),
            songs = songsDeferred.await(),
            isSaved = user.savedAlbumIds.contains(albumId),
            favoriteSongIds = user.favoriteSongIds.toSet()
        )
    }

    suspend fun loadArtistProfile(artistId: String): ArtistProfileData = coroutineScope {
        val uid = currentUid()
        val artistDeferred = async {
            firestore.collection("artists").document(artistId).get().await().toArtistSafe()
        }
        val userDeferred = if (uid.isNotBlank()) {
            async { firestore.collection("users").document(uid).get().await().toUserSafe() ?: User(uid = uid) }
        } else {
            null
        }
        val songsByArrayDeferred = async {
            firestore.collection("songs")
                .whereArrayContains("artistIds", artistId)
                .get()
                .await()
                .documents
                .mapNotNull { it.toSongSafe() }
        }
        val songsByPrimaryDeferred = async {
            firestore.collection("songs")
                .whereEqualTo("artistId", artistId)
                .get()
                .await()
                .documents
                .mapNotNull { it.toSongSafe() }
        }
        val albumsDeferred = async {
            firestore.collection("albums")
                .whereEqualTo("artistId", artistId)
                .get()
                .await()
                .documents
                .mapNotNull { it.toAlbumSafe() }
                .sortedByDescending { it.releaseDate }
        }
        val playlistsDeferred = async {
            firestore.collection("playlists")
                .whereEqualTo("isPublic", true)
                .limit(30)
                .get()
                .await()
                .documents
                .mapNotNull { it.toPlaylistSafe() }
        }

        val artist = artistDeferred.await()
            ?: throw IllegalStateException("Không tìm thấy nghệ sĩ")
        val user = userDeferred?.await() ?: guestUserFallback()
        val songs = (songsByArrayDeferred.await() + songsByPrimaryDeferred.await())
            .distinctBy { it.id }
            .sortedByDescending { it.playCount }
        val artistSongIds = songs.map { it.id }.toSet()
        val songPlaylistIds = songs.flatMap { it.playlistIds }.toSet()
        val relatedPlaylists = playlistsDeferred.await().filter { pl ->
            pl.ownerId == artistId ||
                pl.id in songPlaylistIds ||
                pl.songIds.any { it in artistSongIds }
        }

        ArtistProfileData(
            artist = artist,
            topSongs = songs,
            albums = albumsDeferred.await(),
            relatedPlaylists = relatedPlaylists,
            isFollowing = user.followingArtistIds.contains(artistId),
            favoriteSongIds = user.favoriteSongIds.toSet()
        )
    }

    suspend fun createPlaylist(
        name: String,
        description: String,
        isPublic: Boolean,
        isCollaborative: Boolean
    ): Playlist {
        val user = accessControlManager.requireFresh(AppPermission.MANAGE_PERSONAL_LIBRARY)
        val uid = currentUid().takeIf { it.isNotBlank() } ?: error("Bạn cần đăng nhập để tạo playlist")
        val ownerName = user?.displayName?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: "Bạn"
        val docRef = firestore.collection("playlists").document()
        val now = Timestamp.now()

        val payload = hashMapOf(
            "id" to docRef.id,
            "name" to name.trim(),
            "description" to description.trim(),
            "ownerId" to uid,
            "ownerName" to ownerName,
            "coverUrl" to "",
            "category" to "user",
            "songIds" to emptyList<String>(),
            "isPublic" to isPublic,
            "isCollaborative" to isCollaborative,
            "collaboratorIds" to emptyList<String>(),
            "memberRoles" to emptyMap<String, String>(),
            "version" to 1L,
            "updatedAt" to now,
            "lastEditedBy" to uid,
            "createdAt" to now
        )
        docRef.set(payload).await()
        return Playlist(
            id = docRef.id,
            name = name.trim(),
            description = description.trim(),
            ownerId = uid,
            ownerName = ownerName,
            coverUrl = "",
            category = "user",
            songIds = emptyList(),
            isPublic = isPublic,
            isCollaborative = isCollaborative,
            collaboratorIds = emptyList(),
            memberRoles = emptyMap(),
            version = 1L,
            updatedAt = now.toDate().time,
            lastEditedBy = uid,
            createdAt = now.toDate().time
        )
    }

    suspend fun updatePlaylist(
        playlistId: String,
        name: String,
        description: String,
        isPublic: Boolean,
        isCollaborative: Boolean
    ) {
        val user = accessControlManager.requireFresh(AppPermission.MANAGE_PERSONAL_LIBRARY)
        val uid = currentUid()
        val canPlatformModerate = PermissionChecker.check(user, AppPermission.EDIT_PLATFORM_CATALOG).isAllowed
        val docRef = firestore.collection("playlists").document(playlistId)
        val now = Timestamp.now()

        firestore.runTransaction { tx ->
            val existing = tx.get(docRef).toPlaylistSafe()
                ?: throw IllegalStateException("Không tìm thấy playlist")
            if (!canPlatformModerate) {
                PlaylistPermissionChecker.requireCanPerform(existing, uid, PlaylistAction.EDIT_METADATA)
            }
            tx.update(
                docRef,
                mapOf(
                    "name" to name.trim(),
                    "description" to description.trim(),
                    "isPublic" to isPublic,
                    "isCollaborative" to isCollaborative,
                    "version" to existing.version + 1L,
                    "updatedAt" to now,
                    "lastEditedBy" to uid
                )
            )
        }.await()
    }

    suspend fun deletePlaylist(playlistId: String) {
        val user = accessControlManager.requireFresh(AppPermission.MANAGE_PERSONAL_LIBRARY)
        val uid = currentUid()
        val playlistRef = firestore.collection("playlists").document(playlistId)
        val playlist = playlistRef.get().await().toPlaylistSafe()
            ?: throw IllegalStateException("Không tìm thấy playlist")
        val canPlatformModerate = PermissionChecker.check(user, AppPermission.EDIT_PLATFORM_CATALOG).isAllowed
        if (!canPlatformModerate) {
            PlaylistPermissionChecker.requireCanPerform(playlist, uid, PlaylistAction.DELETE_PLAYLIST)
        }
        val playlistSongIds = playlist.songIds
        val taggedSongIds = runCatching {
            firestore.collection("songs")
                .whereArrayContains("playlistIds", playlistId)
                .get()
                .await()
                .documents
                .map { it.id }
        }.getOrDefault(emptyList())

        val affectedSongIds = (playlistSongIds + taggedSongIds)
            .filter { it.isNotBlank() && !it.startsWith("local_") }
            .distinct()

        playlistRef.delete().await()
        if (affectedSongIds.isNotEmpty()) {
            runCatching {
                val batch = firestore.batch()
                affectedSongIds.forEach { songId ->
                    val songRef = firestore.collection("songs").document(songId)
                    if (songRef.get().await().exists()) {
                        batch.update(songRef, "playlistIds", FieldValue.arrayRemove(playlistId))
                    }
                }
                batch.commit().await()
            }
        }
    }

    suspend fun addSongToPlaylist(playlistId: String, song: Song) {
        val user = accessControlManager.requireFresh(AppPermission.MANAGE_PERSONAL_LIBRARY)
        val uid = currentUid()
        val canPlatformModerate = PermissionChecker.check(user, AppPermission.EDIT_PLATFORM_CATALOG).isAllowed
        val docRef = firestore.collection("playlists").document(playlistId)
        val now = Timestamp.now()

        firestore.runTransaction { tx ->
            val existing = tx.get(docRef).toPlaylistSafe()
                ?: throw IllegalStateException("Không tìm thấy playlist")
            if (!canPlatformModerate) {
                PlaylistPermissionChecker.requireCanPerform(existing, uid, PlaylistAction.EDIT_SONGS)
            }
            if (song.id !in existing.songIds) {
                val updates = mutableMapOf<String, Any>(
                    "songIds" to (existing.songIds + song.id),
                    "version" to (existing.version + 1L),
                    "updatedAt" to now,
                    "lastEditedBy" to uid
                )
                if (existing.coverUrl.isBlank() && song.coverUrl.isNotBlank()) {
                    updates["coverUrl"] = song.coverUrl
                }
                tx.update(docRef, updates)
            }
        }.await()

        if (song.id.isNotBlank() && !song.id.startsWith("local_")) {
            runCatching {
                val songRef = firestore.collection("songs").document(song.id)
                if (songRef.get().await().exists()) {
                    songRef.update("playlistIds", FieldValue.arrayUnion(playlistId)).await()
                }
            }
        }
    }

    suspend fun removeSongFromPlaylist(playlistId: String, songId: String) {
        val user = accessControlManager.requireFresh(AppPermission.MANAGE_PERSONAL_LIBRARY)
        val uid = currentUid()
        val canPlatformModerate = PermissionChecker.check(user, AppPermission.EDIT_PLATFORM_CATALOG).isAllowed
        val docRef = firestore.collection("playlists").document(playlistId)
        val now = Timestamp.now()

        firestore.runTransaction { tx ->
            val existing = tx.get(docRef).toPlaylistSafe()
                ?: throw IllegalStateException("Không tìm thấy playlist")
            if (!canPlatformModerate) {
                PlaylistPermissionChecker.requireCanPerform(existing, uid, PlaylistAction.EDIT_SONGS)
            }
            if (songId in existing.songIds) {
                tx.update(
                    docRef,
                    mapOf(
                        "songIds" to existing.songIds.filterNot { it == songId },
                        "version" to (existing.version + 1L),
                        "updatedAt" to now,
                        "lastEditedBy" to uid
                    )
                )
            }
        }.await()

        if (songId.isNotBlank() && !songId.startsWith("local_")) {
            runCatching {
                val songRef = firestore.collection("songs").document(songId)
                if (songRef.get().await().exists()) {
                    songRef.update("playlistIds", FieldValue.arrayRemove(playlistId)).await()
                }
            }
        }
    }

    /**
     * Sắp xếp lại danh sách bài hát với kiểm tra đồng bộ đa người dùng (`version`).
     * Nếu phiên bản trên Firestore đã thay đổi từ lúc client đọc, ném [PlaylistConcurrentModificationException].
     */
    suspend fun reorderSongsInPlaylist(
        playlistId: String,
        reorderedSongIds: List<String>,
        expectedVersion: Long
    ) {
        val user = accessControlManager.requireFresh(AppPermission.MANAGE_PERSONAL_LIBRARY)
        val uid = currentUid()
        val canPlatformModerate = PermissionChecker.check(user, AppPermission.EDIT_PLATFORM_CATALOG).isAllowed
        val docRef = firestore.collection("playlists").document(playlistId)
        val now = Timestamp.now()

        firestore.runTransaction { tx ->
            val existing = tx.get(docRef).toPlaylistSafe()
                ?: throw IllegalStateException("Không tìm thấy playlist")
            if (!canPlatformModerate) {
                PlaylistPermissionChecker.requireCanPerform(existing, uid, PlaylistAction.EDIT_SONGS)
            }
            if (expectedVersion > 0L && existing.version != expectedVersion) {
                throw PlaylistConcurrentModificationException()
            }
            // Giữ các bài vừa được người khác thêm (nếu có) và áp thứ tự mới lên các bài hiện có.
            val sanitized = reorderedSongIds.distinct().filter { it in existing.songIds.toSet() } +
                existing.songIds.filterNot { it in reorderedSongIds.toSet() }
            tx.update(
                docRef,
                mapOf(
                    "songIds" to sanitized,
                    "version" to (existing.version + 1L),
                    "updatedAt" to now,
                    "lastEditedBy" to uid
                )
            )
        }.await()
    }

    suspend fun inviteCollaborator(
        playlistId: String,
        emailOrUid: String,
        role: PlaylistRole = PlaylistRole.EDITOR
    ): String {
        accessControlManager.requireFresh(AppPermission.MANAGE_PERSONAL_LIBRARY)
        require(role in PlaylistRole.assignableRoles) {
            "Vai trò mời chỉ có thể là Biên tập hoặc Chỉ xem"
        }
        val uid = currentUid()
        val trimmed = emailOrUid.trim()
        require(trimmed.isNotEmpty()) { "Vui lòng nhập email hoặc UID bạn bè" }

        val targetUser = if (trimmed.contains("@")) {
            firestore.collection("users")
                .whereEqualTo("email", trimmed)
                .limit(1)
                .get()
                .await()
                .documents
                .firstOrNull()
                ?.toUserSafe()
                ?: throw IllegalArgumentException("Không tìm thấy tài khoản với email $trimmed")
        } else {
            firestore.collection("users")
                .document(trimmed)
                .get()
                .await()
                .toUserSafe()
                ?: throw IllegalArgumentException("Không tìm thấy người dùng có UID $trimmed")
        }

        require(targetUser.uid != uid) { "Bạn đã là chủ playlist này" }

        val docRef = firestore.collection("playlists").document(playlistId)
        val now = Timestamp.now()
        firestore.runTransaction { tx ->
            val existing = tx.get(docRef).toPlaylistSafe()
                ?: throw IllegalStateException("Không tìm thấy playlist")
            PlaylistPermissionChecker.requireCanPerform(existing, uid, PlaylistAction.MANAGE_MEMBERS)

            val updatedRoles = existing.memberRoles.toMutableMap().apply {
                put(targetUser.uid, role.firestoreValue)
            }
            val updatedCollaborators = PlaylistPermissionChecker.normalizedCollaboratorIds(
                ownerId = existing.ownerId,
                memberRoles = updatedRoles
            )
            tx.update(
                docRef,
                mapOf(
                    "isCollaborative" to true,
                    "memberRoles" to updatedRoles,
                    "collaboratorIds" to updatedCollaborators,
                    "version" to (existing.version + 1L),
                    "updatedAt" to now,
                    "lastEditedBy" to uid
                )
            )
        }.await()

        return targetUser.displayName.ifBlank { targetUser.email.ifBlank { targetUser.uid } }
    }

    suspend fun updateMemberRole(
        playlistId: String,
        memberUid: String,
        newRole: PlaylistRole
    ) {
        accessControlManager.requireFresh(AppPermission.MANAGE_PERSONAL_LIBRARY)
        require(newRole in PlaylistRole.assignableRoles) {
            "Không thể gán vai trò ${newRole.displayNameVi}"
        }
        val uid = currentUid()
        val docRef = firestore.collection("playlists").document(playlistId)
        val now = Timestamp.now()

        firestore.runTransaction { tx ->
            val existing = tx.get(docRef).toPlaylistSafe()
                ?: throw IllegalStateException("Không tìm thấy playlist")
            if (!PlaylistPermissionChecker.canChangeMemberRole(existing, uid, memberUid, newRole)) {
                throw SecurityException("Chỉ chủ playlist mới được thay đổi quyền thành viên")
            }
            val updatedRoles = existing.memberRoles.toMutableMap().apply {
                put(memberUid, newRole.firestoreValue)
            }
            val updatedCollaborators = PlaylistPermissionChecker.normalizedCollaboratorIds(
                ownerId = existing.ownerId,
                memberRoles = updatedRoles
            )
            tx.update(
                docRef,
                mapOf(
                    "memberRoles" to updatedRoles,
                    "collaboratorIds" to updatedCollaborators,
                    "version" to (existing.version + 1L),
                    "updatedAt" to now,
                    "lastEditedBy" to uid
                )
            )
        }.await()
    }

    suspend fun removeMember(playlistId: String, memberUid: String) {
        accessControlManager.requireFresh(AppPermission.MANAGE_PERSONAL_LIBRARY)
        val uid = currentUid()
        val docRef = firestore.collection("playlists").document(playlistId)
        val now = Timestamp.now()

        firestore.runTransaction { tx ->
            val existing = tx.get(docRef).toPlaylistSafe()
                ?: throw IllegalStateException("Không tìm thấy playlist")
            if (!PlaylistPermissionChecker.canRemoveMember(existing, uid, memberUid)) {
                throw SecurityException("Chỉ chủ playlist mới có quyền xóa thành viên")
            }
            val updatedRoles = existing.memberRoles.toMutableMap().apply {
                remove(memberUid)
            }
            val updatedCollaborators = existing.collaboratorIds
                .filter { it != memberUid && it != existing.ownerId }
                .ifEmpty {
                    PlaylistPermissionChecker.normalizedCollaboratorIds(existing.ownerId, updatedRoles)
                }
            tx.update(
                docRef,
                mapOf(
                    "memberRoles" to updatedRoles,
                    "collaboratorIds" to updatedCollaborators,
                    "isCollaborative" to (updatedCollaborators.isNotEmpty() || existing.isCollaborative),
                    "version" to (existing.version + 1L),
                    "updatedAt" to now,
                    "lastEditedBy" to uid
                )
            )
        }.await()
    }

    suspend fun toggleSavePlaylist(playlistId: String, currentlySaved: Boolean): Boolean {
        accessControlManager.requireFresh(AppPermission.MANAGE_PERSONAL_LIBRARY)
        val uid = currentUid()
        val userRef = firestore.collection("users").document(uid)
        val op = if (currentlySaved) {
            FieldValue.arrayRemove(playlistId)
        } else {
            FieldValue.arrayUnion(playlistId)
        }
        userRef.set(mapOf("savedPlaylistIds" to op), SetOptions.merge()).await()
        return !currentlySaved
    }

    suspend fun toggleSaveAlbum(albumId: String, currentlySaved: Boolean): Boolean {
        accessControlManager.requireFresh(AppPermission.MANAGE_PERSONAL_LIBRARY)
        val uid = currentUid()
        val userRef = firestore.collection("users").document(uid)
        val op = if (currentlySaved) {
            FieldValue.arrayRemove(albumId)
        } else {
            FieldValue.arrayUnion(albumId)
        }
        userRef.set(mapOf("savedAlbumIds" to op), SetOptions.merge()).await()
        return !currentlySaved
    }

    suspend fun toggleFavoriteSong(songId: String, currentlyFavorite: Boolean): Boolean {
        accessControlManager.requireFresh(AppPermission.MANAGE_PERSONAL_LIBRARY)
        val uid = currentUid()
        val userRef = firestore.collection("users").document(uid)
        val op = if (currentlyFavorite) {
            FieldValue.arrayRemove(songId)
        } else {
            FieldValue.arrayUnion(songId)
        }
        userRef.set(mapOf("favoriteSongIds" to op), SetOptions.merge()).await()
        return !currentlyFavorite
    }

    suspend fun toggleFollowArtist(artistId: String, currentlyFollowing: Boolean): Boolean {
        accessControlManager.requireFresh(AppPermission.SOCIAL_INTERACT)
        val uid = currentUid()
        val userRef = firestore.collection("users").document(uid)
        val artistRef = firestore.collection("artists").document(artistId)
        val batch = firestore.batch()
        if (currentlyFollowing) {
            batch.set(userRef, mapOf("followingArtistIds" to FieldValue.arrayRemove(artistId)), SetOptions.merge())
            batch.update(artistRef, "followerCount", FieldValue.increment(-1L))
        } else {
            batch.set(userRef, mapOf("followingArtistIds" to FieldValue.arrayUnion(artistId)), SetOptions.merge())
            batch.update(artistRef, "followerCount", FieldValue.increment(1L))
        }
        batch.commit().await()
        return !currentlyFollowing
    }

    suspend fun recordSongPlayed(songId: String) {
        if (songId.isBlank() || songId.startsWith("local_")) return
        val uid = currentUid()
        if (uid.isBlank() || accessControlManager.currentAccessSummary().accountStatus == AccountStatus.LOCKED) return
        runCatching {
            firestore.collection("songs").document(songId)
                .update("playCount", FieldValue.increment(1L))
                .await()
        }
        runCatching {
            val userRef = firestore.collection("users").document(uid)
            val currentRecent = userRef.get().await().toUserSafe()?.recentSongIds ?: emptyList()
            val updated = (listOf(songId) + currentRecent.filterNot { it == songId }).take(25)
            userRef.set(mapOf("recentSongIds" to updated), SetOptions.merge()).await()
        }
    }

    private suspend fun fetchSongsByIds(ids: List<String>): List<Song> {
        if (ids.isEmpty()) return emptyList()
        val map = fetchByDocumentIds("songs", ids) { it.toSongSafe() }
        return ids.mapNotNull { map[it] }
    }

    private suspend fun fetchAlbumsByIds(ids: List<String>): List<Album> {
        if (ids.isEmpty()) return emptyList()
        val map = fetchByDocumentIds("albums", ids) { it.toAlbumSafe() }
        return ids.mapNotNull { map[it] }
    }

    private suspend fun fetchArtistsByIds(ids: List<String>): List<Artist> {
        if (ids.isEmpty()) return emptyList()
        val map = fetchByDocumentIds("artists", ids) { it.toArtistSafe() }
        return ids.mapNotNull { map[it] }
    }

    private suspend fun <T> fetchByDocumentIds(
        collection: String,
        ids: List<String>,
        mapper: (DocumentSnapshot) -> T?
    ): Map<String, T> = coroutineScope {
        val distinct = ids.distinct()
        val chunks = distinct.chunked(10)
        val docs = chunks.map { chunk ->
            async {
                firestore.collection(collection)
                    .whereIn(FieldPath.documentId(), chunk)
                    .get()
                    .await()
                    .documents
            }
        }.awaitAll().flatten()

        buildMap {
            for (doc in docs) {
                mapper(doc)?.let { put(doc.id, it) }
            }
        }
    }

    companion object {
        private const val DEMO_UID = "user_demo_01"
    }
}
