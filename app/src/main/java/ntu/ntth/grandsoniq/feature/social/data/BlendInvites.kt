package ntu.ntth.grandsoniq.feature.social.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

internal data class BlendInvite(
    val id: String,
    val type: String, // "blend" hoặc "playlist"
    val fromUid: String,
    val toUid: String,
    val status: String, // pending, accepted, declined
    val name: String = "",
    val description: String = "",
    val songIds: List<String> = emptyList(),
    val playlistId: String = ""
)

internal class BlendInviteRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    val myUid: String get() = auth.currentUser?.uid.orEmpty()
    private val invites get() = db.collection("blend_invites")

    /** Lời mời mình gửi và nhận. */
    fun observe(): Flow<List<BlendInvite>> = callbackFlow {
        val uid = myUid
        val parts = mutableMapOf<String, List<BlendInvite>>()
        val registrations = mutableListOf<ListenerRegistration>()
        if (uid.isNotBlank()) listOf("from_uid", "to_uid").forEach { field ->
            registrations += invites.whereEqualTo(field, uid).addSnapshotListener { snap, error ->
                if (error != null) android.util.Log.e("BlendInvites", "Listen failed", error)
                if (snap == null) return@addSnapshotListener
                parts[field] = snap.documents.map { d ->
                    BlendInvite(
                        id = d.id,
                        type = d.getString("type").orEmpty(),
                        fromUid = d.getString("from_uid").orEmpty(),
                        toUid = d.getString("to_uid").orEmpty(),
                        status = d.getString("status").orEmpty(),
                        name = d.getString("name").orEmpty(),
                        description = d.getString("description").orEmpty(),
                        songIds = (d.get("song_ids") as? List<*>)?.filterIsInstance<String>().orEmpty(),
                        playlistId = d.getString("playlist_id").orEmpty()
                    )
                }
                trySend(parts.values.flatten())
            }
        }
        awaitClose { registrations.forEach { it.remove() } }
    }

    suspend fun send(
        type: String,
        toUid: String,
        name: String = "",
        description: String = "",
        songIds: List<String> = emptyList()
    ): Result<Unit> = runCatching {
        check(myUid.isNotBlank())
        invites.document("${type}_$myUid~$toUid").set(
            mapOf(
                "type" to type, "from_uid" to myUid, "to_uid" to toUid, "status" to "pending",
                "name" to name, "description" to description, "song_ids" to songIds,
                "playlist_id" to "", "created_at" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }

    suspend fun respond(id: String, accept: Boolean): Result<Unit> = runCatching {
        invites.document(id).update("status", if (accept) "accepted" else "declined").await()
        Unit
    }

    /** Người mời tạo playlist cộng tác sau khi lời mời được đồng ý (chỉ tạo một lần). */
    suspend fun createAcceptedPlaylist(invite: BlendInvite): Result<Unit> = runCatching {
        val inviteRef = invites.document(invite.id)
        val playlist = db.collection("playlists").document()
        db.runTransaction { tx ->
            val snap = tx.get(inviteRef)
            if (snap.getString("status") != "accepted" || !snap.getString("playlist_id").isNullOrBlank()) {
                return@runTransaction null
            }
            tx.set(
                playlist,
                mapOf(
                    "name" to invite.name, "description" to invite.description,
                    "owner_id" to invite.fromUid, "category" to "user",
                    "is_public" to false, "is_collaborative" to true,
                    "song_ids" to invite.songIds,
                    "collaborator_ids" to listOf(invite.toUid),
                    "members" to mapOf(invite.toUid to "EDITOR"),
                    "created_at" to FieldValue.serverTimestamp(),
                    "updated_at" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                db.collection("playlist_members").document("${playlist.id}__${invite.toUid}"),
                mapOf("playlist_id" to playlist.id, "user_id" to invite.toUid, "member_role" to "editor")
            )
            tx.update(inviteRef, "playlist_id", playlist.id)
            null
        }.await()
        Unit
    }
}
