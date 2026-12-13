package ntu.ntth.grandsoniq.core.notifications

import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.database.NotificationPreferences
import ntu.ntth.grandsoniq.core.network.mapToUserNotification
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

    @Test
    fun `mapToUserNotification preserves read state, category, and navigation fields`() {
        val mapped = mapToUserNotification(
            docId = "u1__new_album_alb_1",
            data = mapOf(
                "user_id" to "u1",
                "dedup_key" to "new_album_alb_1",
                "type" to "new_album",
                "title" to "Album mới",
                "body" to "Khám phá ngay",
                "album_id" to "alb_1",
                "artist_id" to "art_1",
                "is_read" to true,
                "created_at" to 1_750_000_000_000L,
                "read_at" to 1_750_000_120_000L
            )
        )
        assertEquals("u1__new_album_alb_1", mapped.id)
        assertEquals("u1", mapped.userId)
        assertEquals(PushNotificationCategory.NEW_ALBUM, mapped.category)
        assertEquals("alb_1", mapped.albumId)
        assertEquals("art_1", mapped.artistId)
        assertTrue(mapped.isRead)
        assertEquals(1_750_000_000_000L, mapped.createdAtMs)
        assertEquals(1_750_000_120_000L, mapped.readAtMs)

        val navReq = mapped.toPushNavigationRequest(seq = 42L)
        assertEquals("new_album_alb_1", navReq.notificationId)
        assertEquals(PushNotificationCategory.NEW_ALBUM, navReq.category)
        assertEquals("alb_1", navReq.albumId)
    }

    @Test
    fun `sanitizeDedupKey and buildNotificationDocId produce deterministic composite ids`() {
        val clean = FirestoreUserNotificationRepository.sanitizeDedupKey("new_song:abc/123")
        assertEquals("new_song_abc_123", clean)
        assertEquals(
            "uid_99__new_song_abc_123",
            FirestoreUserNotificationRepository.buildNotificationDocId("uid_99", clean)
        )
    }

    @Test
    fun `NotificationTextLocalizer converts saved VI and EN release notifications to active language`() {
        val enProvider: (Int, Array<out Any>) -> String = { resId, args ->
            when (resId) {
                R.string.notif_new_song_title -> "${args[0]} released a new song"
                R.string.notif_new_song_body -> "Listen to \"${args[0]}\" on GrandSoniq now."
                R.string.notif_new_album_title -> "${args[0]} released a new album"
                R.string.notif_new_album_body -> "Explore the album \"${args[0]}\" today."
                R.string.notif_followed_artist_fallback -> "An artist you follow"
                else -> ""
            }
        }
        val viProvider: (Int, Array<out Any>) -> String = { resId, args ->
            when (resId) {
                R.string.notif_new_song_title -> "${args[0]} vừa phát hành bài hát mới"
                R.string.notif_new_song_body -> "Nghe ngay \"${args[0]}\" trên GrandSoniq."
                R.string.notif_new_album_title -> "${args[0]} vừa phát hành album mới"
                R.string.notif_new_album_body -> "Khám phá album \"${args[0]}\" ngay hôm nay."
                R.string.notif_followed_artist_fallback -> "Nghệ sĩ bạn theo dõi"
                else -> ""
            }
        }

        val viSongToEn = NotificationTextLocalizer.localize(
            category = PushNotificationCategory.NEW_SONG,
            rawTitle = "Bích Phương vừa phát hành bài hát mới",
            rawBody = "Nghe ngay \"Bùa Yêu\" trên GrandSoniq.",
            stringProvider = enProvider
        )
        assertEquals("Bích Phương released a new song", viSongToEn.title)
        assertEquals("Listen to \"Bùa Yêu\" on GrandSoniq now.", viSongToEn.body)

        val enAlbumToVi = NotificationTextLocalizer.localize(
            category = PushNotificationCategory.NEW_ALBUM,
            rawTitle = "Phương Mỹ Chi, DTAP released a new album",
            rawBody = "Explore the album \"Vũ Trụ Cò Bay\" today.",
            stringProvider = viProvider
        )
        assertEquals("Phương Mỹ Chi, DTAP vừa phát hành album mới", enAlbumToVi.title)
        assertEquals("Khám phá album \"Vũ Trụ Cò Bay\" ngay hôm nay.", enAlbumToVi.body)
    }
}
