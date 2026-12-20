package ntu.ntth.grandsoniq.core.notifications

import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.database.NotificationPreferences
import ntu.ntth.grandsoniq.core.network.FirestoreSchemaGuard
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.UserNotificationFields
import ntu.ntth.grandsoniq.core.network.mapToUserNotification
import ntu.ntth.grandsoniq.feature.social.data.SocialRepository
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

    @Test
    fun `social category, follow payloads, and cross-user notification documents remain strictly snake_case`() {
        assertEquals(PushNotificationCategory.SOCIAL, PushNotificationCategory.fromWireKey("follow"))
        assertEquals(PushNotificationCategory.SOCIAL, PushNotificationCategory.fromWireKey("social"))
        assertEquals(GrandSoniqNotificationChannels.CHANNEL_SOCIAL, PushNotificationCategory.SOCIAL.channelId)

        val mutedAll = NotificationPreferences(
            accountSecurityEnabled = false,
            newReleasesEnabled = false,
            premiumUpdatesEnabled = false,
            systemAnnouncementsEnabled = false
        )
        assertFalse(PushNotificationParser.isCategoryAllowed(PushNotificationCategory.SOCIAL, mutedAll))

        val followReq = SocialRepository.buildFollowNotification(
            followerUid = "user_a",
            followerName = "Minh Anh"
        )
        assertEquals(PushNotificationCategory.SOCIAL, followReq.category)
        assertEquals("follow_user_a", followReq.notificationId)
        assertEquals("user_a", followReq.actorUid)
        assertEquals("user-profile/user_a", followReq.targetRoute)

        val payload = FirestoreUserNotificationRepository.buildNotificationPayload(
            docId = "user_b__follow_user_a",
            targetUid = "user_b",
            cleanDedup = "follow_user_a",
            request = followReq,
            source = "social",
            actorUid = "user_a",
            createdAtValue = 1_760_000_000_000L
        )
        assertTrue(FirestoreSchemaGuard.findInvalidKeys(payload).isEmpty())
        assertEquals("user_b", payload[UserNotificationFields.USER_ID])
        assertEquals("user_a", payload[UserNotificationFields.ACTOR_UID])
        assertEquals("social", payload[UserNotificationFields.TYPE])
        assertEquals(false, payload[UserNotificationFields.IS_READ])
        assertEquals("user-profile/user_a", payload[UserNotificationFields.TARGET_ROUTE])

        val mapped = mapToUserNotification(docId = "user_b__follow_user_a", data = payload)
        assertEquals("user_a", mapped.actorUid)
        assertEquals(PushNotificationCategory.SOCIAL, mapped.category)
        assertEquals("user-profile/user_a", mapped.targetRoute)
    }

    @Test
    fun `NotificationTextLocalizer translates follow, Live Jam, and submission notifications between VI and EN`() {
        val enProvider: (Int, Array<out Any>) -> String = { resId, args ->
            when (resId) {
                R.string.notif_user_follow_title -> "${args[0]} started following you"
                R.string.notif_user_follow_body -> "Tap to view their profile and follow back."
                R.string.notif_live_jam_invite_title -> "${args[0]} invited you to Live Jam"
                R.string.notif_live_jam_invite_body -> "Join the live listening room together now!"
                R.string.notif_submission_approved_title -> "\"${args[0]}\" has been approved"
                R.string.notif_submission_approved_body -> "Your submission is now live on GrandSoniq."
                else -> ""
            }
        }
        val viProvider: (Int, Array<out Any>) -> String = { resId, args ->
            when (resId) {
                R.string.notif_user_follow_title -> "${args[0]} đã bắt đầu theo dõi bạn"
                R.string.notif_user_follow_body -> "Chạm để xem hồ sơ và kết nối lại."
                R.string.notif_live_jam_invite_title -> "${args[0]} mời bạn tham gia Live Jam"
                R.string.notif_live_jam_invite_body -> "Vào nghe nhạc trực tiếp cùng phòng ngay!"
                R.string.notif_submission_approved_title -> "Nội dung \"${args[0]}\" đã được duyệt"
                R.string.notif_submission_approved_body -> "Nội dung của bạn đã xuất hiện công khai trên GrandSoniq."
                else -> ""
            }
        }

        val followEn = NotificationTextLocalizer.localize(
            category = PushNotificationCategory.SOCIAL,
            rawTitle = "Minh Anh đã bắt đầu theo dõi bạn",
            rawBody = "Chạm để xem hồ sơ và kết nối lại.",
            stringProvider = enProvider
        )
        assertEquals("Minh Anh started following you", followEn.title)
        assertEquals("Tap to view their profile and follow back.", followEn.body)

        val jamVi = NotificationTextLocalizer.localize(
            category = PushNotificationCategory.SOCIAL,
            rawTitle = "Minh Anh invited you to Live Jam",
            rawBody = "Join the live listening room together now!",
            stringProvider = viProvider
        )
        assertEquals("Minh Anh mời bạn tham gia Live Jam", jamVi.title)
        assertEquals("Vào nghe nhạc trực tiếp cùng phòng ngay!", jamVi.body)

        val approvedEn = NotificationTextLocalizer.localize(
            category = PushNotificationCategory.ACCOUNT,
            rawTitle = "Nội dung \"Đêm Nay\" đã được duyệt",
            rawBody = "Nội dung của bạn đã xuất hiện công khai trên GrandSoniq.",
            stringProvider = enProvider
        )
        assertEquals("\"Đêm Nay\" has been approved", approvedEn.title)
        assertEquals("Your submission is now live on GrandSoniq.", approvedEn.body)
    }
}
