package ntu.ntth.grandsoniq.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfilePrivacyTest {
    @Test
    fun projectOnlyFourFlagsAndKeepEachSwitchIndependent() {
        for (mask in 0..15) {
            val privacy = ProfilePrivacy(mask and 1 != 0, mask and 2 != 0, mask and 4 != 0, mask and 8 != 0)
            val fields = privacy.publicFlags()
            assertEquals(4, fields.size)
            assertEquals(privacy, ProfilePrivacy.from(fields))
            val switched = ProfilePrivacy.from(fields + ("language_code" to "en"))
                .with(ProfilePrivacySection.PLAYLISTS, !privacy.showPlaylists)
            assertEquals(privacy.copy(showPlaylists = !privacy.showPlaylists), switched)
            assertFalse(switched.publicFlags().containsKey("language_code"))
            assertEquals(privacy.showFollowLists, ProfileVisibility.from(switched, false).followLists)
        }
    }

    @Test
    fun missingAndInvalidFieldsDefaultToPublic() {
        assertEquals(ProfilePrivacy(), ProfilePrivacy.from(null))
        assertEquals(
            ProfilePrivacy(showRecentSongs = false),
            ProfilePrivacy.from(mapOf("show_recent_artists" to "false", "show_recent_songs" to false,
                "showFollowLists" to false))
        )
    }

    @Test
    fun unknownVisitorPrivacyDoesNotExposeSectionsOrLists() {
        val visibility = ProfileVisibility.from(null, isOwner = false)
        assertFalse(visibility.playlists)
        assertFalse(visibility.recent)
        assertFalse(visibility.followLists)
    }

    @Test
    fun hidePlaylistsForOwnerButAlwaysAllowOwnersOwnFollowLists() {
        val privacy = ProfilePrivacy(showPlaylists = false, showFollowLists = false)
        assertFalse(ProfileVisibility.from(privacy, isOwner = true).playlists)
        assertTrue(ProfileVisibility.from(privacy, isOwner = true).followLists)
        assertFalse(ProfileVisibility.from(privacy, isOwner = false).followLists)
    }

    @Test
    fun recentSectionsAreIndependent() {
        val artistsOnly = ProfilePrivacy().with(ProfilePrivacySection.SONGS, false)
        val visibility = ProfileVisibility.from(artistsOnly, isOwner = false)
        assertTrue(visibility.recentArtists)
        assertFalse(visibility.recentSongs)
        assertTrue(visibility.recent)
        val bothHidden = artistsOnly.with(ProfilePrivacySection.ARTISTS, false)
        assertFalse(ProfileVisibility.from(bothHidden, isOwner = false).recent)
    }
}
