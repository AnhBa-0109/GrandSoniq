package ntu.ntth.grandsoniq.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GrandSoniqShareLinksTest {

    @Test
    fun `share texts always contain real clickable https links`() {
        val plText = GrandSoniqShareLinks.playlistShareText("Nhạc iu", "pl_123", "Thanh Hương", isCollabInvite = false)
        assertTrue(plText.contains("https://grandsoniq.web.app/playlist/pl_123"))

        val plCollabText = GrandSoniqShareLinks.playlistShareText("Nhạc iu", "pl_123", "Thanh Hương", isCollabInvite = true)
        assertTrue(plCollabText.contains("https://grandsoniq.web.app/playlist/pl_123?collab=1"))

        val albumText = GrandSoniqShareLinks.albumShareText("Sky Tour", "Sơn Tùng M-TP", "alb_99")
        assertTrue(albumText.contains("https://grandsoniq.web.app/album/alb_99"))

        val artistText = GrandSoniqShareLinks.artistShareText("Sơn Tùng M-TP", "art_01")
        assertTrue(artistText.contains("https://grandsoniq.web.app/artist/art_01"))

        val songText = GrandSoniqShareLinks.songShareText("Có Chắc Yêu Là Đây", "Sơn Tùng M-TP", "song_77")
        assertTrue(songText.contains("https://grandsoniq.web.app/song/song_77"))
    }

    @Test
    fun `Live Jam invite opens from its shared HTTPS link and the browser fallback`() {
        val url = GrandSoniqShareLinks.liveJamUrl("T482913")
        assertEquals("https://grandsoniq.web.app/livejam/T482913", url)
        assertEquals(ParsedShareLink.LiveJam("T482913"), GrandSoniqShareLinks.parseDeepLink(url))
        assertEquals(
            ParsedShareLink.LiveJam("T482913"),
            GrandSoniqShareLinks.parseDeepLink("grandsoniq://livejam/T482913?lang=vi")
        )
        assertTrue(GrandSoniqQrCode.encode(url).size > 0)
    }

    @Test
    fun `Live Jam rejects invalid room links`() {
        assertNull(GrandSoniqShareLinks.parseDeepLink("https://example.com/livejam/T482913"))
        assertNull(GrandSoniqShareLinks.parseDeepLink("grandsoniq://livejam/"))
        assertNull(GrandSoniqShareLinks.parseDeepLink("grandsoniq://livejam/T482913/extra"))
        assertNull(GrandSoniqShareLinks.parseDeepLink("grandsoniq://livejam/T482913%2Fextra"))
    }

    @Test
    fun `parseDeepLink resolves https and custom scheme links properly`() {
        assertEquals(
            ParsedShareLink.Playlist("pl_123", isCollabInvite = true),
            GrandSoniqShareLinks.parseDeepLink("https://grandsoniq.web.app/playlist/pl_123?collab=1")
        )
        assertEquals(
            ParsedShareLink.Album("alb_99"),
            GrandSoniqShareLinks.parseDeepLink("https://grandsoniq.web.app/album/alb_99")
        )
        assertEquals(
            ParsedShareLink.Album("alb_99"),
            GrandSoniqShareLinks.parseDeepLink("https://grandsoniq.app/album/alb_99")
        )
        assertEquals(
            ParsedShareLink.Artist("art_01"),
            GrandSoniqShareLinks.parseDeepLink("grandsoniq://artist/art_01")
        )
        assertEquals(
            ParsedShareLink.Song("song_77"),
            GrandSoniqShareLinks.parseDeepLink("grandsoniq://song/song_77")
        )
        assertEquals(
            ParsedShareLink.Playlist("pl_123", isCollabInvite = true),
            GrandSoniqShareLinks.parseDeepLink("https://grandsoniq.web.app/playlist/pl_123?collab=1&lang=en")
        )
        assertEquals(
            ParsedShareLink.Song("song_77"),
            GrandSoniqShareLinks.parseDeepLink("https://grandsoniq.web.app/song/song_77?lang=en")
        )
        assertEquals(
            "https://grandsoniq.web.app/playlist/pl_123?collab=1&lang=en",
            GrandSoniqShareLinks.playlistUrl("pl_123", isCollabInvite = true, languageCode = "en")
        )
    }
}
