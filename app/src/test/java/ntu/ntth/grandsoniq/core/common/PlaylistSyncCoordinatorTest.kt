package ntu.ntth.grandsoniq.core.common

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import ntu.ntth.grandsoniq.core.model.Playlist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistSyncCoordinatorTest {

    @Test
    fun `notifyPlaylistDeleted records deleted id, bumps mutation version, and emits event immediately`() = runBlocking {
        val coordinator = PlaylistSyncCoordinator()
        assertFalse(coordinator.isDeleted("pl_1"))
        val initialVersion = coordinator.mutationVersion.value

        // Start collection eagerly before emitting because deletedPlaylistEvents has replay = 0.
        val eventDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeout(2_000L) {
                coordinator.deletedPlaylistEvents.first()
            }
        }
        coordinator.notifyPlaylistDeleted(" pl_1 ")

        assertTrue(coordinator.isDeleted("pl_1"))
        assertTrue("pl_1" in coordinator.deletedPlaylistIds.value)
        assertEquals(initialVersion + 1L, coordinator.mutationVersion.value)
        assertEquals("pl_1", eventDeferred.await())
    }

    @Test
    fun `notifyPlaylistUpserted bumps mutation version, clears deleted flag, and emits playlist`() = runBlocking {
        val coordinator = PlaylistSyncCoordinator()
        coordinator.notifyPlaylistDeleted("pl_ai")
        assertTrue(coordinator.isDeleted("pl_ai"))
        val versionBefore = coordinator.mutationVersion.value

        val eventDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeout(2_000L) {
                coordinator.upsertedPlaylistEvents.first()
            }
        }
        coordinator.notifyPlaylistUpserted(
            Playlist(id = " pl_ai ", name = "Nhạc chia tay buồn", ownerId = "u_1")
        )

        val emitted = eventDeferred.await()
        assertEquals("pl_ai", emitted.id)
        assertFalse(coordinator.isDeleted("pl_ai"))
        assertEquals(versionBefore + 1L, coordinator.mutationVersion.value)
    }

    @Test
    fun `notifyLibraryRefreshNeeded bumps mutation version and emits refresh signal`() = runBlocking {
        val coordinator = PlaylistSyncCoordinator()
        val versionBefore = coordinator.mutationVersion.value

        val eventDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeout(2_000L) {
                coordinator.libraryRefreshEvents.first()
            }
        }
        coordinator.notifyLibraryRefreshNeeded()

        eventDeferred.await()
        assertEquals(versionBefore + 1L, coordinator.mutationVersion.value)
    }
}
