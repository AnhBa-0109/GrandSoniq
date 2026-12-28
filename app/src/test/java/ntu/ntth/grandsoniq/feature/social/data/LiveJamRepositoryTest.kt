package ntu.ntth.grandsoniq.feature.social.data

import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import ntu.ntth.grandsoniq.core.notifications.UserNotificationRepository
import ntu.ntth.grandsoniq.feature.social.ui.LiveJamDockStatus
import ntu.ntth.grandsoniq.feature.social.ui.dockStatus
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
        assertEquals(listOf("b", "c"), store.queuedIds())
    }

    @Test
    fun duplicateAddsAndRepeatedNextUseLatestTransactionSnapshot() = runBlocking {
        val store = RoomTransaction()
        store.repository("host").createLiveJamRoom(
            title = "Jam", initialTrackId = "a", initialQueue = listOf(track("b"), track("c"))
        ).getOrThrow()
        store.fields["member_ids"] = listOf("host", "friend")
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
        assertEquals("b", store.fields["track_id"])
        assertEquals(listOf("c", "d"), store.queuedIds())
    }

    @Test
    fun guestReorderRequiresCurrentRoomPermission() = runBlocking {
        val store = RoomTransaction()
        val host = store.repository("host")
        host.createLiveJamRoom(title = "Jam", initialQueue = listOf(track("a"), track("b"))).getOrThrow()
        store.fields["member_ids"] = listOf("host", "friend")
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
        store.failure = IllegalStateException("transaction failed")
        assertEquals("transaction failed", repository.addToLiveJamQueue("room", track("a")).exceptionOrNull()?.message)
        assertEquals("invite failed", repository.inviteFriendToLiveJam("room", "friend").exceptionOrNull()?.message)
    }

    private fun track(id: String) = LiveJamTrack(id, id, "Artist", 10_000L)

    private class RoomTransaction {
        val fields = mutableMapOf<String, Any>()
        var failure: Exception? = null
        private val firestore: FirebaseFirestore = mock()
        private val collection: CollectionReference = mock()
        private val document: DocumentReference = mock()
        private val snapshot: DocumentSnapshot = mock()
        private val transaction: Transaction = mock()

        init {
            whenever(firestore.collection("listening_rooms")).thenReturn(collection)
            whenever(collection.document(anyString())).thenReturn(document)
            whenever(transaction.get(document)).thenReturn(snapshot)
            whenever(snapshot.exists()).thenAnswer { fields.isNotEmpty() }
            whenever(snapshot.getString(anyString())).thenAnswer { fields[it.getArgument<String>(0)] as? String }
            whenever(snapshot.getBoolean(anyString())).thenAnswer { fields[it.getArgument<String>(0)] as? Boolean }
            whenever(snapshot.get(anyString())).thenAnswer { fields[it.getArgument<String>(0)] }
            whenever(transaction.set(eq(document), any())).thenAnswer {
                fields.putAll(it.getArgument<Map<String, Any>>(1))
                transaction
            }
            whenever(transaction.update(eq(document), any<Map<String, Any>>())).thenAnswer {
                fields.putAll(it.getArgument<Map<String, Any>>(1))
                transaction
            }
            whenever(transaction.update(eq(document), eq("queue"), any())).thenAnswer {
                fields["queue"] = it.getArgument(2)
                transaction
            }
            whenever(firestore.runTransaction(any<Transaction.Function<Any?>>())).thenAnswer { call ->
                synchronized(fields) {
                    val error = failure
                    if (error != null) Tasks.forException<Any?>(error)
                    else Tasks.forResult(call.getArgument<Transaction.Function<Any?>>(0).apply(transaction))
                }
            }
        }

        fun repository(uid: String, notifications: UserNotificationRepository? = null): SocialCollabRepository {
            val user: FirebaseUser = mock()
            val auth: FirebaseAuth = mock()
            whenever(user.uid).thenReturn(uid)
            whenever(user.displayName).thenReturn(uid)
            whenever(auth.currentUser).thenReturn(user)
            return SocialCollabRepository(auth, firestore, notifications)
        }

        fun queuedIds() = (fields["queue"] as List<*>).map { (it as Map<*, *>)["id"] }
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
