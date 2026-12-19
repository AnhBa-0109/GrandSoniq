package ntu.ntth.grandsoniq.feature.social.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import ntu.ntth.grandsoniq.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal class SocialCollabRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val currentUid: String? get() = auth.currentUser?.uid

    /** Uid của người dùng hiện tại, để UI nhận biết "Bạn" trong phòng. */
    val myUid: String? get() = currentUid

    // ==================== 1. BLEND (2 NGƯỜI, CẬP NHẬT HẰNG NGÀY) ====================

    suspend fun getOrCreateDailyBlend(friend: FriendProfile): Result<BlendSession> = runCatching {
        val myUid = currentUid ?: throw LocalizedSocialException(
            messageRes = R.string.social_err_not_signed_in,
            fallbackMessage = "Chưa đăng nhập"
        )
        val myDoc = db.collection("users").document(myUid).get().await()
        val myListenedCount = (myDoc.getLong("listened_track_count") ?: myDoc.getLong("listenedTrackCount") ?: 0L).toInt()

        // Chỉ tạo khi cả hai đủ dữ liệu nghe (>= 5 bài không tính nghe riêng tư)
        if (myListenedCount < 5 || !friend.hasEnoughDataForBlend) {
            throw LocalizedSocialException(
                messageRes = R.string.social_err_blend_min_songs,
                fallbackMessage = "Cả hai cần nghe ít nhất 5 bài (ở chế độ công khai) để tạo Blend."
            )
        }

        val pairId = listOf(myUid, friend.id).sorted().joinToString("_")
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val blendRef = db.collection("blends").document(pairId)
        val existing = blendRef.get().await()

        if (existing.exists() && (existing.getString("date_key") ?: existing.getString("dateKey")) == todayKey) {
            return@runCatching BlendSession(
                id = pairId,
                memberIds = listOf(myUid, friend.id),
                matchPercent = (existing.getLong("match_percent") ?: existing.getLong("matchPercent") ?: 75L).toInt(),
                blendedSongIds = ((existing.get("blended_song_ids") ?: existing.get("blendedSongIds")) as? List<*>)
                    ?.filterIsInstance<String>().orEmpty(),
                dateKey = todayKey
            )
        }

        val myTopArtists = ((myDoc.get("top_artists") ?: myDoc.get("topArtists")) as? List<*>)
            ?.filterIsInstance<String>().orEmpty().toSet()
        val friendDoc = db.collection("users").document(friend.id).get().await()
        val friendTopArtists = ((friendDoc.get("top_artists") ?: friendDoc.get("topArtists")) as? List<*>)
            ?.filterIsInstance<String>().orEmpty().toSet()

        val commonArtists = myTopArtists.intersect(friendTopArtists)
        val totalUnique = (myTopArtists + friendTopArtists).size.coerceAtLeast(1)
        val matchPercent = (((commonArtists.size.toDouble() / totalUnique) * 60) + 40).toInt().coerceIn(40, 99)

        val myRecentSongs = ((myDoc.get("recent_song_ids") ?: myDoc.get("recentSongIds")) as? List<*>)
            ?.filterIsInstance<String>().orEmpty()
        val friendRecentSongs = ((friendDoc.get("recent_song_ids") ?: friendDoc.get("recentSongIds")) as? List<*>)
            ?.filterIsInstance<String>().orEmpty()
        val blendedSongs = myRecentSongs.zip(friendRecentSongs)
            .flatMap { listOf(it.first, it.second) }
            .distinct()
            .take(20)

        val payload = mapOf(
            "member_ids" to listOf(myUid, friend.id),
            "match_percent" to matchPercent,
            "blended_song_ids" to blendedSongs,
            "date_key" to todayKey,
            "updated_at" to FieldValue.serverTimestamp()
        )
        blendRef.set(payload, SetOptions.merge()).await()

        BlendSession(
            id = pairId,
            memberIds = listOf(myUid, friend.id),
            matchPercent = matchPercent,
            blendedSongIds = blendedSongs,
            dateKey = todayKey
        )
    }

    /** Số bài đã nghe hợp lệ của mình, dùng để hiển thị trạng thái dữ liệu khi chưa tạo được Blend. */
    suspend fun getMyListenedTrackCount(): Result<Int> = runCatching {
        val myUid = currentUid ?: return@runCatching 0
        val doc = db.collection("users").document(myUid).get().await()
        (doc.getLong("listened_track_count") ?: doc.getLong("listenedTrackCount") ?: 0L).toInt()
    }

    // ==================== 2. LIVE JAM (4-6 NGƯỜI, ĐỒNG BỘ LỆCH 1-2S) ====================

    suspend fun createLiveJamRoom(
        initialTrackId: String = "",
        initialTrackTitle: String = "",
        initialTrackArtist: String = ""
    ): Result<LiveJamRoom> = runCatching {
        val myUid = currentUid ?: throw LocalizedSocialException(
            messageRes = R.string.social_err_not_signed_in,
            fallbackMessage = "Chưa đăng nhập"
        )
        val roomRef = db.collection("listening_rooms").document()
        val now = System.currentTimeMillis()
        val room = LiveJamRoom(
            roomId = roomRef.id,
            hostId = myUid,
            memberIds = listOf(myUid),
            maxMembers = 6,
            trackId = initialTrackId,
            trackTitle = initialTrackTitle,
            trackArtist = initialTrackArtist,
            isPlaying = initialTrackId.isNotBlank(),
            positionMs = 0L,
            updatedAtMs = now
        )
        roomRef.set(
            mapOf(
                "host_id" to room.hostId,
                "member_ids" to room.memberIds,
                "max_members" to 6,
                "track_id" to room.trackId,
                "track_title" to room.trackTitle,
                "track_artist" to room.trackArtist,
                "is_playing" to room.isPlaying,
                "position_ms" to room.positionMs,
                "updated_at_ms" to now
            )
        ).await()
        room
    }

    suspend fun joinLiveJamRoom(roomId: String): Result<Unit> = runCatching {
        val myUid = currentUid ?: throw LocalizedSocialException(
            messageRes = R.string.social_err_not_signed_in,
            fallbackMessage = "Chưa đăng nhập"
        )
        val roomRef = db.collection("listening_rooms").document(roomId)
        db.runTransaction { tx ->
            val snap = tx.get(roomRef)
            if (!snap.exists()) {
                throw IllegalStateException("Không tìm thấy phòng Live Jam này.")
            }
            val members = ((snap.get("member_ids") ?: snap.get("memberIds")) as? List<*>)
                ?.filterIsInstance<String>().orEmpty()
            val max = (snap.getLong("max_members") ?: snap.getLong("maxMembers") ?: 6L).toInt()
            if (myUid !in members) {
                if (members.size >= max) {
                    throw LocalizedSocialException(
                        messageRes = R.string.social_err_live_jam_full,
                        formatArgs = listOf(max),
                        fallbackMessage = "Phòng Live Jam đã đạt tối đa $max người."
                    )
                }
                tx.update(
                    roomRef,
                    "member_ids", members + myUid,
                    "updated_at_ms", System.currentTimeMillis()
                )
            }
            null
        }.await()
        Unit
    }

    /** Tìm ngẫu nhiên một phòng còn chỗ trống (chưa có mình, còn mới). Trả về null nếu không có. */
    suspend fun findRandomOpenLiveJamRoomId(): Result<String?> = runCatching {
        val myUid = currentUid ?: throw LocalizedSocialException(
            messageRes = R.string.social_err_not_signed_in,
            fallbackMessage = "Chưa đăng nhập"
        )
        val since = System.currentTimeMillis() - LIVE_JAM_STALE_MS
        val snaps = db.collection("listening_rooms")
            .whereGreaterThan("updated_at_ms", since)
            .orderBy("updated_at_ms", Query.Direction.DESCENDING)
            .limit(30)
            .get()
            .await()
        snaps.documents.filter { doc ->
            val members = ((doc.get("member_ids") ?: doc.get("memberIds")) as? List<*>)
                ?.filterIsInstance<String>().orEmpty()
            val max = (doc.getLong("max_members") ?: doc.getLong("maxMembers") ?: 6L).toInt()
            myUid !in members && members.size < max
        }.randomOrNull()?.id
    }

    /** Rời phòng: xóa mình khỏi danh sách, chuyển chủ phòng nếu cần, xóa phòng nếu không còn ai. */
    suspend fun leaveLiveJamRoom(roomId: String): Result<Unit> = runCatching {
        val myUid = currentUid ?: return@runCatching
        val roomRef = db.collection("listening_rooms").document(roomId)
        db.runTransaction { tx ->
            val snap = tx.get(roomRef)
            if (!snap.exists()) return@runTransaction null
            val members = ((snap.get("member_ids") ?: snap.get("memberIds")) as? List<*>)
                ?.filterIsInstance<String>().orEmpty()
            if (myUid !in members) return@runTransaction null
            val remaining = members - myUid
            if (remaining.isEmpty()) {
                tx.delete(roomRef)
            } else {
                val updates = mutableMapOf<String, Any>(
                    "member_ids" to remaining,
                    "updated_at_ms" to System.currentTimeMillis()
                )
                val currentHost = snap.getString("host_id") ?: snap.getString("hostId")
                if (currentHost == myUid) updates["host_id"] = remaining.first()
                tx.update(roomRef, updates)
            }
            null
        }.await()
        Unit
    }

    suspend fun syncLiveJamPlayback(
        roomId: String,
        trackId: String,
        trackTitle: String,
        trackArtist: String,
        isPlaying: Boolean,
        positionMs: Long
    ): Result<Unit> = runCatching {
        db.collection("listening_rooms").document(roomId).update(
            mapOf(
                "track_id" to trackId,
                "track_title" to trackTitle,
                "track_artist" to trackArtist,
                "is_playing" to isPlaying,
                "position_ms" to positionMs,
                "updated_at_ms" to System.currentTimeMillis()
            )
        ).await()
        Unit
    }

    suspend fun sendLiveJamReaction(roomId: String, emoji: String): Result<Unit> = runCatching {
        val myUid = currentUid ?: return@runCatching
        db.collection("listening_rooms").document(roomId).update(
            mapOf(
                "last_reaction_emoji" to emoji,
                "last_reaction_from" to myUid,
                "reaction_at_ms" to System.currentTimeMillis()
            )
        ).await()
        Unit
    }

    fun observeLiveJamRoom(roomId: String): Flow<LiveJamRoom?> = callbackFlow {
        val reg = db.collection("listening_rooms").document(roomId)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    android.util.Log.e("SocialCollabRepo", "Observe live jam room failed", error)
                }
                if (snap == null || !snap.exists()) {
                    trySend(null)
                    return@addSnapshotListener
                }
                trySend(
                    LiveJamRoom(
                        roomId = snap.id,
                        hostId = snap.getString("host_id") ?: snap.getString("hostId").orEmpty(),
                        memberIds = ((snap.get("member_ids") ?: snap.get("memberIds")) as? List<*>)
                            ?.filterIsInstance<String>().orEmpty(),
                        maxMembers = (snap.getLong("max_members") ?: snap.getLong("maxMembers") ?: 6L).toInt(),
                        trackId = snap.getString("track_id") ?: snap.getString("trackId").orEmpty(),
                        trackTitle = snap.getString("track_title") ?: snap.getString("trackTitle").orEmpty(),
                        trackArtist = snap.getString("track_artist") ?: snap.getString("trackArtist").orEmpty(),
                        isPlaying = snap.getBoolean("is_playing") ?: snap.getBoolean("isPlaying") ?: false,
                        positionMs = snap.getLong("position_ms") ?: snap.getLong("positionMs") ?: 0L,
                        updatedAtMs = snap.getLong("updated_at_ms") ?: snap.getLong("updatedAtMs") ?: System.currentTimeMillis(),
                        lastReactionEmoji = snap.getString("last_reaction_emoji") ?: snap.getString("lastReactionEmoji"),
                        lastReactionFrom = snap.getString("last_reaction_from") ?: snap.getString("lastReactionFrom")
                    )
                )
            }
        awaitClose { reg.remove() }
    }

    // ==================== 3. PLAYLIST CỘNG TÁC (CHỦ / BIÊN TẬP / CHỈ XEM) ====================

    suspend fun setCollaboratorRole(
        playlistId: String,
        targetUid: String,
        role: CollaboratorRole
    ): Result<Unit> = runCatching {
        val myUid = currentUid ?: throw LocalizedSocialException(
            messageRes = R.string.social_err_not_signed_in,
            fallbackMessage = "Chưa đăng nhập"
        )
        val ref = db.collection("playlists").document(playlistId)
        val snap = ref.get().await()
        val ownerId = snap.getString("owner_id") ?: snap.getString("ownerId")
        if (ownerId != myUid) {
            throw LocalizedSocialException(
                messageRes = R.string.social_err_owner_only_roles,
                fallbackMessage = "Chỉ Chủ playlist mới được phân quyền."
            )
        }

        ref.set(
            mapOf(
                "members" to mapOf(targetUid to role.name),
                "collaborator_ids" to FieldValue.arrayUnion(targetUid)
            ),
            SetOptions.merge()
        ).await()
    }

    suspend fun addTrackToCollaborativePlaylist(playlistId: String, songId: String): Result<Unit> = runCatching {
        val myUid = currentUid ?: throw LocalizedSocialException(
            messageRes = R.string.social_err_not_signed_in,
            fallbackMessage = "Chưa đăng nhập"
        )
        val ref = db.collection("playlists").document(playlistId)
        val snap = ref.get().await()
        val ownerId = (snap.getString("owner_id") ?: snap.getString("ownerId")).orEmpty()
        val membersMap = snap.get("members") as? Map<*, *>
        if (myUid != ownerId && membersMap?.containsKey(myUid) != true) {
            throw LocalizedSocialException(
                messageRes = R.string.social_err_not_collaborator,
                fallbackMessage = "Bạn không phải cộng tác viên của playlist này."
            )
        }
        ref.update("song_ids", FieldValue.arrayUnion(songId)).await()
    }
}

private const val LIVE_JAM_STALE_MS = 6 * 60 * 60 * 1000L
