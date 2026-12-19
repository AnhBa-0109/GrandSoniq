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
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.Collections.USER_FOLLOWING_USERS
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.LibraryRelationFields.CREATED_AT
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.LibraryRelationFields.FOLLOWER_UID
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.LibraryRelationFields.TARGET_UID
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
    val listenedTrackCount: Int = 0,
    val publicPlaylists: List<FriendPlaylist> = emptyList()
) {
    val trendingScore: Double
        get() = (followerCount * 1.5) + (totalViews * 0.8)

    val isNowPlaying: Boolean
        get() = !isPrivateListening && !currentSongTitle.isNullOrBlank()

    val hasEnoughDataForBlend: Boolean
        get() = listenedTrackCount >= 5
}


internal data class FriendPlaylist(val title: String, val songCount: Int, val coverUrl: String)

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
internal class SocialRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore
) {
    constructor() : this(
        auth = FirebaseAuth.getInstance(),
        db = FirebaseFirestore.getInstance()
    )

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val followerCounts = ConcurrentHashMap<String, Pair<Long, Int>>()
    private val followingCounts = ConcurrentHashMap<String, Pair<Long, Int>>()
    private val followRevision = MutableStateFlow(0L)
    private val peopleMutex = Mutex()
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
                .addSnapshotListener { snapshot, _ ->
                    followingSet = snapshot?.documents?.mapNotNull { it.getString(TARGET_UID) }?.toSet().orEmpty()
                    trySend(FriendConnections(following = followingSet, followers = followerSet))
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
            }.getOrElse { existing }
            if (fetched.isNotEmpty() || cachedPeopleFetchedAtMs == 0L) {
                cachedPeopleDocs = fetched
                cachedPeopleFetchedAtMs = android.os.SystemClock.elapsedRealtime()
            }
            cachedPeopleDocs
        }
    }

    suspend fun refreshPeople(force: Boolean = true) {
        ensurePeopleLoaded(force = force)
        peopleRefreshTrigger.update { it + 1 }
    }

    val people: Flow<List<FriendProfile>> = combine(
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
            .sortedByDescending { it.trendingScore }
    }
        .distinctUntilChanged()
        .shareIn(repoScope, SharingStarted.WhileSubscribed(5_000L), replay = 1)

    suspend fun loadPerson(uid: String): FriendProfile? =
        db.collection("users").document(uid).get().await().takeIf { it.exists() }?.let(::mapPerson)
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
                    )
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
            .whereEqualTo(FOLLOWER_UID, myUid).limit(50).get().await()
            .documents.mapNotNull { it.getString(TARGET_UID) }.toSet()
        val followerIds = db.collection(USER_FOLLOWING_USERS)
            .whereEqualTo(TARGET_UID, myUid).limit(50).get().await()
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

        return peopleDocs
            .filter { doc ->
                val docUid = doc.getString("uid") ?: doc.id
                val docEmail = doc.getString("email")
                val isMeById = doc.id == myUid || docUid == myUid
                val isMeByEmail = !myEmail.isNullOrBlank() && docEmail.equals(myEmail, ignoreCase = true)
                !isMeById && !isMeByEmail
            }
            .mapNotNull(::mapPerson)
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
        return FriendProfile(
            id = doc.id,
            name = name,
            avatarUrl = resolvedAvatar,
            username = doc.getString("username") ?: doc.id,
            followerCount = docFollowerCount,
            totalViews = doc.getLong("total_views") ?: doc.getLong("totalViews") ?: 0L,
            isPrivateListening = doc.getBoolean("is_private_listening") ?: doc.getBoolean("isPrivateListening") ?: false,
            currentSongId = doc.getString("current_song_id") ?: doc.getString("currentSongId"),
            currentSongTitle = doc.getString("current_song_title") ?: doc.getString("currentSongTitle"),
            currentSongArtist = doc.getString("current_song_artist") ?: doc.getString("currentSongArtist"),
            currentSongCover = doc.getString("current_song_cover") ?: doc.getString("currentSongCover"),
            recentReactionEmoji = doc.getString("recent_reaction_emoji") ?: doc.getString("recentReactionEmoji"),
            listenedTrackCount = (doc.getLong("listened_track_count") ?: doc.getLong("listenedTrackCount") ?: 0L).toInt()
        )
    }

    suspend fun setFollowing(targetUid: String, following: Boolean): Result<Unit> = runCatching {
        val myUid = checkNotNull(currentUid)
        require(targetUid.isNotBlank() && myUid != targetUid && '~' !in myUid && '~' !in targetUid)
        val relation = db.collection(USER_FOLLOWING_USERS).document("$myUid~$targetUid")
        db.runTransaction { transaction ->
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
        }.await()
        followerCounts.remove(targetUid)
        followingCounts.remove(myUid)
        followRevision.update { it + 1 }
    }

    suspend fun sendOneTapReaction(targetUid: String, emoji: String): Result<Unit> = runCatching {
        val myUid = currentUid ?: return@runCatching
        require(targetUid.isNotBlank() && myUid != targetUid && '~' !in myUid && '~' !in targetUid)
        val reactionData = mapOf(
            "from_uid" to myUid,
            "to_uid" to targetUid,
            "emoji" to emoji,
            "created_at" to FieldValue.serverTimestamp()
        )
        db.collection("user_reactions")
            .document("$myUid~$targetUid")
            .set(reactionData, com.google.firebase.firestore.SetOptions.merge())
            .await()
    }

    suspend fun setPrivateListening(enabled: Boolean): Result<Unit> = runCatching {
        val myUid = currentUid ?: return@runCatching
        val updates = mutableMapOf<String, Any?>(
            "is_private_listening" to enabled
        )
        if (enabled) {
            updates["current_song_id"] = null
            updates["current_song_title"] = null
            updates["current_song_artist"] = null
        }
        ntu.ntth.grandsoniq.core.network.FirestoreSchemaGuard.assertSnakeCasePayload(updates, "users/$myUid")
        db.collection("users").document(myUid)
            .set(updates, com.google.firebase.firestore.SetOptions.merge())
            .await()
    }

    private companion object {
        const val PEOPLE_FETCH_LIMIT = 50L
        const val PEOPLE_CACHE_TTL_MS = 120_000L
        const val PROFILE_COUNT_TTL_MS = 120_000L
    }

}
