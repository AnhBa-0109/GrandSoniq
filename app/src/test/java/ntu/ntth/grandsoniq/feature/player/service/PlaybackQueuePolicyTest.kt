package ntu.ntth.grandsoniq.feature.player.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ntu.ntth.grandsoniq.core.model.Song

class PlaybackQueuePolicyTest {
    @Test
    fun `offline queue contains only locally playable songs`() {
        val songs = listOf(Song(id = "stream"), Song(id = "saved"), Song(id = "saved2"))

        assertEquals(
            listOf("saved", "saved2"),
            filterPlayableQueue(songs, isOnline = false, locallyAvailableIds = setOf("saved", "saved2"))
                .map { it.id }
        )
        assertEquals(songs, filterPlayableQueue(songs, isOnline = true, locallyAvailableIds = emptySet()))
    }

    @Test
    fun `next and previous skip unplayable queue entries`() {
        val playable = setOf(0, 3)

        assertEquals(3, nextPlayableIndex(5, 0, playable, direction = 1, wrap = true))
        assertEquals(0, nextPlayableIndex(5, 3, playable, direction = -1, wrap = true))
    }

    @Test
    fun `queue traversal stops when no playable entry remains`() {
        assertNull(nextPlayableIndex(3, 1, emptySet(), direction = 1, wrap = true))
        assertNull(nextPlayableIndex(3, 1, setOf(0), direction = 1, wrap = false))
    }
}
