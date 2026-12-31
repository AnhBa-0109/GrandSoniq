package ntu.ntth.grandsoniq.feature.social.data

import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import com.google.firebase.firestore.WriteBatch
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import ntu.ntth.grandsoniq.core.notifications.UserNotificationRepository
import ntu.ntth.grandsoniq.feature.social.ui.LiveJamDockStatus
import ntu.ntth.grandsoniq.feature.social.ui.dockStatus
import ntu.ntth.grandsoniq.integration.widget.liveJamNotificationTimeoutMs
import ntu.ntth.grandsoniq.navigation.cacheLiveJamCover
import org.junit.Assert.*
import org.junit.Test
import org.mockito.ArgumentMatchers
import org.mockito.ArgumentMatchers.eq
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito
import org.mockito.Mockito.`when` as whenever

class LiveJamRepositoryTest {
    @Test
    fun roomNotificationExpiresWhenTheHostHeartbeatExpires() {
        val now = 100_000L
        assertEquals(0L, liveJamNotificationTimeoutMs(null, now))
        assertEquals(0L, liveJamNotificationTimeoutMs(now - 60_000L, now))
        assertEquals(1L, liveJamNotificationTimeoutMs(now - 59_999L, now))
        assertEquals(60_000L, liveJamNotificationTimeoutMs(now + 1_000L, now))
    }

    @Test
    fun repeatedResyncIsCoalescedAndErrorKeepsPreviousListeningMode() {
        val store = LiveJamSessionStore().apply { listeningSolo = true }
        assertTrue(store.requestGuestResync())
        assertFalse(store.requestGuestResync())
        assertEquals(1, store.resyncTick)
        store.finishGuestResync(false)
        assertTrue(store.listeningSolo)
        assertTrue(store.requestGuestResync())
        store.finishGuestResync(true)
        assertFalse(store.listeningSolo)
    }

    @Test
    fun coverFallsBackOnceAndUsesPlayerCoverWhenAvailable() = runBlocking {
        val cache = mutableMapOf<String, String>()
        val requests = mutableListOf<String>()
        val fetch: suspend (String) -> String = { id ->
            requests += id
            if (id == "a") "repository-cover" else ""
        }
        repeat(2) { cacheLiveJamCover("a", null, cache, fetch) }
        repeat(2) { cacheLiveJamCover("b", null, cache, fetch) }
        assertEquals(listOf("a", "b"), requests)
        assertEquals("repository-cover", cache["a"])
        cacheLiveJamCover("b", "player-cover", cache, fetch)
        assertEquals("player-cover", cache["b"])
    }

    @Test
    fun dockStatusKeepsRoleSeparateFromPlaybackAndSoloIntent() {
        val playing = LiveJamRoom(roomId = "jam", hostId = "host", trackId = "a", isPlaying = true)
        assertEquals(LiveJamDockStatus.LISTENING, playing.dockStatus(true, false, false, false, "a", true, false))
        assertEquals(LiveJamDockStatus.LISTENING, playing.dockStatus(false, false, false, false, "a", true, false))
        assertEquals(LiveJamDockStatus.LOCALLY_PAUSED, playing.dockStatus(false, false, true, false, "a", false, false))
        assertEquals(LiveJamDockStatus.SOLO, playing.dockStatus(false, false, false, true, "b", true, false))
        assertEquals(LiveJamDockStatus.SYNCING, playing.dockStatus(false, false, false, false, "b", true, false))
        assertEquals(LiveJamDockStatus.SYNCING, playing.dockStatus(false, false, false, false, "a", true, true))
        assertEquals(LiveJamDockStatus.SYNCING, playing.copy(isPlaying = false, playRequested = true)
            .dockStatus(true, false, false, false, "a", false, false))
        assertEquals(LiveJamDockStatus.HOST_PAUSED, playing.copy(isPlaying = false)
            .dockStatus(false, false, true, false, "a", false, false))
        assertEquals(LiveJamDockStatus.DISCONNECTED, playing.dockStatus(false, true, false, true, "b", true, false))
    }

    @Test
    fun titleValidation() {
        for (title in listOf("", "  \t\n  ", "a".repeat(41), "🎵".repeat(21))) {
            assertTrue(runCatching { validateLiveJamTitle(title) }.isFailure)
        }
        assertEquals("Live Jam", validateLiveJamTitle("  Live Jam  "))
        assertEquals(40, validateLiveJamTitle("🎵".repeat(20)).length)
    }

    @Test
    fun creationStoresQueueButWaitsForPlayback() = runBlocking {
        val store = RoomTransaction()
        val result = store.repository("host").createLiveJamRoom(
            title = "Jam",
            initialTrackId = "a",
            initialQueue = listOf(track("a"), track("b"), track("c"), track("b"))
        ).getOrThrow()
        assertFalse(result.isPlaying)
        assertEquals(false, store.fields["is_playing"])
        assertEquals(true, store.fields["play_requested"])
        assertEquals("Jam", store.fields["room_name"])
        assertEquals("a", store.fields["current_song_id"])
        assertEquals(
            setOf("room_name", "host_id", "is_active", "current_song_id", "is_playing",
                "play_requested", "position_ms", "created_at", "updated_at", "is_discoverable",
                "member_count", "queue_revision"),
            store.fields.keys
        )
        assertEquals(listOf("host"), store.memberIds())
        assertEquals(listOf("b", "c"), store.queuedIds())
    }



    @Test
    fun duplicateAddsAndRepeatedNextUseLatestTransactionSnapshot() = runBlocking {
        val store = RoomTransaction()
        store.repository("host").createLiveJamRoom(
            title = "Jam", initialTrackId = "a", initialQueue = listOf(track("b"), track("c"))
        ).getOrThrow()
        store.repository("friend").joinLiveJamRoom("room").getOrThrow()
        val host = store.repository("host")
        val friend = store.repository("friend")
        val add1 = async(Dispatchers.Default) { host.addToLiveJamQueue("room", track("d")).getOrThrow() }
        val add2 = async(Dispatchers.Default) { friend.addToLiveJamQueue("room", track("d")).getOrThrow() }
        add1.await()
        add2.await()
        host.addToLiveJamQueue("room", track("a")).getOrThrow()
        assertEquals(listOf("b", "c", "d"), store.queuedIds())

        val next1 = async(Dispatchers.Default) { host.playNextLiveJamTrack("room", "a", null).getOrThrow() }
        val next2 = async(Dispatchers.Default) { host.playNextLiveJamTrack("room", "a", null).getOrThrow() }
        next1.await()
        next2.await()
        assertEquals("b", store.fields["current_song_id"])
        assertEquals(listOf("c", "d"), store.queuedIds())
    }

    @Test
    fun guestReorderRequiresCurrentRoomPermission() = runBlocking {
        val store = RoomTransaction()
        val host = store.repository("host")
        host.createLiveJamRoom(title = "Jam", initialQueue = listOf(track("a"), track("b"))).getOrThrow()
        store.repository("friend").joinLiveJamRoom("room").getOrThrow()
        val friend = store.repository("friend")

        assertTrue(friend.moveLiveJamTrack("room", "a", 1).isFailure)
        assertEquals(listOf("a", "b"), store.queuedIds())
        store.fields["allow_reorder"] = true
        friend.moveLiveJamTrack("room", "a", 1).getOrThrow()
        assertEquals(listOf("b", "a"), store.queuedIds())
        store.fields["allow_reorder"] = false
        assertTrue(friend.moveLiveJamTrack("room", "a", -1).isFailure)
        host.moveLiveJamTrack("room", "a", -1).getOrThrow()
        assertEquals(listOf("a", "b"), store.queuedIds())
    }

    @Test
    fun closingRoomClearsMembersAndQueueAfterRetry() = runBlocking {
        val store = RoomTransaction()
        val host = store.repository("host")
        host.createLiveJamRoom(title = "Jam", initialQueue = listOf(track("a"))).getOrThrow()
        store.repository("friend").joinLiveJamRoom("room").getOrThrow()

        assertTrue(store.repository("friend").closeLiveJamRoom("room").isFailure)
        assertEquals(true, store.fields["is_active"])

        store.batchFailure = IllegalStateException("cleanup failed")
        assertTrue(host.closeLiveJamRoom("room").isFailure)
        assertEquals(false, store.fields["is_active"])
        assertEquals(listOf("host", "friend"), store.memberIds())
        assertEquals(listOf("a"), store.queuedIds())

        store.batchFailure = null
        host.purgeClosedLiveJamRoom("room").getOrThrow()
        assertFalse(store.roomExists())
        assertTrue(store.memberIds().isEmpty())
        assertTrue(store.queuedIds().isEmpty())
    }

    @Test
    fun hostHeartbeatExpiresAtSixtySeconds() {
        val room = LiveJamRoom(roomId = "room", hostId = "host", hostLastSeenMs = 10_000L)
        assertFalse(room.isHostDisconnected(69_999L))
        assertTrue(room.isHostDisconnected(70_000L))
    }

    @Test
    fun writeFailuresAreReturnedToCaller() = runBlocking {
        val store = RoomTransaction()
        val notifications: UserNotificationRepository = mock()
        whenever(notifications.recordNotification(any(), any(), any()))
            .thenAnswer { throw IllegalStateException("invite failed") }
        val repository = store.repository("host", notifications)
        repository.createLiveJamRoom(title = "Jam").getOrThrow()
        store.failure = IllegalStateException("transaction failed")
        assertEquals("transaction failed", repository.createLiveJamRoom(title = "Jam").exceptionOrNull()?.message)
        assertEquals("invite failed", repository.inviteFriendToLiveJam("room", "friend").exceptionOrNull()?.message)
    }

    private fun track(id: String) = LiveJamTrack(id, id, "Artist", 10_000L)

    private class RoomTransaction {
        val fields = mutableMapOf<String, Any>()
        var failure: Exception? = null
        var batchFailure: Exception? = null
        private val firestore: FirebaseFirestore = mock()
        private val document: DocumentReference = mock()
        private val transaction: Transaction = mock()
        private val rows = mutableMapOf<DocumentReference, MutableMap<String, Any>>()
        private val members = mutableMapOf<String, DocumentReference>()
        private val queue = mutableMapOf<String, DocumentReference>()

        init {
            val rooms: CollectionReference = mock()
            whenever(firestore.collection("listening_rooms")).thenReturn(rooms)
            whenever(rooms.document(anyString())).thenReturn(document)
            rows[document] = fields
            whenever(document.get(Source.SERVER)).thenAnswer {
                Tasks.forResult(synchronized(rows) { snapshot(document, rows[document].orEmpty().toMap()) })
            }
            whenever(firestore.batch()).thenAnswer {
                val batch: WriteBatch = mock()
                val deletions = mutableListOf<DocumentReference>()
                whenever(batch.delete(any<DocumentReference>())).thenAnswer {
                    deletions.add(it.getArgument(0))
                    batch
                }
                whenever(batch.commit()).thenAnswer {
                    val error = batchFailure
                    if (error != null) {
                        Tasks.forException<Void>(error)
                    } else {
                        deletions.forEach(rows::remove)
                        Tasks.forResult<Void>(null)
                    }
                }
                batch
            }
            mockCollection("room_members", members)
            mockCollection("room_queue", queue)

            whenever(transaction.get(any<DocumentReference>())).thenAnswer {
                val ref = it.getArgument<DocumentReference>(0)
                snapshot(ref, rows[ref].orEmpty().toMap())
            }
            whenever(transaction.set(any<DocumentReference>(), any())).thenAnswer {
                rows.getOrPut(it.getArgument(0)) { mutableMapOf() }
                    .putAll(it.getArgument<Map<String, Any>>(1))
                transaction
            }

            whenever(transaction.update(any<DocumentReference>(), any<Map<String, Any>>())).thenAnswer {
                val row = rows.getValue(it.getArgument(0))
                val updates = it.getArgument<Map<String, Any>>(1)
                row.putAll(updates - "queue_revision")
                if ("queue_revision" in updates) {
                    row["queue_revision"] = (row.getValue("queue_revision") as Long) + 1
                }
                transaction
            }
            whenever(transaction.update(eq(document), eq("member_count"), any(), eq("member_change_uid"), any())).thenAnswer {
                fields["member_count"] = (fields.getValue("member_count") as Number).toLong() + 1
                transaction
            }
            whenever(transaction.update(any<DocumentReference>(), eq("position"), any())).thenAnswer {
                rows.getValue(it.getArgument(0))["position"] = it.getArgument<Long>(2)
                transaction
            }
            whenever(transaction.delete(any<DocumentReference>())).thenAnswer {
                rows.remove(it.getArgument<DocumentReference>(0))
                transaction
            }
            whenever(firestore.runTransaction(any<Transaction.Function<Any?>>())).thenAnswer { call ->
                synchronized(rows) {
                    val error = failure
                    if (error != null) Tasks.forException<Any?>(error)
                    else runCatching { call.getArgument<Transaction.Function<Any?>>(0).apply(transaction) }
                        .fold({ Tasks.forResult(it) }, {
                            Tasks.forException<Any?>(it as? Exception ?: RuntimeException(it))
                        })
                }
            }
        }

        private fun mockCollection(name: String, refs: MutableMap<String, DocumentReference>) {
            val collection: CollectionReference = mock()
            val query: com.google.firebase.firestore.Query = mock()
            whenever(firestore.collection(name)).thenReturn(collection)
            whenever(collection.document(anyString())).thenAnswer {
                refs.getOrPut(it.getArgument<String>(0).substringAfter("__")) { mock() }
            }
            whenever(collection.whereEqualTo(eq("room_id"), any())).thenReturn(query)
            whenever(query.get(Source.SERVER)).thenAnswer {
                synchronized(rows) {
                    val docs = refs.values.mapNotNull { ref ->
                        rows[ref]?.let { snapshot(ref, it.toMap()) }
                    }
                    val result: QuerySnapshot = mock()
                    whenever(result.documents).thenReturn(docs)
                    Tasks.forResult(result)
                }
            }
        }

        private fun snapshot(ref: DocumentReference, data: Map<String, Any>): DocumentSnapshot {
            val snapshot: DocumentSnapshot = mock()
            whenever(snapshot.reference).thenReturn(ref)
            whenever(snapshot.exists()).thenReturn(data.isNotEmpty())
            whenever(snapshot.getString(anyString())).thenAnswer { data[it.getArgument<String>(0)] as? String }
            whenever(snapshot.getLong(anyString())).thenAnswer {
                (data[it.getArgument<String>(0)] as? Number)?.toLong()
            }
            whenever(snapshot.getBoolean(anyString())).thenAnswer { data[it.getArgument<String>(0)] as? Boolean }
            whenever(snapshot.get(anyString())).thenAnswer { data[it.getArgument<String>(0)] }
            return snapshot
        }

        fun repository(uid: String, notifications: UserNotificationRepository? = null): SocialCollabRepository {
            val user: FirebaseUser = mock()
            val auth: FirebaseAuth = mock()
            whenever(user.uid).thenReturn(uid)
            whenever(user.displayName).thenReturn(uid)
            whenever(auth.currentUser).thenReturn(user)
            return SocialCollabRepository(auth, firestore, notifications)
        }

        fun roomExists() = rows.containsKey(document)

        fun memberIds() = members.values.mapNotNull { rows[it]?.get("user_id") }

        fun queuedIds() = queue.values.mapNotNull(rows::get)
            .sortedBy { it["position"] as Long }.map { it["song_id"] }
    }

    private companion object {
        inline fun <reified T : Any> mock(): T = Mockito.mock(T::class.java)

        @Suppress("UNCHECKED_CAST")
        fun <T> any(): T {
            ArgumentMatchers.any<T>()
            return null as T
        }
    }
}
