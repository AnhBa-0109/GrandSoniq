package ntu.ntth.grandsoniq.core.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PlayerSharedTransitionTest {

    @Test
    fun `shared keys stay distinct per song and element type`() {
        val artA = PlayerSharedTransition.artworkKey("song_a")
        val artB = PlayerSharedTransition.artworkKey("song_b")
        val titleA = PlayerSharedTransition.titleKey("song_a")
        val artistA = PlayerSharedTransition.artistKey("song_a")

        assertEquals("player_artwork_song_a", artA)
        assertNotEquals(artA, artB)
        assertNotEquals(artA, titleA)
        assertNotEquals(titleA, artistA)
    }
}
