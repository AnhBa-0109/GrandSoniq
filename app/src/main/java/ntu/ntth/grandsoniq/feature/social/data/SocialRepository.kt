package ntu.ntth.grandsoniq.feature.social.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.AggregateSource
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.Collections.USER_FOLLOWING_USERS
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.LibraryRelationFields.CREATED_AT
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.LibraryRelationFields.FOLLOWER_UID
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.LibraryRelationFields.TARGET_UID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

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
internal class SocialRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val followerCounts = ConcurrentHashMap<String, Pair<Long, Int>>()
    private val followRevision = MutableStateFlow(0L)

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

    private val rawPeople: Flow<List<FriendProfile>> = callbackFlow {
        var latestDocs: List<com.google.firebase.firestore.DocumentSnapshot> = emptyList()

        fun emitFiltered() {
            val myUid = auth.currentUser?.uid
            val myEmail = auth.currentUser?.email

            val list = latestDocs
                .filter { doc ->
                    val docUid = doc.getString("uid") ?: doc.id
                    val docEmail = doc.getString("email")
                    val isMeById = myUid != null && (doc.id == myUid || docUid == myUid)
                    val isMeByEmail = !myEmail.isNullOrBlank() && docEmail.equals(myEmail, ignoreCase = true)
                    !isMeById && !isMeByEmail
                }
                .mapNotNull(::mapPerson)
                .sortedByDescending { it.trendingScore }

            trySend(list)
        }

        val authListener = FirebaseAuth.AuthStateListener { emitFiltered() }
        auth.addAuthStateListener(authListener)

        val listener = db.collection("users")
            .limit(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                latestDocs = snapshot?.documents.orEmpty()
                emitFiltered()
            }

        awaitClose {
            auth.removeAuthStateListener(authListener)
            listener.remove()
        }
    }

    val people: Flow<List<FriendProfile>> = rawPeople.combine(followRevision) { profiles, _ ->
        withFollowerCounts(profiles).sortedByDescending { it.trendingScore }
    }

    private suspend fun withFollowerCounts(profiles: List<FriendProfile>): List<FriendProfile> = coroutineScope {
        val now = android.os.SystemClock.elapsedRealtime()
        profiles.chunked(5).flatMap { chunk ->
            chunk.map { profile ->
                async {
                    val cached = followerCounts[profile.id]
                    val count = if (cached != null && now - cached.first < 120_000L) {
                        cached.second
                    } else {
                        try {
                            countUserRelations(TARGET_UID, profile.id).also {
                                followerCounts[profile.id] = now to it
                            }
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            cached?.second ?: 0
                        }
                    }
                    profile.copy(followerCount = count)
                }
            }.awaitAll()
        }
    }

    suspend fun loadPerson(uid: String): FriendProfile? =
        db.collection("users").document(uid).get().await().takeIf { it.exists() }?.let(::mapPerson)
            ?.let { person ->
                coroutineScope {
                    val incoming = async { countUserRelations(TARGET_UID, uid) }
                    val outgoing = async { countUserRelations(FOLLOWER_UID, uid) }
                    val artistFollows = async {
                        db.collection("user_following_artists").whereEqualTo("user_id", uid)
                            .count().get(AggregateSource.SERVER).await().count.toInt()
                    }
                    person.copy(
                        followerCount = incoming.await(),
                        followingCount = outgoing.await() + artistFollows.await()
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

        return withFollowerCounts(peopleDocs
            .filter { doc ->
                val docUid = doc.getString("uid") ?: doc.id
                val docEmail = doc.getString("email")
                val isMeById = doc.id == myUid || docUid == myUid
                val isMeByEmail = !myEmail.isNullOrBlank() && docEmail.equals(myEmail, ignoreCase = true)
                !isMeById && !isMeByEmail
            }
            .mapNotNull(::mapPerson))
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
        return FriendProfile(
            id = doc.id,
            name = name,
            avatarUrl = resolvedAvatar,
            username = doc.getString("username") ?: doc.id,
            totalViews = doc.getLong("totalViews") ?: 0L,
            isPrivateListening = doc.getBoolean("isPrivateListening") ?: false,
            currentSongId = doc.getString("currentSongId"),
            currentSongTitle = doc.getString("currentSongTitle"),
            currentSongArtist = doc.getString("currentSongArtist"),
            currentSongCover = doc.getString("currentSongCover"),
            recentReactionEmoji = doc.getString("recentReactionEmoji"),
            listenedTrackCount = (doc.getLong("listenedTrackCount") ?: 0L).toInt()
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
        followRevision.update { it + 1 }
    }

    suspend fun sendOneTapReaction(targetUid: String, emoji: String): Result<Unit> = runCatching {
        val myUid = currentUid ?: return@runCatching
        val reactionData = mapOf(
            "fromUid" to myUid,
            "emoji" to emoji,
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("users").document(targetUid)
            .collection("reactions").add(reactionData).await()

        db.collection("users").document(targetUid)
            .set(mapOf("recentReactionEmoji" to emoji), com.google.firebase.firestore.SetOptions.merge())
            .await()
    }

    suspend fun setPrivateListening(enabled: Boolean): Result<Unit> = runCatching {
        val myUid = currentUid ?: return@runCatching
        val updates = mutableMapOf<String, Any?>(
            "isPrivateListening" to enabled
        )
        if (enabled) {
            updates["currentSongId"] = null
            updates["currentSongTitle"] = null
            updates["currentSongArtist"] = null
        }
        db.collection("users").document(myUid)
            .set(updates, com.google.firebase.firestore.SetOptions.merge())
            .await()
    }

    fun observeMyPrivateListening(): Flow<Boolean> = callbackFlow {
        val uid = currentUid
        if (uid == null) {
            trySend(false)
            close()
            return@callbackFlow
        }
        val reg = db.collection("users").document(uid).addSnapshotListener { snap, _ ->
            trySend(snap?.getBoolean("isPrivateListening") ?: false)
        }
        awaitClose { reg.remove() }
    }

}
