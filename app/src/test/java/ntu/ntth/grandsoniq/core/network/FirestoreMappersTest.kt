package ntu.ntth.grandsoniq.core.network

import com.google.firebase.Timestamp
import ntu.ntth.grandsoniq.core.auth.AdminRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Date

class FirestoreMappersTest {

    @Test
    fun `toEpochMillis handles Timestamp Date Long and null safely`() {
        val ts = Timestamp(1_700_000_000L, 500_000_000)
        assertEquals(1_700_000_000_500L, ts.toEpochMillis())

        val date = Date(1_700_000_123_000L)
        assertEquals(1_700_000_123_000L, date.toEpochMillis())

        assertEquals(123456L, 123456L.toEpochMillis())
        assertEquals(0L, null.toEpochMillis())
        assertNull(null.toEpochMillisOrNull())
    }

    @Test
    fun `mapToSong converts Firestore Timestamp and nested audioUrls without crashing`() {
        val ts = Timestamp(1_732_600_000L, 0)
        val raw = mapOf(
            "title" to "Bài Hát Mẫu",
            "artistName" to "Nghệ sĩ Mẫu",
            "audioUrl" to "https://example.com/song.mp3",
            "audioUrls" to mapOf(
                "normal" to "https://example.com/normal.mp3",
                "high" to "https://example.com/high.mp3",
                "lossless" to ""
            ),
            "duration" to 210_000L,
            "createdAt" to ts
        )

        val song = mapToSong(docId = "song_001", data = raw)

        assertEquals("song_001", song.id)
        assertEquals("Bài Hát Mẫu", song.title)
        assertEquals("https://example.com/high.mp3", song.audioUrls.high)
        assertEquals(210_000L, song.duration)
        assertEquals(1_732_600_000_000L, song.createdAt)
    }

    @Test
    fun `mapToSong supports multiple artistIds artistNames and playlistIds`() {
        val raw = mapOf(
            "title" to "Bản Song Ca",
            "artistIds" to listOf("art_001", "art_002"),
            "artistNames" to listOf("An Nhiên", "Hải Nam"),
            "playlistIds" to listOf("pl_001", "pl_002")
        )

        val song = mapToSong(docId = "song_collab", data = raw)

        assertEquals("art_001", song.artistId)
        assertEquals(listOf("art_001", "art_002"), song.artistIds)
        assertEquals("An Nhiên, Hải Nam", song.artistName)
        assertEquals(listOf("An Nhiên", "Hải Nam"), song.artistNames)
        assertEquals(listOf("pl_001", "pl_002"), song.playlistIds)
    }

    @Test
    fun `mapToUser converts Timestamp and nested settings with safe defaults`() {
        val created = Timestamp(1_732_600_000L, 250_000_000)
        val raw = mapOf(
            "displayName" to "Nguyễn Văn A",
            "email" to "demo@grandsoniq.app",
            "favoriteSongIds" to listOf("song_001"),
            "premiumUntil" to null,
            "settings" to mapOf(
                "audioQuality" to "lossless",
                "wifiOnlyDownload" to false
            ),
            "createdAt" to created
        )

        val user = mapToUser(docId = "user_demo_01", data = raw)

        assertEquals("user_demo_01", user.uid)
        assertNull(user.premiumUntil)
        assertEquals("lossless", user.settings.audioQuality)
        assertEquals(false, user.settings.wifiOnlyDownload)
        assertEquals(false, user.settings.dataSaver)
        assertEquals(1_732_600_000_250L, user.createdAt)
    }

    @Test
    fun `mapToUser parses listeningTier, adminRoles, managedArtistIds, and accountStatus safely`() {
        val raw = mapOf(
            "displayName" to "Artist Demo",
            "listeningTier" to "premium",
            "isPremium" to true,
            "adminRoles" to listOf("artist", "editor"),
            "managedArtistIds" to listOf("art_son_tung_m_tp"),
            "accountStatus" to "locked",
            "lockReason" to "Vi phạm"
        )

        val user = mapToUser(docId = "u_role_01", data = raw)

        assertEquals("premium", user.listeningTier)
        assertEquals(listOf(AdminRole.ARTIST, AdminRole.EDITOR), user.adminRoles)
        assertEquals(listOf("art_son_tung_m_tp"), user.managedArtistIds)
        assertEquals("locked", user.accountStatus)
        assertEquals("Vi phạm", user.lockReason)
    }

    @Test
    fun `mapToPlaylist parses memberRoles version updatedAt and lastEditedBy safely`() {
        val updatedTs = Timestamp(1_732_700_000L, 0)
        val raw = mapOf(
            "name" to "Nhạc cùng bạn bè",
            "ownerId" to "owner_1",
            "ownerName" to "Minh Anh",
            "songIds" to listOf("s1", "s2"),
            "isPublic" to false,
            "isCollaborative" to true,
            "collaboratorIds" to listOf("editor_1", "viewer_1"),
            "memberRoles" to mapOf(
                "editor_1" to "editor",
                "viewer_1" to "viewer"
            ),
            "version" to 4L,
            "updatedAt" to updatedTs,
            "lastEditedBy" to "editor_1"
        )

        val playlist = mapToPlaylist(docId = "pl_collab", data = raw)

        assertEquals("pl_collab", playlist.id)
        assertEquals(mapOf("editor_1" to "editor", "viewer_1" to "viewer"), playlist.memberRoles)
        assertEquals(4L, playlist.version)
        assertEquals(1_732_700_000_000L, playlist.updatedAt)
        assertEquals("editor_1", playlist.lastEditedBy)
        assertEquals(listOf("s1", "s2"), playlist.songIds)
    }
}
