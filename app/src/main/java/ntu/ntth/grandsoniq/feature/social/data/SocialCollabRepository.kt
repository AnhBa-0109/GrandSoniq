package ntu.ntth.grandsoniq.feature.social.data

import ntu.ntth.grandsoniq.core.network.toSongSafe
import ntu.ntth.grandsoniq.core.model.Song

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.tasks.await
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.network.FirestoreSchema
import ntu.ntth.grandsoniq.core.notifications.PushNavigationRequest
import ntu.ntth.grandsoniq.core.notifications.PushNotificationCategory
import ntu.ntth.grandsoniq.core.notifications.UserNotificationRepository
import ntu.ntth.grandsoniq.navigation.AppDestination
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal class SocialCollabRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val userNotificationRepository: UserNotificationRepository? = null,
    private val appLocaleManager: AppLocaleManager? = null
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
        val pair = listOf(myUid, friend.id).sorted().joinToString("_")
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        // Blend hôm nay đã có trong bộ nhớ đệm thì trả về ngay, không chờ mạng
        val cached = runCatching { db.collection("blends").document(pair).get(Source.CACHE).await() }.getOrNull()
        if (cached != null && cached.getString("date_key") == today && cached.get("song_owners") != null) {
            return@runCatching BlendSession(
                id = pair,
                memberIds = listOf(myUid, friend.id),
                matchPercent = (cached.getLong("match_percent") ?: 75L).toInt(),
                blendedSongIds = (cached.get("blended_song_ids") as? List<*>)?.filterIsInstance<String>().orEmpty(),
                dateKey = today,
                commonArtists = (cached.get("common_artists") as? List<*>)?.filterIsInstance<String>().orEmpty(),
                songOwners = (cached.get("song_owners") as? Map<*, *>)
                    ?.entries?.associate { it.key.toString() to it.value.toString() }.orEmpty()
            )
        }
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

        if (existing.exists() && (existing.getString("date_key") ?: existing.getString("dateKey")) == todayKey && existing.get("song_owners") != null) {
            return@runCatching BlendSession(
                id = pairId,
                memberIds = listOf(myUid, friend.id),
                matchPercent = (existing.getLong("match_percent") ?: existing.getLong("matchPercent") ?: 75L).toInt(),
                blendedSongIds = ((existing.get("blended_song_ids") ?: existing.get("blendedSongIds")) as? List<*>)
                    ?.filterIsInstance<String>().orEmpty(),
                dateKey = todayKey,
                commonArtists = (existing.get("common_artists") as? List<*>)?.filterIsInstance<String>().orEmpty(),
                songOwners = (existing.get("song_owners") as? Map<*, *>)
                    ?.entries?.associate { it.key.toString() to it.value.toString() }.orEmpty()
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

        val songOwners = blendedSongs.associateWith { id ->
            when {
                id in myRecentSongs && id in friendRecentSongs -> "both"
                id in myRecentSongs -> myUid
                else -> friend.id
            }
        }

        val payload = mapOf(
            "common_artists" to commonArtists.take(3),
            "song_owners" to songOwners,
            "member_ids" to listOf(myUid, friend.id),
            "match_percent" to matchPercent,
            "blended_song_ids" to blendedSongs,
            "date_key" to todayKey,
            "updated_at" to FieldValue.serverTimestamp()
        )
        blendRef.set(payload).await()

        BlendSession(
            id = pairId,
            memberIds = listOf(myUid, friend.id),
            matchPercent = matchPercent,
            blendedSongIds = blendedSongs,
            dateKey = todayKey,
            commonArtists = commonArtists.take(3),
            songOwners = songOwners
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
        initialTrackArtist: String = "",
        title: String = "",
        discoverable: Boolean = true,
        initialIsPlaying: Boolean = true,
        initialPositionMs: Long = 0L,
        initialQueue: List<LiveJamTrack> = emptyList()
    ): Result<LiveJamRoom> = runCatching {
        val myUid = currentUid ?: throw LocalizedSocialException(
            messageRes = R.string.social_err_not_signed_in,
            fallbackMessage = "Chưa đăng nhập"
        )
        val hostName = resolveActorNameOrNull(myUid).orEmpty()
        val cleanTitle = validateLiveJamTitle(title)
        val playRequested = initialTrackId.isNotBlank() && initialIsPlaying
        val queue = initialQueue.filter { it.id.isNotBlank() && it.id != initialTrackId }
            .distinctBy { it.id }.take(50).map { it.copy(addedBy = myUid, voters = emptyList()) }
        val startMs = if (initialTrackId.isBlank()) 0L else initialPositionMs.coerceAtLeast(0L)
        val data = mapOf(
            "title" to cleanTitle,
            "host_id" to myUid,
            "member_count" to 1,
            "queue_revision" to 0L,
            "is_active" to true,
            "max_members" to 6,
            "track_id" to initialTrackId,
            "track_title" to initialTrackTitle,
            "track_artist" to initialTrackArtist,
            "is_playing" to false,
            "play_requested" to playRequested,
            "position_ms" to startMs,
            "active_at_ms" to serverNowMs(),
            "last_seen" to mapOf(myUid to FieldValue.serverTimestamp()),
            "updated_at_server" to FieldValue.serverTimestamp(),
            "is_discoverable" to discoverable
        )
        // Mã phòng cũng là ID tài liệu; trùng mã thì sinh mã khác, không ghi đè phòng của người khác
        repeat(ROOM_CODE_ATTEMPTS) {
            val code = LiveJamRoomCode.generate(hostName)
            val roomRef = db.collection("listening_rooms").document(code)
            val created = db.runTransaction { tx ->
                if (tx.get(roomRef).exists()) {
                    false
                } else {
                    tx.set(roomRef, data)
                    tx.set(memberRef(code, myUid), memberData(code, myUid))
                    queue.forEachIndexed { index, track ->
                        tx.set(queueRef(code, track.id), queueData(code, track, index + 1L))
                    }
                    true
                }
            }.await()
            if (created) {
                return@runCatching LiveJamRoom(
                    roomId = code,
                    hostId = myUid,
                    memberIds = listOf(myUid),
                    maxMembers = 6,
                    trackId = initialTrackId,
                    trackTitle = initialTrackTitle,
                    trackArtist = initialTrackArtist,
                    isPlaying = false,
                    playRequested = playRequested,
                    queue = queue,
                    positionMs = startMs,
                    title = cleanTitle
                )
            }
        }
        error("Không tạo được mã phòng, vui lòng thử lại.")
    }

    private fun members(roomId: String) =
        db.collection("room_members").whereEqualTo("room_id", roomId)

    private fun memberRef(roomId: String, uid: String) =
        db.collection("room_members").document("${roomId}__${uid}")

    private fun memberData(roomId: String, uid: String) = mapOf(
        "room_id" to roomId,
        "user_id" to uid,
        "joined_at" to FieldValue.serverTimestamp(),
        "last_seen" to FieldValue.serverTimestamp()
    )

    suspend fun isLiveJamMember(roomId: String): Result<Boolean> = runCatching {
        val uid = currentUid ?: return@runCatching false
        val room = db.collection("listening_rooms").document(roomId).get(Source.SERVER).await()
        room.isOpenLiveJamRoom() && memberRef(roomId, uid).get(Source.SERVER).await().exists()
    }

    suspend fun joinLiveJamRoom(roomId: String): Result<Unit> = runCatching {
        val uid = currentUid ?: error("Chưa đăng nhập")
        val room = db.collection("listening_rooms").document(roomId)
        val member = memberRef(roomId, uid)
        db.runTransaction { tx ->
            val snapshot = tx.get(room)
            check(snapshot.isOpenLiveJamRoom()) { "Phòng Live Jam không còn mở." }
            if (!tx.get(member).exists()) {
                val max = (snapshot.getLong("max_members") ?: 6L).toInt()
                if ((snapshot.getLong("member_count") ?: 0L) >= max) {
                    throw LocalizedSocialException(
                        messageRes = R.string.social_err_live_jam_full,
                        formatArgs = listOf(max),
                        fallbackMessage = "Phòng Live Jam đã đạt tối đa $max người."
                    )
                }
                tx.set(member, memberData(roomId, uid))
                tx.update(room, "member_count", FieldValue.increment(1), "member_change_uid", uid)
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
        syncServerClock()
        val since = serverNowMs() - LIVE_JAM_ACTIVE_WINDOW_MS
        val snaps = db.collection("listening_rooms")
            .whereGreaterThan("active_at_ms", since)
            .orderBy("active_at_ms", Query.Direction.DESCENDING)
            .limit(30)
            .get(Source.SERVER)
            .await()
        snaps.documents.shuffled().firstOrNull { doc ->
            val count = doc.getLong("member_count") ?: 0L
            val max = doc.getLong("max_members") ?: 6L
            doc.getBoolean("is_discoverable") != false &&
                doc.isOpenLiveJamRoom() && count in 1L until max &&
                !memberRef(doc.id, myUid).get(Source.SERVER).await().exists()
        }?.id
    }

    suspend fun leaveLiveJamRoom(roomId: String, newHostId: String? = null): Result<Unit> = runCatching {
        val uid = currentUid ?: return@runCatching
        val room = db.collection("listening_rooms").document(roomId)
        val member = memberRef(roomId, uid)
        db.runTransaction { tx ->
            val snap = tx.get(room)
            if (!snap.exists() || !tx.get(member).exists()) return@runTransaction null
            val isHost = snap.getString("host_id") == uid
            val successor = newHostId?.takeIf { it != uid }
            if (isHost && (successor == null || !tx.get(memberRef(roomId, successor)).exists())) {
                tx.delete(room)
            } else {
                val updates = mutableMapOf<String, Any>(
                    "member_count" to FieldValue.increment(-1),
                    "member_change_uid" to uid
                )
                if (isHost) {
                    updates["host_id"] = requireNotNull(successor)
                    updates["last_seen"] = mapOf(successor to FieldValue.serverTimestamp())
                    updates["active_at_ms"] = serverNowMs()
                    updates["is_playing"] = false
                    updates["play_requested"] = false
                }
                tx.delete(member)
                tx.update(room, updates)
            }
            null
        }.await()
        Unit
    }

    private fun serverNowMs(): Long = System.currentTimeMillis() + clockOffsetMs

    private fun DocumentSnapshot.hostHeartbeatMs(): Long? {
        val host = getString("host_id") ?: getString("hostId")
        val seen = (get("last_seen") as? Map<*, *>)?.get(host) as? Timestamp
        return seen?.toDate()?.time ?: getTimestamp("created_at")?.toDate()?.time
    }

    private fun DocumentSnapshot.hasExpiredHost(nowMs: Long): Boolean =
        hostHeartbeatMs()?.let { nowMs - it >= LIVE_JAM_HOST_TIMEOUT_MS } ?: false

    private fun DocumentSnapshot.isOpenLiveJamRoom() =
        exists() && getLong("member_count") != null && getBoolean("is_active") != false &&
            !hasExpiredHost(serverNowMs())

    suspend fun heartbeatLiveJam(roomId: String): Result<Unit> = runCatching {
        val uid = currentUid ?: return@runCatching
        val room = db.collection("listening_rooms").document(roomId)
        val member = memberRef(roomId, uid)
        val shouldCheckStaleMembers = db.runTransaction { tx ->
            val snap = tx.get(room)
            if (!snap.isOpenLiveJamRoom() || !tx.get(member).exists()) return@runTransaction false
            val host = snap.getString("host_id") == uid
            if (host) {
                tx.update(room, "last_seen.$uid", FieldValue.serverTimestamp(), "active_at_ms", serverNowMs())
            } else {
                tx.update(member, "last_seen", FieldValue.serverTimestamp())
            }
            host && (snap.getLong("member_count") ?: 0L) > 1L
        }.await()
        if (shouldCheckStaleMembers) {
            val cutoff = serverNowMs() - LIVE_JAM_MEMBER_TIMEOUT_MS
            val stale = members(roomId).get(Source.SERVER).await().documents.firstOrNull { doc ->
                doc.getString("user_id") != uid &&
                    (doc.getTimestamp("last_seen")?.toDate()?.time ?: Long.MAX_VALUE) < cutoff
            }
            stale?.getString("user_id")?.let { removeLiveJamMember(roomId, it, cutoff).getOrThrow() }
        }
        Unit
    }

    /** Chủ phòng đóng phòng cho tất cả thành viên. */
    suspend fun closeLiveJamRoom(roomId: String): Result<Unit> = runCatching {
        val myUid = currentUid ?: return@runCatching
        val roomRef = db.collection("listening_rooms").document(roomId)
        db.runTransaction { tx ->
            val snap = tx.get(roomRef)
            val host = snap.getString("host_id") ?: snap.getString("hostId")
            if (snap.exists() && host == myUid) tx.delete(roomRef)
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
        positionMs: Long,
        requestPlay: Boolean = false,
        expectedRoom: LiveJamRoom? = null
    ): Result<Unit> = runCatching {
        val uid = currentUid ?: return@runCatching
        val ref = db.collection("listening_rooms").document(roomId)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            val currentTrack = snap.getString("track_id").orEmpty()
            if (snap.getString("host_id") != uid || (currentTrack.isNotEmpty() && currentTrack != trackId)) {
                return@runTransaction null
            }
            if (expectedRoom != null && (
                (snap.getBoolean("play_requested") == true) != expectedRoom.playRequested ||
                (snap.getBoolean("is_playing") == true) != expectedRoom.isPlaying
            )) return@runTransaction null
            tx.update(
                ref,
                mapOf(
                    "track_id" to trackId,
                    "track_title" to trackTitle,
                    "track_artist" to trackArtist,
                    "is_playing" to isPlaying,
                    "play_requested" to requestPlay,
                    "position_ms" to positionMs,
                    "updated_at_server" to FieldValue.serverTimestamp()
                )
            )
            null
        }.await()
        Unit
    }

    suspend fun sendLiveJamReaction(roomId: String, emoji: String): Result<Unit> = runCatching {
        val myUid = currentUid ?: return@runCatching
        db.collection("listening_rooms").document(roomId).update(
            mapOf(
                "last_reaction_emoji" to emoji,
                "last_reaction_from" to myUid,
                "reaction_counts.$emoji" to FieldValue.increment(1),
                "reaction_at_ms" to System.currentTimeMillis()
            )
        ).await()
        Unit
    }

    // ---- Giờ server: bù lệch đồng hồ giữa các máy ----
    @Volatile private var clockOffsetMs = 0L

    suspend fun syncServerClock() {
        val uid = currentUid ?: return
        runCatching {
            val ref = db.collection("users").document(uid)
            val start = System.currentTimeMillis()
            ref.set(mapOf("clock_ping" to FieldValue.serverTimestamp()), SetOptions.merge()).await()
            val end = System.currentTimeMillis()
            val server = ref.get(com.google.firebase.firestore.Source.SERVER).await()
                .getTimestamp("clock_ping")?.toDate()?.time
            if (server != null) clockOffsetMs = server - (start + end) / 2
        }.onFailure { android.util.Log.w("SocialCollabRepo", "Clock sync failed", it) }
    }

    suspend fun loadSuggestedJamSongs(): Result<List<Song>> = runCatching {
        db.collection("songs").whereEqualTo("moderation_status", "approved").limit(30).get().await()
            .documents.mapNotNull { it.toSongSafe()?.takeIf { song -> song.isPubliclyApproved } }
    }

    /** Mã bài kèm chữ để tìm (tên bài, nghệ sĩ). Đọc tối đa 500 bài. */
    suspend fun loadSongSearchIndex(): Result<List<Pair<String, String>>> = runCatching {
        db.collection("songs").whereEqualTo("moderation_status", "approved").limit(500).get().await().documents.map { doc ->
            doc.id to listOf("title", "artist_name", "artistName", "artist")
                .mapNotNull { doc.get(it) as? String }
                .joinToString(" ")
        }
    }

    // ---- Hàng chờ chung ----
    private data class QueueEntry(val position: Long, val track: LiveJamTrack)

    private fun queueRows(roomId: String) =
        db.collection("room_queue").whereEqualTo("room_id", roomId)

    private fun queueRef(roomId: String, songId: String) =
        db.collection("room_queue").document("${roomId}__${songId}")

    private fun parseQueue(rows: List<DocumentSnapshot>): List<QueueEntry> = rows.mapNotNull { row ->
        val id = row.getString("song_id") ?: return@mapNotNull null
        val position = row.getLong("position") ?: return@mapNotNull null
        if (position < 1L) return@mapNotNull null
        QueueEntry(
            position,
            LiveJamTrack(
                id, row.getString("song_title").orEmpty(), row.getString("artist_name").orEmpty(),
                row.getLong("duration_ms") ?: 0L, row.getString("added_by").orEmpty(),
                (row.get("voters") as? List<*>)?.filterIsInstance<String>().orEmpty()
            )
        )
    }.sortedWith(compareBy({ it.position }, { it.track.id }))

    private fun queueData(roomId: String, track: LiveJamTrack, position: Long) = mapOf(
        "room_id" to roomId,
        "position" to position,
        "song_id" to track.id,
        "added_by" to track.addedBy,
        "added_at" to FieldValue.serverTimestamp(),
        "song_title" to track.title,
        "artist_name" to track.artist,
        "duration_ms" to track.durationMs,
        "voters" to track.voters
    )

    // Android Firestore transactions cannot read queries. Validate the query result
    // against the room revision inside the transaction before editing the queue.
    private suspend fun editQueue(
        roomId: String,
        change: (Transaction, DocumentSnapshot, List<QueueEntry>, String, Boolean) -> Map<String, Any>?
    ): Result<Unit> = runCatching {
        val uid = currentUid ?: error("Chưa đăng nhập")
        val room = db.collection("listening_rooms").document(roomId)
        repeat(5) {
            val before = room.get(Source.SERVER).await()
            check(before.isOpenLiveJamRoom())
            val revision = before.getLong("queue_revision") ?: 0L
            val entries = parseQueue(queueRows(roomId).get(Source.SERVER).await().documents)
            val completed = db.runTransaction { tx ->
                val snap = tx.get(room)
                check(snap.isOpenLiveJamRoom())
                if (revision != (snap.getLong("queue_revision") ?: 0L)) return@runTransaction false
                check(tx.get(memberRef(roomId, uid)).exists())
                val roomUpdates = change(tx, snap, entries, uid, snap.getString("host_id") == uid)
                if (roomUpdates != null) {
                    tx.update(room, roomUpdates + ("queue_revision" to FieldValue.increment(1)))
                }
                true
            }.await()
            if (completed) return@runCatching
        }
        error("Hàng chờ vừa thay đổi. Vui lòng thử lại.")
    }

    suspend fun addToLiveJamQueue(roomId: String, track: LiveJamTrack) =
        editQueue(roomId) { tx, room, queue, uid, isHost ->
            check(isHost || room.getBoolean("allow_add") != false)
            if (room.getString("track_id") == track.id || queue.any { it.track.id == track.id }) {
                null
            } else {
                check(queue.size < 50)
                val position = (queue.lastOrNull()?.position ?: 0L) + 1
                tx.set(queueRef(roomId, track.id), queueData(roomId, track.copy(addedBy = uid, voters = emptyList()), position))
                emptyMap()
            }
        }

    suspend fun voteLiveJamTrack(roomId: String, trackId: String) =
        editQueue(roomId) { tx, _, queue, uid, _ ->
            val track = queue.firstOrNull { it.track.id == trackId }?.track
            if (track == null) null else {
                val vote = if (uid in track.voters) FieldValue.arrayRemove(uid) else FieldValue.arrayUnion(uid)
                tx.update(queueRef(roomId, trackId), "voters", vote)
                emptyMap()
            }
        }

    suspend fun moveLiveJamTrack(roomId: String, trackId: String, delta: Int) =
        editQueue(roomId) { tx, room, queue, _, isHost ->
            check(isHost || room.getBoolean("allow_reorder") == true)
            val from = queue.indexOfFirst { it.track.id == trackId }
            val to = from + delta
            if (from < 0 || to !in queue.indices || from == to) null else {
                val moved = queue.toMutableList().apply { add(to, removeAt(from)) }
                moved.forEachIndexed { index, entry ->
                    if (entry.position != queue[index].position) {
                        tx.update(queueRef(roomId, entry.track.id), "position", queue[index].position)
                    }
                }
                emptyMap()
            }
        }

    suspend fun removeLiveJamTrack(roomId: String, trackId: String) =
        editQueue(roomId) { tx, _, queue, uid, isHost ->
            val track = queue.firstOrNull { it.track.id == trackId }?.track
            if (track == null || (!isHost && track.addedBy != uid)) null else {
                tx.delete(queueRef(roomId, trackId))
                emptyMap()
            }
        }

    /** Chuyển bài: bài host chọn, nếu không thì bài nhiều phiếu nhất (bằng phiếu lấy bài đứng trước). */
    suspend fun playNextLiveJamTrack(roomId: String, fromTrackId: String, pickId: String?) =
        editQueue(roomId) { tx, room, queue, _, isHost ->
            val canSkip = isHost || (pickId == null && room.getBoolean("allow_skip") == true)
            val next = if (pickId != null) queue.firstOrNull { it.track.id == pickId }?.track
                else queue.maxByOrNull { it.track.voters.size }?.track
            if (!canSkip || room.getString("track_id").orEmpty() != fromTrackId || next == null) {
                null
            } else {
                tx.delete(queueRef(roomId, next.id))
                mapOf(
                    "track_id" to next.id,
                    "track_title" to next.title,
                    "track_artist" to next.artist,
                    "is_playing" to false,
                    "play_requested" to true,
                    "position_ms" to 0L,
                    "updated_at_server" to FieldValue.serverTimestamp()
                )
            }
        }

    suspend fun setLiveJamPermission(roomId: String, field: String, value: Boolean): Result<Unit> = runCatching {
        db.collection("listening_rooms").document(roomId).update(field, value).await()
        Unit
    }

    private fun observeRows(query: Query, requireServerSnapshot: Boolean): Flow<List<DocumentSnapshot>> =
        callbackFlow {
            val registration = query.addSnapshotListener(MetadataChanges.INCLUDE) { snap, error ->
                if (error != null) close(error)
                else if (snap != null && !snap.metadata.hasPendingWrites() &&
                    (!requireServerSnapshot || !snap.metadata.isFromCache)
                ) trySend(snap.documents)
            }
            awaitClose { registration.remove() }
        }

    fun observeLiveJamRoom(roomId: String, requireServerSnapshot: Boolean = false): Flow<LiveJamRoom?> {
        val room = callbackFlow<DocumentSnapshot> {
            val registration = db.collection("listening_rooms").document(roomId)
                .addSnapshotListener(MetadataChanges.INCLUDE) { snap, error ->
                    if (error != null) close(error)
                    else if (snap != null && !snap.metadata.hasPendingWrites() &&
                        (!requireServerSnapshot || !snap.metadata.isFromCache)
                    ) trySend(snap)
                }
            awaitClose { registration.remove() }
        }
        return combine(
            room, observeRows(members(roomId), requireServerSnapshot),
            observeRows(queueRows(roomId), requireServerSnapshot)
        ) { snap, memberDocs, queueDocs ->
            if (!snap.isOpenLiveJamRoom()) null else {
                LiveJamRoom(
                    roomId = snap.id,
                    title = snap.getString("title").orEmpty(),
                    reactionCounts = (snap.get("reaction_counts") as? Map<*, *>)
                        ?.mapNotNull { (k, v) -> (k as? String)?.let { it to ((v as? Number)?.toInt() ?: 0) } }
                        ?.toMap().orEmpty(),
                    queue = parseQueue(queueDocs).map { it.track },
                    allowAdd = snap.getBoolean("allow_add") ?: true,
                    allowReorder = snap.getBoolean("allow_reorder") ?: false,
                    allowSkip = snap.getBoolean("allow_skip") ?: false,
                    hostId = snap.getString("host_id") ?: snap.getString("hostId").orEmpty(),
                    memberIds = memberDocs.sortedBy { it.getTimestamp("joined_at") }
                        .mapNotNull { it.getString("user_id") },
                    maxMembers = (snap.getLong("max_members") ?: snap.getLong("maxMembers") ?: 6L).toInt(),
                    trackId = snap.getString("track_id") ?: snap.getString("current_song_id")
                        ?: snap.getString("trackId").orEmpty(),
                    trackTitle = snap.getString("track_title") ?: snap.getString("trackTitle").orEmpty(),
                    trackArtist = snap.getString("track_artist") ?: snap.getString("trackArtist").orEmpty(),
                    isPlaying = snap.getBoolean("is_playing") ?: snap.getBoolean("isPlaying") ?: false,
                    playRequested = snap.getBoolean("play_requested") == true,
                    hostLastSeenMs = snap.hostHeartbeatMs()?.minus(clockOffsetMs),
                    positionMs = snap.getLong("position_ms") ?: snap.getLong("positionMs") ?: 0L,
                    updatedAtMs = snap.getTimestamp("updated_at_server")?.toDate()?.time?.minus(clockOffsetMs)
                        ?: snap.getLong("updated_at_ms") ?: snap.getLong("updatedAtMs") ?: System.currentTimeMillis(),
                    lastReactionEmoji = snap.getString("last_reaction_emoji") ?: snap.getString("lastReactionEmoji"),
                    lastReactionFrom = snap.getString("last_reaction_from") ?: snap.getString("lastReactionFrom")
                )
            }
        }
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
        if (targetUid != myUid) {
            runCatching {
                val actorName = resolveActorName(myUid)
                val playlistTitle = (snap.getString("name") ?: "").trim().ifBlank { "Playlist" }
                userNotificationRepository?.recordNotification(
                    uid = targetUid,
                    request = PushNavigationRequest(
                        notificationId = "collab_role_${playlistId}_$targetUid",
                        category = PushNotificationCategory.SOCIAL,
                        title = appLocaleManager?.getString(R.string.notif_collab_added_title)
                            ?: "Bạn được mời cộng tác playlist",
                        body = appLocaleManager?.getString(R.string.notif_collab_added_body, actorName, playlistTitle)
                            ?: "$actorName đã mời bạn tham gia playlist \"$playlistTitle\".",
                        playlistId = playlistId,
                        actorUid = myUid,
                        targetRoute = AppDestination.PlaylistDetail.createRoute(playlistId, isCollabInvite = true)
                    ),
                    source = FirestoreSchema.NotificationSources.SOCIAL
                )
            }
        }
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
        if (ownerId.isNotBlank() && ownerId != myUid) {
            runCatching {
                val actorName = resolveActorName(myUid)
                val playlistTitle = (snap.getString("name") ?: "").trim().ifBlank { "Playlist" }
                val songTitle = runCatching {
                    db.collection("songs").document(songId).get().await().getString("title")?.trim()
                }.getOrNull().orEmpty().ifBlank { "Bài hát mới" }
                userNotificationRepository?.recordNotification(
                    uid = ownerId,
                    request = PushNavigationRequest(
                        notificationId = "collab_track_${playlistId}_${songId}_$myUid",
                        category = PushNotificationCategory.SOCIAL,
                        title = appLocaleManager?.getString(R.string.notif_collab_track_title, playlistTitle)
                            ?: "Playlist \"$playlistTitle\" có bài hát mới",
                        body = appLocaleManager?.getString(R.string.notif_collab_track_body, actorName, songTitle)
                            ?: "$actorName vừa thêm \"$songTitle\".",
                        playlistId = playlistId,
                        songId = songId,
                        actorUid = myUid
                    ),
                    source = FirestoreSchema.NotificationSources.SOCIAL
                )
            }
        }
    }

    suspend fun inviteFriendToLiveJam(roomId: String, targetUid: String): Result<Unit> = runCatching {
        val myUid = currentUid ?: throw LocalizedSocialException(
            messageRes = R.string.social_err_not_signed_in,
            fallbackMessage = "Chưa đăng nhập"
        )
        require(roomId.isNotBlank() && targetUid.isNotBlank() && targetUid != myUid)
        val actorName = resolveActorName(myUid)
        checkNotNull(userNotificationRepository).recordNotification(
            uid = targetUid,
            request = PushNavigationRequest(
                notificationId = "livejam_${roomId}_$myUid",
                category = PushNotificationCategory.SOCIAL,
                title = appLocaleManager?.getString(R.string.notif_live_jam_invite_title, actorName)
                    ?: "$actorName mời bạn tham gia Live Jam",
                body = appLocaleManager?.getString(R.string.notif_live_jam_invite_body)
                    ?: "Vào nghe nhạc trực tiếp cùng phòng ngay!",
                actorUid = myUid,
                targetRoute = "livejam/$roomId"
            ),
            source = FirestoreSchema.NotificationSources.SOCIAL
        ).getOrThrow()
        Unit
    }

    /** Chủ phòng đá thành viên ra khỏi phòng Live Jam. */
    suspend fun kickLiveJamMember(roomId: String, memberUid: String): Result<Unit> =
        removeLiveJamMember(roomId, memberUid)

    private suspend fun removeLiveJamMember(
        roomId: String,
        memberUid: String,
        staleBeforeMs: Long? = null
    ): Result<Unit> = runCatching {
        val uid = currentUid ?: error("Chưa đăng nhập")
        require(memberUid.isNotBlank() && memberUid != uid)
        val room = db.collection("listening_rooms").document(roomId)
        val member = memberRef(roomId, memberUid)
        db.runTransaction { tx ->
            val snap = tx.get(room)
            if (!snap.isOpenLiveJamRoom()) return@runTransaction null
            check(snap.getString("host_id") == uid)
            val person = tx.get(member)
            if (!person.exists() || (staleBeforeMs != null &&
                    (person.getTimestamp("last_seen")?.toDate()?.time ?: Long.MAX_VALUE) >= staleBeforeMs)
            ) return@runTransaction null
            tx.delete(member)
            tx.update(room, "member_count", FieldValue.increment(-1), "member_change_uid", memberUid)
            null
        }.await()
        Unit
    }

    private suspend fun resolveActorName(uid: String): String =
        resolveActorNameOrNull(uid)
            ?: appLocaleManager?.getString(R.string.notif_user_follow_fallback)
            ?: "Một người dùng"

    private suspend fun resolveActorNameOrNull(uid: String): String? {
        val authName = auth.currentUser?.displayName?.trim().orEmpty()
        if (authName.isNotEmpty()) return authName
        val doc = runCatching { db.collection("users").document(uid).get().await() }.getOrNull()
        return listOf("display_name", "name", "displayName", "username")
            .firstNotNullOfOrNull { key -> doc?.getString(key)?.trim()?.takeIf { it.isNotEmpty() } }
    }
}

private const val LIVE_JAM_ACTIVE_WINDOW_MS = 5 * 60 * 1000L
internal fun validateLiveJamTitle(title: String): String =
    title.trim().also { require(it.length in 1..40) { "Tên phòng phải có từ 1 đến 40 ký tự." } }

private const val LIVE_JAM_MEMBER_TIMEOUT_MS = 90 * 1000L
private const val ROOM_CODE_ATTEMPTS = 8
