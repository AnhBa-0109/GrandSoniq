package ntu.ntth.grandsoniq.feature.social.data

import ntu.ntth.grandsoniq.core.network.toSongSafe
import ntu.ntth.grandsoniq.core.model.Song

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.DocumentSnapshot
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
import kotlinx.coroutines.CancellationException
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
            "room_name" to cleanTitle,
            "host_id" to myUid,
            "member_count" to 1L,
            "queue_revision" to 0L,
            "is_active" to true,
            "current_song_id" to initialTrackId.ifBlank { null },
            "is_playing" to false,
            "play_requested" to playRequested,
            "position_ms" to startMs,
            "created_at" to FieldValue.serverTimestamp(),
            "updated_at" to FieldValue.serverTimestamp(),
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
                    maxMembers = LIVE_JAM_MAX_MEMBERS,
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
        val host = room.getString("host_id") ?: return@runCatching false
        room.getBoolean("is_active") == true &&
            isFreshLiveJamHost(memberRef(roomId, host).get(Source.SERVER).await().lastSeenMs()) &&
            (host == uid || memberRef(roomId, uid).get(Source.SERVER).await().exists())
    }

    suspend fun joinLiveJamRoom(roomId: String): Result<Unit> = runCatching {
        val uid = currentUid ?: error("Chưa đăng nhập")
        val room = db.collection("listening_rooms").document(roomId)
        val member = memberRef(roomId, uid)
        db.runTransaction { tx ->
            val snapshot = tx.get(room)
            val host = snapshot.getString("host_id")
            check(host != null && snapshot.getBoolean("is_active") == true)
            if (!tx.get(member).exists()) {
                val count = checkNotNull(snapshot.getLong("member_count")) { "Phòng Live Jam không còn mở." }
                if (count >= LIVE_JAM_MAX_MEMBERS) {
                    throw LocalizedSocialException(
                        messageRes = R.string.social_err_live_jam_full,
                        formatArgs = listOf(LIVE_JAM_MAX_MEMBERS),
                        fallbackMessage = "Phòng Live Jam đã đạt tối đa $LIVE_JAM_MAX_MEMBERS người."
                    )
                }
                tx.set(member, memberData(roomId, uid))
                updateMembershipCount(tx, room, uid, 1)
            }
            null
        }.await()
        Unit
    }

    suspend fun findRandomOpenLiveJamRoomId(): Result<String?> = runCatching {
        val uid = currentUid ?: error("Chưa đăng nhập")
        syncServerClock()
        val rooms = db.collection("listening_rooms").whereEqualTo("is_discoverable", true)
            .limit(30).get(Source.SERVER).await().documents
        rooms.shuffled().firstOrNull { room ->
            val host = room.getString("host_id")
            room.getBoolean("is_active") == true && host != null && host != uid &&
                (room.getLong("member_count") ?: 0L) in 1L until LIVE_JAM_MAX_MEMBERS.toLong() &&
                isFreshLiveJamHost(memberRef(room.id, host).get(Source.SERVER).await().lastSeenMs()) &&
                !memberRef(room.id, uid).get(Source.SERVER).await().exists()
        }?.id
    }

    suspend fun leaveLiveJamRoom(roomId: String, newHostId: String? = null): Result<Unit> = runCatching {
        val uid = currentUid ?: return@runCatching
        val room = db.collection("listening_rooms").document(roomId)
        val member = memberRef(roomId, uid)
        val closedRoom = db.runTransaction { tx ->
            val snapshot = tx.get(room)
            if (!snapshot.exists() || !tx.get(member).exists()) return@runTransaction false
            if (snapshot.getString("host_id") == uid) {
                val successor = newHostId?.takeIf { it != uid }?.let { tx.get(memberRef(roomId, it)) }
                if (successor?.exists() == true && isFreshLiveJamHost(successor.lastSeenMs())) {
                    tx.delete(member)
                    tx.update(room, mapOf(
                        "host_id" to newHostId,
                        "member_count" to FieldValue.increment(-1),
                        "member_change_uid" to uid,
                        "is_playing" to false,
                        "play_requested" to false,
                        "updated_at" to FieldValue.serverTimestamp()
                    ))
                } else {
                    tx.update(room, closedLiveJamFields())
                    return@runTransaction true
                }
            } else {
                tx.delete(member)
                updateMembershipCount(tx, room, uid, -1)
            }
            false
        }.await()
        if (closedRoom) purgeClosedLiveJamRoom(roomId).getOrThrow()
    }

    private fun updateMembershipCount(
        transaction: Transaction,
        room: com.google.firebase.firestore.DocumentReference,
        memberUid: String,
        delta: Long
    ) {
        transaction.update(room, "member_count", FieldValue.increment(delta), "member_change_uid", memberUid)
    }

    private fun serverNowMs(): Long = System.currentTimeMillis() + clockOffsetMs

    private fun DocumentSnapshot.lastSeenMs(): Long? = getTimestamp("last_seen")?.toDate()?.time

    private fun isFreshLiveJamHost(lastSeenMs: Long?): Boolean =
        lastSeenMs != null && serverNowMs() - lastSeenMs < LIVE_JAM_HOST_TIMEOUT_MS

    suspend fun heartbeatLiveJam(roomId: String): Result<Unit> = runCatching {
        val uid = currentUid ?: return@runCatching
        memberRef(roomId, uid).update("last_seen", FieldValue.serverTimestamp()).await()
        Unit
    }

    private fun closedLiveJamFields() = mapOf(
        "is_active" to false,
        "is_playing" to false,
        "play_requested" to false,
        "updated_at" to FieldValue.serverTimestamp()
    )

    /** Stop writes to the room before reading the two collections for deletion. */
    suspend fun closeLiveJamRoom(roomId: String): Result<Unit> = runCatching {
        val uid = currentUid ?: error("Chưa đăng nhập")
        val room = db.collection("listening_rooms").document(roomId)
        val exists = db.runTransaction { tx ->
            val snapshot = tx.get(room)
            if (!snapshot.exists()) return@runTransaction false
            check(snapshot.getString("host_id") == uid) { "Chỉ chủ phòng mới được đóng phòng." }
            if (snapshot.getBoolean("is_active") != false) tx.update(room, closedLiveJamFields())
            true
        }.await()
        if (exists) deleteClosedLiveJamDocuments(roomId)
    }

    /** Idempotent: a previous attempt may have deleted some of the room data. */
    suspend fun purgeClosedLiveJamRoom(roomId: String): Result<Unit> = runCatching {
        val uid = currentUid ?: error("Chưa đăng nhập")
        val snapshot = db.collection("listening_rooms").document(roomId).get(Source.SERVER).await()
        if (snapshot.getString("host_id") == uid && snapshot.getBoolean("is_active") == false) {
            deleteClosedLiveJamDocuments(roomId)
        }
    }

    private suspend fun deleteClosedLiveJamDocuments(roomId: String) {
        val memberDocs = members(roomId).get(Source.SERVER).await().documents
        val queueDocs = queueRows(roomId).get(Source.SERVER).await().documents
        val chunks = (memberDocs + queueDocs).chunked(100)
        for (docs in chunks.dropLast(1)) {
            val batch = db.batch()
            docs.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }

        // The final write removes both the room and its remaining related documents.
        val batch = db.batch()
        chunks.lastOrNull().orEmpty().forEach { batch.delete(it.reference) }
        batch.delete(db.collection("listening_rooms").document(roomId))
        batch.commit().await()
    }

    suspend fun syncLiveJamPlayback(
        roomId: String,
        trackId: String,
        isPlaying: Boolean,
        positionMs: Long,
        requestPlay: Boolean = false,
        expectedRoom: LiveJamRoom? = null
    ): Result<Unit> = runCatching {
        val uid = currentUid ?: return@runCatching
        val ref = db.collection("listening_rooms").document(roomId)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            val currentTrack = snap.getString("current_song_id").orEmpty()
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
                    "current_song_id" to trackId.ifBlank { null },
                    "is_playing" to isPlaying,
                    "play_requested" to requestPlay,
                    "position_ms" to positionMs,
                    "updated_at" to FieldValue.serverTimestamp()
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

    private fun DocumentSnapshot.isActiveLiveJamRoom() =
        getBoolean("is_active") == true && getLong("queue_revision") != null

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
            check(before.isActiveLiveJamRoom())
            val revision = before.getLong("queue_revision") ?: 0L
            val entries = parseQueue(queueRows(roomId).get(Source.SERVER).await().documents)
            val completed = db.runTransaction { tx ->
                val snap = tx.get(room)
                check(snap.isActiveLiveJamRoom())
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
            if (room.getString("current_song_id") == track.id || queue.any { it.track.id == track.id }) {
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
            if (!canSkip || room.getString("current_song_id").orEmpty() != fromTrackId || next == null) {
                null
            } else {
                tx.delete(queueRef(roomId, next.id))
                mapOf(
                    "current_song_id" to next.id,
                    "is_playing" to false,
                    "play_requested" to true,
                    "position_ms" to 0L,
                    "updated_at" to FieldValue.serverTimestamp()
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
        val songMetadata = mutableMapOf<String, Song?>()
        return combine(
            room, observeRows(members(roomId), requireServerSnapshot),
            observeRows(queueRows(roomId), requireServerSnapshot)
        ) { snap, memberDocs, queueDocs ->
            val hostId = snap.getString("host_id")
            val lastSeen = memberDocs.firstOrNull { it.getString("user_id") == hostId }?.lastSeenMs()
            if (hostId == null || snap.getBoolean("is_active") != true) {
                null
            } else {
                val trackId = snap.getString("current_song_id").orEmpty()
                val track = if (trackId.isBlank()) null else songMetadata.getOrPut(trackId) {
                    try {
                        db.collection("songs").document(trackId).get().await().toSongSafe()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: com.google.firebase.firestore.FirebaseFirestoreException) {
                        android.util.Log.w("SocialCollabRepo", "Cannot read the current Live Jam song", error)
                        null
                    }
                }
                LiveJamRoom(
                    roomId = snap.id,
                    title = snap.getString("room_name").orEmpty(),
                    reactionCounts = (snap.get("reaction_counts") as? Map<*, *>)
                        ?.mapNotNull { (k, v) -> (k as? String)?.let { it to ((v as? Number)?.toInt() ?: 0) } }
                        ?.toMap().orEmpty(),
                    queue = parseQueue(queueDocs).map { it.track },
                    allowAdd = snap.getBoolean("allow_add") ?: true,
                    allowReorder = snap.getBoolean("allow_reorder") ?: false,
                    allowSkip = snap.getBoolean("allow_skip") ?: false,
                    hostId = hostId,
                    memberIds = memberDocs.sortedBy { it.getTimestamp("joined_at") }
                        .mapNotNull { it.getString("user_id") },
                    maxMembers = LIVE_JAM_MAX_MEMBERS,
                    trackId = trackId,
                    trackTitle = track?.title.orEmpty(),
                    trackArtist = track?.artistName.orEmpty(),
                    isPlaying = snap.getBoolean("is_playing") == true,
                    playRequested = snap.getBoolean("play_requested") == true,
                    hostLastSeenMs = lastSeen?.minus(clockOffsetMs),
                    staleMemberIds = memberDocs.mapNotNull { doc ->
                        doc.getString("user_id")?.takeIf { it != hostId &&
                            (doc.lastSeenMs() ?: Long.MAX_VALUE) < serverNowMs() - LIVE_JAM_MEMBER_TIMEOUT_MS }
                    },
                    positionMs = snap.getLong("position_ms") ?: 0L,
                    updatedAtMs = snap.getTimestamp("updated_at")?.toDate()?.time?.minus(clockOffsetMs)
                        ?: System.currentTimeMillis(),
                    lastReactionEmoji = snap.getString("last_reaction_emoji"),
                    lastReactionFrom = snap.getString("last_reaction_from")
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

    suspend fun pruneStaleLiveJamMember(roomId: String, memberUid: String): Result<Unit> =
        removeLiveJamMember(roomId, memberUid, serverNowMs() - LIVE_JAM_MEMBER_TIMEOUT_MS)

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
            val snapshot = tx.get(room)
            if (snapshot.getBoolean("is_active") != true) return@runTransaction null
            check(snapshot.getString("host_id") == uid)
            val person = tx.get(member)
            if (!person.exists() || (staleBeforeMs != null &&
                    (person.lastSeenMs() ?: Long.MAX_VALUE) >= staleBeforeMs)
            ) return@runTransaction null
            tx.delete(member)
            updateMembershipCount(tx, room, memberUid, -1)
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

internal const val LIVE_JAM_MAX_MEMBERS = 6
internal fun validateLiveJamTitle(title: String): String =
    title.trim().also { require(it.length in 1..40) { "Tên phòng phải có từ 1 đến 40 ký tự." } }

private const val LIVE_JAM_MEMBER_TIMEOUT_MS = 90_000L
private const val ROOM_CODE_ATTEMPTS = 8
