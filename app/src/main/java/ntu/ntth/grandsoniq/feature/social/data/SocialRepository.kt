package ntu.ntth.grandsoniq.feature.social.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.AggregateSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.network.CatalogHydrator
import ntu.ntth.grandsoniq.core.model.PlaylistAccess
import ntu.ntth.grandsoniq.core.model.PlaylistPermissionChecker
import ntu.ntth.grandsoniq.core.model.PlaylistRole
import ntu.ntth.grandsoniq.core.model.access
import ntu.ntth.grandsoniq.core.network.FirestoreSchema
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.Collections.USER_FOLLOWING_USERS
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.LibraryRelationFields.CREATED_AT
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.LibraryRelationFields.FOLLOWER_UID
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.LibraryRelationFields.TARGET_UID
import ntu.ntth.grandsoniq.core.notifications.PushNavigationRequest
import ntu.ntth.grandsoniq.core.notifications.PushNotificationCategory
import ntu.ntth.grandsoniq.core.notifications.UserNotificationRepository
import ntu.ntth.grandsoniq.navigation.AppDestination
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

internal data class FriendProfile(
    val id: String,
    val name: String,
    val avatarUrl: String,
    val mutualFriends: Int = 0,
    val username: String = id,
    val lastListenedMinutesAgo: Int? = null,
    val followerCount: Int = 0,
    val followingCount: Int = 0,
    val totalViews: Long = 0L,
    val isPrivateListening: Boolean = false,
    val currentSongId: String? = null,
    val currentSongTitle: String? = null,
    val currentSongArtist: String? = null,
    val currentSongCover: String? = null,
    val recentReactionEmoji: String? = null,
    val topArtists: List<String> = emptyList(),
    val listenedTrackCount: Int = 0,
    val publicPlaylists: List<FriendPlaylist> = emptyList(),
    val isRestrictedFromFollow: Boolean = false
) {
    val trendingScore: Double
        get() = (followerCount * 1.5) + (totalViews * 0.8)

    val isNowPlaying: Boolean
        get() = !isPrivateListening && !currentSongTitle.isNullOrBlank()

    val hasEnoughDataForBlend: Boolean
        get() = listenedTrackCount >= 5
}


internal data class FriendPlaylist(
    val title: String,
    val songCount: Int,
    val coverUrl: String,
    val id: String = "",
    val friendsOnly: Boolean = false,
    val access: PlaylistAccess = if (friendsOnly) PlaylistAccess.FRIENDS else PlaylistAccess.PUBLIC
)

internal fun filterProfilePlaylistsForViewer(
    playlists: List<Playlist>,
    viewerUid: String,
    isMutualFriend: Boolean
): List<Playlist> {
    return playlists.filter { playlist ->
        when (playlist.access) {
            PlaylistAccess.PUBLIC -> true
            PlaylistAccess.FRIENDS -> isMutualFriend || playlist.ownerId == viewerUid
            PlaylistAccess.LIMITED -> {
                if (playlist.ownerId == viewerUid) {
                    true
                } else if (viewerUid.isNotBlank()) {
                    PlaylistPermissionChecker.resolveRole(playlist, viewerUid) in
                        setOf(PlaylistRole.OWNER, PlaylistRole.EDITOR, PlaylistRole.LISTENER)
                } else {
                    false
                }
            }
            PlaylistAccess.PRIVATE -> false
        }
    }
}

internal fun Playlist.toFriendPlaylist(): FriendPlaylist {
    return FriendPlaylist(
        title = name,
        songCount = songIds.size,
        coverUrl = coverUrl,
        id = id,
        friendsOnly = friendsOnly,
        access = access
    )
}

internal data class FriendConnections(
    val following: Set<String> = emptySet(),
    val followers: Set<String> = emptySet()
) {
    val friends: Set<String> get() = following.intersect(followers)
    val followBackSuggestions: Set<String> get() = followers - following
}

internal const val DEFAULT_MEMBER_AVATAR_URI = "file:///android_asset/social/member-avatar.png"

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
internal class SocialRepository private constructor(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore,
    private val userNotificationRepository: UserNotificationRepository?,
    private val appLocaleManager: AppLocaleManager?,
    private val catalogHydrator: CatalogHydrator?,
    @Suppress("UNUSED_PARAMETER") internalMarker: Unit
) {
    @Inject
    constructor(
        auth: FirebaseAuth,
        db: FirebaseFirestore,
        userNotificationRepository: UserNotificationRepository,
        appLocaleManager: AppLocaleManager,
        catalogHydrator: CatalogHydrator
    ) : this(
        auth = auth,
        db = db,
        userNotificationRepository = userNotificationRepository,
        appLocaleManager = appLocaleManager,
        catalogHydrator = catalogHydrator,
        internalMarker = Unit
    )

    constructor() : this(
        auth = FirebaseAuth.getInstance(),
        db = FirebaseFirestore.getInstance(),
        userNotificationRepository = null,
        appLocaleManager = null,
        catalogHydrator = null,
        internalMarker = Unit
    )

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val followerCounts = ConcurrentHashMap<String, Pair<Long, Int>>()
    private val followingCounts = ConcurrentHashMap<String, Pair<Long, Int>>()
    private val followRevision = MutableStateFlow(0L)
    private val peopleMutex = Mutex()
    private val followPresenceMutex = Mutex()
    private val peopleRefreshTrigger = MutableStateFlow(0L)

    @Volatile
    private var cachedPeopleDocs: List<DocumentSnapshot> = emptyList()

    @Volatile
    private var cachedPeopleFetchedAtMs: Long = 0L

    val profileAvatar = DEFAULT_MEMBER_AVATAR_URI
    private val currentUid: String? get() = auth.currentUser?.uid

    val connections: Flow<FriendConnections> = callbackFlow {
        var followingReg: com.google.firebase.firestore.ListenerRegistration? = null
        var followersReg: com.google.firebase.firestore.ListenerRegistration? = null
        var followingSet = emptySet<String>()
        var followerSet = emptySet<String>()

        val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            followingReg?.remove()
            followersReg?.remove()
            followingSet = emptySet()
            followerSet = emptySet()

            val uid = firebaseAuth.currentUser?.uid
            if (uid == null) {
                trySend(FriendConnections())
                return@AuthStateListener
            }

            followingReg = db.collection(USER_FOLLOWING_USERS).whereEqualTo(FOLLOWER_UID, uid)
                .addSnapshotListener(com.google.firebase.firestore.MetadataChanges.INCLUDE) { snapshot, _ ->
                    followingSet = snapshot?.documents?.mapNotNull { it.getString(TARGET_UID) }?.toSet().orEmpty()
                    trySend(FriendConnections(following = followingSet, followers = followerSet))
                    if (snapshot != null && !snapshot.metadata.isFromCache && !snapshot.metadata.hasPendingWrites()) {
                        val confirmed = followingSet
                        val revision = followRevision.value
                        repoScope.launch {
                            followPresenceMutex.withLock {
                                if (currentUid == uid && followRevision.value == revision) {
                                    mirrorFollowing(uid) { ListeningPresence.replaceFollowing(uid, confirmed) }
                                }
                            }
                        }
                    }
                }

            followersReg = db.collection(USER_FOLLOWING_USERS).whereEqualTo(TARGET_UID, uid)
                .addSnapshotListener { snapshot, _ ->
                    followerSet = snapshot?.documents?.mapNotNull { it.getString(FOLLOWER_UID) }?.toSet().orEmpty()
                    trySend(FriendConnections(following = followingSet, followers = followerSet))
                }
        }

        auth.addAuthStateListener(authListener)
        awaitClose {
            auth.removeAuthStateListener(authListener)
            followingReg?.remove()
            followersReg?.remove()
        }
    }
        .distinctUntilChanged()
        .shareIn(repoScope, SharingStarted.WhileSubscribed(5_000L), replay = 1)

    private val authIdentityFlow: Flow<Pair<String?, String?>> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val current = firebaseAuth.currentUser
            trySend(current?.uid to current?.email)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    private suspend fun ensurePeopleLoaded(force: Boolean = false): List<DocumentSnapshot> {
        val now = android.os.SystemClock.elapsedRealtime()
        val currentCached = cachedPeopleDocs
        if (!force &&
            cachedPeopleFetchedAtMs > 0L &&
            currentCached.isNotEmpty() &&
            now - cachedPeopleFetchedAtMs < PEOPLE_CACHE_TTL_MS
        ) {
            return currentCached
        }
        return peopleMutex.withLock {
            val lockedNow = android.os.SystemClock.elapsedRealtime()
            val existing = cachedPeopleDocs
            if (!force &&
                cachedPeopleFetchedAtMs > 0L &&
                existing.isNotEmpty() &&
                lockedNow - cachedPeopleFetchedAtMs < PEOPLE_CACHE_TTL_MS
            ) {
                return@withLock existing
            }
            val fetched = runCatching {
                db.collection("users")
                    .limit(PEOPLE_FETCH_LIMIT)
                    .get()
                    .await()
                    .documents
                    .filterNot(::isDocEditorOrAdmin)
            }.getOrElse { existing }
            if (fetched.isNotEmpty() || cachedPeopleFetchedAtMs == 0L) {
                cachedPeopleDocs = fetched
                cachedPeopleFetchedAtMs = android.os.SystemClock.elapsedRealtime()
            }
            cachedPeopleDocs
        }
    }

    private fun isDocEditorOrAdmin(doc: DocumentSnapshot): Boolean {
        val roleList = buildList<String> {
            (doc.get("admin_roles") as? List<*>)?.filterIsInstance<String>()?.let(::addAll)
            (doc.get("adminRoles") as? List<*>)?.filterIsInstance<String>()?.let(::addAll)
            (doc.get("roles") as? List<*>)?.filterIsInstance<String>()?.let(::addAll)
            doc.getString("role")?.let(::add)
            doc.getString("admin_role")?.let(::add)
            doc.getString("adminRole")?.let(::add)
        }.map { it.trim().lowercase() }
        return "admin" in roleList || "editor" in roleList
    }

    suspend fun refreshPeople(force: Boolean = true) {
        ensurePeopleLoaded(force = force)
        peopleRefreshTrigger.update { it + 1 }
    }

    private val profiles: Flow<List<FriendProfile>> = combine(
        authIdentityFlow,
        peopleRefreshTrigger,
        followRevision
    ) { (myUid, myEmail), _, _ ->
        val docs = ensurePeopleLoaded(force = false)
        docs
            .filter { doc ->
                val docUid = doc.getString("uid") ?: doc.id
                val docEmail = doc.getString("email")
                val isMeById = myUid != null && (doc.id == myUid || docUid == myUid)
                val isMeByEmail = !myEmail.isNullOrBlank() && docEmail.equals(myEmail, ignoreCase = true)
                !isMeById && !isMeByEmail
            }
            .mapNotNull(::mapPerson)
            .filterNot { it.isRestrictedFromFollow }
            .sortedByDescending { it.trendingScore }
    }
        .distinctUntilChanged()
        .shareIn(repoScope, SharingStarted.WhileSubscribed(5_000L), replay = 1)

    val people: Flow<List<FriendProfile>> = combine(
        profiles,
        combine(authIdentityFlow, connections) { (uid, _), relation -> uid to relation.friends }
            .distinctUntilChanged()
            .flatMapLatest { (uid, friends) ->
                if (uid == null) flowOf(emptyMap()) else ListeningPresence.observeSongs(uid, friends)
            }
            .mapLatest(::resolveListeningSongs)
    ) { profiles, songs ->
        profiles.map { it.withListeningSong(songs[it.id]) }
    }.distinctUntilChanged().shareIn(repoScope, SharingStarted.WhileSubscribed(5_000L), replay = 1)

    private suspend fun resolveListeningSongs(idsByUser: Map<String, String>): Map<String, Song> {
        val songs = catalogHydrator?.fetchApprovedSongsByIds(idsByUser.values.distinct())
            ?.associateBy { it.id }.orEmpty()
        return idsByUser.mapNotNull { (uid, songId) -> songs[songId]?.let { uid to it } }.toMap()
    }

    private fun FriendProfile.withListeningSong(song: Song?): FriendProfile =
        copy(currentSongId = song?.id, currentSongTitle = song?.title,
            currentSongArtist = song?.artistName, currentSongCover = song?.coverUrl)

    private suspend fun loadListeningSongIds(ids: Set<String>): Map<String, String> = coroutineScope {
        ids.map { uid ->
            async {
                withTimeoutOrNull(3_000L) {
                    try {
                        ListeningPresence.loadSong(uid)?.let { uid to it }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        null
                    }
                }
            }
        }.mapNotNull { it.await() }.toMap()
    }

    suspend fun loadPerson(uid: String): FriendProfile? {
        val snap = db.collection("users").document(uid).get().await()
        if (!snap.exists()) return null
        if (isDocEditorOrAdmin(snap) || isUidEditorOrAdmin(uid)) return null
        return mapPerson(snap)
            ?.takeUnless { it.isRestrictedFromFollow }
            ?.let { person ->
                val now = android.os.SystemClock.elapsedRealtime()
                val cachedFollower = followerCounts[uid]?.takeIf { now - it.first < PROFILE_COUNT_TTL_MS }?.second
                val cachedFollowing = followingCounts[uid]?.takeIf { now - it.first < PROFILE_COUNT_TTL_MS }?.second
                coroutineScope {
                    val incoming = if (cachedFollower != null) null else async {
                        runCatching {
                            countUserRelations(TARGET_UID, uid).also { count ->
                                followerCounts[uid] = now to count
                            }
                        }.getOrDefault(person.followerCount)
                    }
                    val outgoing = if (cachedFollowing != null) null else async {
                        runCatching { countUserRelations(FOLLOWER_UID, uid) }.getOrDefault(0)
                    }
                    val artistFollows = if (cachedFollowing != null) null else async {
                        runCatching {
                            db.collection("user_following_artists").whereEqualTo("user_id", uid)
                                .count().get(AggregateSource.SERVER).await().count.toInt()
                        }.getOrDefault(0)
                    }
                    val resolvedFollowerCount = cachedFollower ?: incoming?.await() ?: person.followerCount
                    val resolvedFollowingCount = cachedFollowing ?: (
                        (outgoing?.await() ?: 0) + (artistFollows?.await() ?: 0)
                        ).also { totalFollowing ->
                            followingCounts[uid] = now to totalFollowing
                        }
                    person.copy(
                        followerCount = resolvedFollowerCount,
                        followingCount = resolvedFollowingCount
                    ).withListeningSong(resolveListeningSongs(loadListeningSongIds(setOf(uid)))[uid])
                }
            }
    }

    private suspend fun countUserRelations(field: String, uid: String): Int =
        db.collection(USER_FOLLOWING_USERS).whereEqualTo(field, uid)
            .count().get(AggregateSource.SERVER).await().count.toInt()

    /**
     * Đọc một lần (không mở snapshot listener) phục vụ Widget Bạn bè, giới hạn tối đa `maxPeople` tài khoản.
     */
    suspend fun fetchWidgetFriendsSnapshot(maxPeople: Long = 30L): List<FriendProfile> {
        val myUid = auth.currentUser?.uid ?: return emptyList()
        val myEmail = auth.currentUser?.email
        val followingIds = db.collection(USER_FOLLOWING_USERS)
            .whereEqualTo(FOLLOWER_UID, myUid).limit(50).get(com.google.firebase.firestore.Source.SERVER).await()
            .documents.mapNotNull { it.getString(TARGET_UID) }.toSet()
        val followerIds = db.collection(USER_FOLLOWING_USERS)
            .whereEqualTo(TARGET_UID, myUid).limit(50).get(com.google.firebase.firestore.Source.SERVER).await()
            .documents.mapNotNull { it.getString(FOLLOWER_UID) }.toSet()
        val mutualIds = followingIds.intersect(followerIds)

        val peopleDocs = if (followingIds.isNotEmpty()) {
            followingIds.take(30).chunked(10).flatMap { chunk ->
                runCatching {
                    db.collection("users")
                        .whereIn(com.google.firebase.firestore.FieldPath.documentId(), chunk)
                        .get()
                        .await()
                        .documents
                }.getOrDefault(emptyList())
            }
        } else {
            runCatching {
                db.collection("users")
                    .limit(maxPeople)
                    .get()
                    .await()
                    .documents
            }.getOrDefault(emptyList())
        }

        val listeningSongs = resolveListeningSongs(loadListeningSongIds(mutualIds))
        return peopleDocs
            .filter { doc ->
                val docUid = doc.getString("uid") ?: doc.id
                val docEmail = doc.getString("email")
                val isMeById = doc.id == myUid || docUid == myUid
                val isMeByEmail = !myEmail.isNullOrBlank() && docEmail.equals(myEmail, ignoreCase = true)
                !isMeById && !isMeByEmail
            }
            .mapNotNull(::mapPerson)
            .filterNot { it.isRestrictedFromFollow }
            .map { it.withListeningSong(listeningSongs[it.id]) }
            .sortedWith(
                compareByDescending<FriendProfile> { it.isNowPlaying }
                    .thenByDescending { it.id in mutualIds }
                    .thenByDescending { it.id in followingIds }
                    .thenByDescending { it.trendingScore }
            )
            .take(3)
    }

    private fun mapPerson(doc: DocumentSnapshot): FriendProfile? {
        val name = listOf("display_name", "name", "displayName", "username")
            .firstNotNullOfOrNull { key ->
                doc.getString(key)?.trim()?.takeIf { it.isNotEmpty() }
            }
            ?: return null
        val rawAvatar = listOf("avatar_url", "avatarUrl", "photoUrl", "photo_url")
            .firstNotNullOfOrNull { key ->
                doc.getString(key)?.trim()?.takeIf { it.isNotEmpty() }
            }
            .orEmpty()
        val resolvedAvatar = if (
            rawAvatar.isBlank() ||
            (rawAvatar.contains("graph.facebook.com", ignoreCase = true) &&
                !rawAvatar.contains("access_token=", ignoreCase = true))
        ) {
            profileAvatar
        } else {
            rawAvatar
        }
        val docFollowerCount = followerCounts[doc.id]?.second
            ?: ((doc.getLong("follower_count")
                ?: doc.getLong("followerCount")
                ?: doc.getLong("followersCount")) ?: 0L).toInt().coerceAtLeast(0)
        val isRestrictedFromFollow = isDocEditorOrAdmin(doc)
        return FriendProfile(
            id = doc.id,
            name = name,
            avatarUrl = resolvedAvatar,
            username = doc.getString("username") ?: doc.id,
            followerCount = docFollowerCount,
            totalViews = doc.getLong("total_views") ?: doc.getLong("totalViews") ?: 0L,
            topArtists = (doc.get("top_artists") as? List<*>)?.filterIsInstance<String>().orEmpty(),
            recentReactionEmoji = doc.getString("recent_reaction_emoji") ?: doc.getString("recentReactionEmoji"),
            listenedTrackCount = (doc.getLong("listened_track_count") ?: doc.getLong("listenedTrackCount") ?: 0L).toInt(),
            isRestrictedFromFollow = isRestrictedFromFollow
        )
    }

    private suspend fun isUidEditorOrAdmin(uid: String): Boolean {
        if (uid.isBlank()) return false
        val userDoc = runCatching { db.collection("users").document(uid).get().await() }.getOrNull()
        val rolesFromUser = buildList<String> {
            (userDoc?.get("admin_roles") as? List<*>)?.filterIsInstance<String>()?.let(::addAll)
            (userDoc?.get("adminRoles") as? List<*>)?.filterIsInstance<String>()?.let(::addAll)
            (userDoc?.get("roles") as? List<*>)?.filterIsInstance<String>()?.let(::addAll)
        }.map { it.trim().lowercase() }
        if ("admin" in rolesFromUser || "editor" in rolesFromUser) return true
        val hasAdminDoc = runCatching {
            db.collection("user_roles").document("${uid}__admin").get().await().exists()
        }.getOrDefault(false)
        if (hasAdminDoc) return true
        val hasEditorDoc = runCatching {
            db.collection("user_roles").document("${uid}__editor").get().await().exists()
        }.getOrDefault(false)
        return hasEditorDoc
    }

    suspend fun setFollowing(targetUid: String, following: Boolean): Result<Unit> = runCatching {
        val myUid = checkNotNull(currentUid)
        require(targetUid.isNotBlank() && myUid != targetUid && '~' !in myUid && '~' !in targetUid)
        if (following) {
            check(!isUidEditorOrAdmin(myUid) && !isUidEditorOrAdmin(targetUid)) {
                appLocaleManager?.getString(R.string.social_err_follow_restricted)
                    ?: "Không thể theo dõi hoặc sử dụng tính năng theo dõi với tài khoản quản trị/biên tập viên."
            }
        }
        val relation = db.collection(USER_FOLLOWING_USERS).document("$myUid~$targetUid")
        val didFollow = followPresenceMutex.withLock {
            if (!following) withTimeout(4_000L) { ListeningPresence.revokeFollow(myUid, targetUid) }
            val created = db.runTransaction { transaction ->
                val exists = transaction.get(relation).exists()
                if (following && !exists) {
                    transaction.set(
                        relation,
                        mapOf(
                            FOLLOWER_UID to myUid,
                            TARGET_UID to targetUid,
                            CREATED_AT to FieldValue.serverTimestamp()
                        )
                    )
                } else if (!following && exists) {
                    transaction.delete(relation)
                }
                following && !exists
            }.await()
            followerCounts.remove(targetUid)
            followingCounts.remove(myUid)
            followRevision.update { it + 1 }
            mirrorFollowing(myUid) {
                if (following) ListeningPresence.grantFollow(myUid, targetUid)
            }
            created
        }
        if (following && didFollow) {
            runCatching {
                val actorName = resolveCurrentUserDisplayName(myUid)
                userNotificationRepository?.recordNotification(
                    uid = targetUid,
                    request = buildFollowNotification(
                        followerUid = myUid,
                        followerName = actorName,
                        appLocaleManager = appLocaleManager
                    ),
                    source = FirestoreSchema.NotificationSources.SOCIAL
                )
            }
        }
    }

    suspend fun sendOneTapReaction(targetUid: String, emoji: String, songTitle: String = ""): Result<Unit> = runCatching {
        val myUid = currentUid ?: return@runCatching
        require(targetUid.isNotBlank() && myUid != targetUid && '~' !in myUid && '~' !in targetUid)
        val reactionData = mapOf(
            "from_uid" to myUid,
            "to_uid" to targetUid,
            "emoji" to emoji,
            "song_title" to songTitle,
            "created_at" to FieldValue.serverTimestamp()
        )
        db.collection("user_reactions")
            .document("$myUid~$targetUid")
            .set(reactionData, com.google.firebase.firestore.SetOptions.merge())
            .await()
        runCatching {
            val actorName = resolveCurrentUserDisplayName(myUid)
            userNotificationRepository?.recordNotification(
                uid = targetUid,
                request = buildReactionNotification(
                    senderUid = myUid,
                    senderName = actorName,
                    emoji = emoji,
                    appLocaleManager = appLocaleManager
                ),
                source = FirestoreSchema.NotificationSources.SOCIAL
            )
        }
    }

    private suspend fun resolveCurrentUserDisplayName(uid: String): String {
        val authName = auth.currentUser?.displayName?.trim().orEmpty()
        if (authName.isNotEmpty()) return authName
        val doc = runCatching { db.collection("users").document(uid).get().await() }.getOrNull()
        val profileName = listOf("display_name", "name", "displayName", "username")
            .firstNotNullOfOrNull { key -> doc?.getString(key)?.trim()?.takeIf { it.isNotEmpty() } }
            .orEmpty()
        return profileName.ifBlank {
            appLocaleManager?.getString(R.string.notif_user_follow_fallback) ?: "Một người dùng"
        }
    }

    /** Cảm xúc bạn bè gửi cho mình, mới nhất trước. */
    fun observeIncomingReactions(): Flow<List<IncomingReaction>> = callbackFlow {
        val myUid = currentUid
        if (myUid == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val registration = db.collection("user_reactions").whereEqualTo("to_uid", myUid)
            .addSnapshotListener { snap, error ->
                if (error != null) android.util.Log.w("SocialRepository", "Reactions failed", error)
                if (snap != null) trySend(
                    snap.documents.mapNotNull { doc ->
                        IncomingReaction(
                            fromUid = doc.getString("from_uid") ?: return@mapNotNull null,
                            emoji = doc.getString("emoji") ?: return@mapNotNull null,
                            songTitle = doc.getString("song_title").orEmpty(),
                            atMs = doc.getTimestamp("created_at")?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }.sortedByDescending { it.atMs }
                )
            }
        awaitClose { registration.remove() }
    }

    private suspend fun mirrorFollowing(uid: String, write: suspend () -> Unit) {
        if (currentUid != uid) return
        try {
            withTimeoutOrNull(4_000L) { write() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            android.util.Log.w("SocialRepository", "Presence follow sync failed", error)
        }
    }

    internal companion object {
        const val PEOPLE_FETCH_LIMIT = 50L
        const val PEOPLE_CACHE_TTL_MS = 120_000L
        const val PROFILE_COUNT_TTL_MS = 120_000L

        fun buildFollowNotification(
            followerUid: String,
            followerName: String,
            appLocaleManager: AppLocaleManager? = null
        ): PushNavigationRequest {
            val safeName = followerName.ifBlank {
                appLocaleManager?.getString(R.string.notif_user_follow_fallback) ?: "Một người dùng"
            }
            val title = appLocaleManager?.getString(R.string.notif_user_follow_title, safeName)
                ?: "$safeName đã bắt đầu theo dõi bạn"
            val body = appLocaleManager?.getString(R.string.notif_user_follow_body)
                ?: "Chạm để xem hồ sơ và kết nối lại."
            return PushNavigationRequest(
                notificationId = "follow_$followerUid",
                category = PushNotificationCategory.SOCIAL,
                title = title,
                body = body,
                actorUid = followerUid,
                targetRoute = AppDestination.UserProfile.createRoute(followerUid)
            )
        }

        fun buildReactionNotification(
            senderUid: String,
            senderName: String,
            emoji: String,
            appLocaleManager: AppLocaleManager? = null
        ): PushNavigationRequest {
            val safeName = senderName.ifBlank {
                appLocaleManager?.getString(R.string.notif_user_follow_fallback) ?: "Một người dùng"
            }
            val title = appLocaleManager?.getString(R.string.notif_reaction_title, safeName, emoji)
                ?: "$safeName đã gửi biểu cảm $emoji cho bạn"
            val body = appLocaleManager?.getString(R.string.notif_reaction_body)
                ?: "Chạm để xem trang cá nhân của bạn bè."
            return PushNavigationRequest(
                notificationId = "reaction_$senderUid",
                category = PushNotificationCategory.SOCIAL,
                title = title,
                body = body,
                actorUid = senderUid,
                targetRoute = AppDestination.UserProfile.createRoute(senderUid)
            )
        }
    }

}

internal data class IncomingReaction(val fromUid: String, val emoji: String, val songTitle: String, val atMs: Long)
