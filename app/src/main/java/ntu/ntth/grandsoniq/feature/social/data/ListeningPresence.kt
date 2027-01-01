package ntu.ntth.grandsoniq.feature.social.data

import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await

/** Temporary playback and per-user follow edges used by the Realtime Database read rules. */
internal object ListeningPresence {
    private val root by lazy {
        FirebaseApp.getInstance().options.databaseUrl?.takeIf(String::isNotBlank)?.let {
            FirebaseDatabase.getInstance(it).reference
        }
    }

    suspend fun replaceFollowing(uid: String, following: Set<String>) {
        root?.child("presence_follows")?.child(uid)
            ?.setValue(following.associateWith { true })?.await()
    }

    suspend fun grantFollow(uid: String, targetUid: String) {
        root?.child("presence_follows")?.child(uid)?.child(targetUid)?.setValue(true)?.await()
    }

    suspend fun revokeFollow(uid: String, targetUid: String) {
        root?.child("presence_follows")?.child(uid)?.child(targetUid)?.removeValue()?.await()
    }

    suspend fun syncPrivacy(uid: String, privateListening: Boolean, updatedAtMs: Long) {
        val changes = mutableMapOf<String, Any?>(
            "presence_privacy/$uid" to mapOf("private" to privateListening, "updated_at" to updatedAtMs)
        )
        if (privateListening) changes["listening_presence/$uid"] = null
        root?.updateChildren(changes)?.await()
    }

    fun observeSongs(viewerUid: String, uids: Set<String>): Flow<Map<String, String>> {
        val database = root ?: return flowOf(emptyMap())
        if (uids.isEmpty()) return flowOf(emptyMap())
        return callbackFlow {
            val songs = mutableMapOf<String, String>()
            trySend(emptyMap())
            val watches = uids.associateWith { uid ->
                FriendWatch(database, viewerUid, uid) { song ->
                    if (song == null) songs.remove(uid) else songs[uid] = song
                    trySend(songs.toMap())
                }
            }
            awaitClose { watches.values.forEach(FriendWatch::close) }
        }
    }

    private class FriendWatch(
        database: DatabaseReference,
        viewerUid: String,
        uid: String,
        private val emit: (String?) -> Unit
    ) {
        private val outgoingRef = database.child("presence_follows").child(viewerUid).child(uid)
        private val incomingRef = database.child("presence_follows").child(uid).child(viewerUid)
        private val songRef = database.child("listening_presence").child(uid)
        private var outgoing = false
        private var incoming = false
        private var songListener: ValueEventListener? = null
        private val outgoingListener = outgoingRef.addValueEventListener(listener {
            outgoing = it?.getValue(Boolean::class.java) == true
            update()
        })
        private val incomingListener = incomingRef.addValueEventListener(listener {
            incoming = it?.getValue(Boolean::class.java) == true
            update()
        })

        private fun update() {
            if (outgoing && incoming) {
                if (songListener == null) {
                    songListener = songRef.addValueEventListener(listener { emit(it?.let(::latestSong)) })
                }
            } else {
                stopSong()
                emit(null)
            }
        }

        private fun stopSong() {
            songListener?.let(songRef::removeEventListener)
            songListener = null
        }

        fun close() {
            outgoingRef.removeEventListener(outgoingListener)
            incomingRef.removeEventListener(incomingListener)
            stopSong()
        }

        private fun listener(read: (DataSnapshot?) -> Unit) = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) = read(snapshot)
            override fun onCancelled(error: DatabaseError) = read(null)
        }
    }

    suspend fun loadSong(uid: String): String? =
        root?.child("listening_presence")?.child(uid)?.get()?.await()?.let(::latestSong)

    private fun latestSong(snapshot: DataSnapshot): String? =
        snapshot.children.maxByOrNull { it.child("updated_at").getValue(Long::class.java) ?: 0L }
            ?.child("song_id")?.getValue(String::class.java)

    private var active: Publisher? = null

    @Synchronized
    fun publish(uid: String?, songId: String?) {
        val database = root ?: return
        if (uid.isNullOrBlank() || songId.isNullOrBlank() || songId.startsWith("local_")) {
            active?.stop()
            active = null
            return
        }

        val publisher = active?.takeIf { it.uid == uid } ?: run {
            active?.stop()
            Publisher(database, uid).also {
                active = it
                it.start()
            }
        }
        publisher.songId = songId
        publisher.send()
    }

    private class Publisher(database: DatabaseReference, val uid: String) {
        private val connectedRef = database.database.getReference(".info/connected")
        private val privacyRef = database.child("presence_privacy").child(uid).child("private")
        private val session = database.child("listening_presence").child(uid).push()
        private var connected = false
        private var publicListening = false
        private var revision = 0L
        var songId: String? = null

        private val connectionListener = watch { value ->
            connected = value == true
            send()
        }
        private val privacyListener = watch { value ->
            publicListening = value == false
            if (publicListening) send() else {
                revision++
                session.removeValue()
            }
        }

        fun start() {
            connectedRef.addValueEventListener(connectionListener)
            privacyRef.addValueEventListener(privacyListener)
        }

        fun stop() {
            revision++
            connectedRef.removeEventListener(connectionListener)
            privacyRef.removeEventListener(privacyListener)
            session.removeValue().addOnSuccessListener { session.onDisconnect().cancel() }
        }

        fun send() {
            val song = songId ?: return
            if (!connected || !publicListening) return
            val sending = ++revision
            session.onDisconnect().removeValue().addOnCompleteListener { task ->
                synchronized(ListeningPresence) {
                    if (active === this && sending == revision && task.isSuccessful) {
                        session.setValue(mapOf("song_id" to song, "updated_at" to ServerValue.TIMESTAMP))
                    }
                }
            }
        }

        private fun watch(update: (Boolean?) -> Unit) = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                synchronized(ListeningPresence) {
                    if (active === this@Publisher) update(snapshot.getValue(Boolean::class.java))
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w("ListeningPresence", error.message)
                synchronized(ListeningPresence) {
                    if (active === this@Publisher) update(null)
                }
            }
        }
    }
}
