package ntu.ntth.grandsoniq.core.notifications

import ntu.ntth.grandsoniq.core.database.NotificationPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GrandSoniqNotificationTest {

    @Test
    fun `fromDataMap parses song and album payloads into matching categories`() {
        val songPayload = PushNotificationParser.fromDataMap(
            mapOf(
                "notificationId" to "notif_1",
                "type" to "new_song",
                "title" to "Bài hát mới từ Sơn Tùng",
                "body" to "Nghe ngay ca khúc vừa phát hành",
                "songId" to "song_99"
            )
        )
        assertEquals(PushNotificationCategory.NEW_SONG, songPayload.category)
        assertEquals(GrandSoniqNotificationChannels.CHANNEL_MUSIC_RELEASES, songPayload.category.channelId)
        assertEquals("song_99", songPayload.songId)

        val albumPayload = PushNotificationParser.fromDataMap(
            mapOf("type" to "new_album", "albumId" to "alb_12")
        )
        assertEquals(PushNotificationCategory.NEW_ALBUM, albumPayload.category)
        assertEquals("Album mới phát hành", albumPayload.title)
        assertEquals("alb_12", albumPayload.albumId)
    }

    @Test
    fun `isCategoryAllowed respects user notification toggles while preserving critical security`() {
        val mutedAll = NotificationPreferences(
            accountSecurityEnabled = false,
            newReleasesEnabled = false,
            premiumUpdatesEnabled = false,
            systemAnnouncementsEnabled = false
        )
        assertFalse(PushNotificationParser.isCategoryAllowed(PushNotificationCategory.NEW_SONG, mutedAll))
        assertFalse(PushNotificationParser.isCategoryAllowed(PushNotificationCategory.PREMIUM, mutedAll))
        assertFalse(PushNotificationParser.isCategoryAllowed(PushNotificationCategory.SYSTEM, mutedAll))
        assertFalse(PushNotificationParser.isCategoryAllowed(PushNotificationCategory.ACCOUNT, mutedAll))
        assertTrue(
            PushNotificationParser.isCategoryAllowed(
                PushNotificationCategory.SECURITY,
                mutedAll,
                isCritical = true
            )
        )
    }
}
