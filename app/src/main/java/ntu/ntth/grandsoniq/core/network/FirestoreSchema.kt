package ntu.ntth.grandsoniq.core.network

/**
 * Hằng số chuẩn cho **32 Root Collections `snake_case`** (31 bảng chuẩn hóa 3NF + bảng #32 `user_notifications`)
 * và các tên trường trên Cloud Firestore (`grandsoniq`).
 */
object FirestoreSchema {

    const val WHERE_IN_LIMIT: Int = 10

    fun compositeId(vararg parts: String): String =
        parts.joinToString("__") { it.trim() }

    object Collections {
        // Nhóm A: Tài khoản, Quyền, Cài đặt, OTP, Thiết bị, Publisher & Lịch sử thông báo
        const val USERS = "users"
        const val USER_ROLES = "user_roles"
        const val USER_SETTINGS = "user_settings"
        const val PROFILE_VISIBILITY = "profile_visibility"
        const val USER_DEVICES = "user_devices"
        const val USER_NOTIFICATIONS = "user_notifications"
        const val EMAIL_VERIFICATIONS = "email_verifications"
        const val EMAIL_VERIFICATION_LIMITS = "email_verification_limits"
        const val PUBLISHERS = "publishers"

        // Nhóm B: Kho nhạc & Chất lượng phát
        const val GENRES = "genres"
        const val ARTISTS = "artists"
        const val ALBUMS = "albums"
        const val SONGS = "songs"
        const val SONG_ARTISTS = "song_artists"
        const val SONG_AUDIO_TIERS = "song_audio_tiers"

        // Nhóm C: Playlist & Tương tác N-N
        const val PLAYLISTS = "playlists"
        const val PLAYLIST_SONGS = "playlist_songs"
        const val PLAYLIST_MEMBERS = "playlist_members"
        const val USER_FAVORITE_SONGS = "user_favorite_songs"
        const val USER_RECENT_PLAYS = "user_recent_plays"
        const val USER_FOLLOWING_ARTISTS = "user_following_artists"
        const val USER_FOLLOWING_PUBLISHERS = "user_following_publishers"
        const val USER_FOLLOWING_USERS = "user_following_users"
        const val USER_SAVED_ALBUMS = "user_saved_albums"
        const val USER_SAVED_PLAYLISTS = "user_saved_playlists"

        // Nhóm D: Phòng nghe chung Live Jam
        const val LISTENING_ROOMS = "listening_rooms"
        const val ROOM_MEMBERS = "room_members"
        const val ROOM_QUEUE = "room_queue"

        // Nhóm E: Thanh toán & Gói dịch vụ
        const val PAYMENT_ORDERS = "payment_orders"
        const val SUBSCRIPTIONS = "subscriptions"
        const val TIER_POLICIES = "tier_policies"
        const val USER_DAILY_USAGE = "user_daily_usage"

        // Nhóm F: Góp ý, Banner, Audit Log & Nhật ký GDPR
        const val HOME_BANNERS = "home_banners"
        const val AUDIT_LOGS = "audit_logs"
        const val FEEDBACK_REPORTS = "feedback_reports"
        const val DATA_EXPORT_LOGS = "data_export_logs"
    }

    object ModerationKeys {
        const val DRAFT = "draft"
        const val PENDING = "pending"
        const val APPROVED = "approved"
        const val REJECTED = "rejected"
        const val REMOVED = "removed"
    }

    object ArtistRoles {
        const val PRIMARY = "primary"
        const val FEATURED = "featured"
    }

    object AudioTiers {
        const val NORMAL = "normal"
        const val HIGH = "high"
        const val LOSSLESS = "lossless"
    }

    object UserSettingsFields {
        const val USER_ID = "user_id"
        const val LANGUAGE_CODE = "language_code"
        const val AUDIO_QUALITY = "audio_quality"
        const val WIFI_ONLY_DOWNLOAD = "wifi_only_download"
        const val DATA_SAVER = "data_saver"
        const val IS_PRIVATE_LISTENING = "is_private_listening"
        const val NOTIF_ACCOUNT_SECURITY = "notif_account_security"
        const val NOTIF_NEW_RELEASES = "notif_new_releases"
        const val NOTIF_PREMIUM_UPDATES = "notif_premium_updates"
        const val NOTIF_SYSTEM_ANNOUNCEMENTS = "notif_system_announcements"
        const val UPDATED_AT = "updated_at"
    }

    object UserDeviceFields {
        const val DEVICE_ID = "device_id"
        const val USER_ID = "user_id"
        const val FCM_TOKEN = "fcm_token"
        const val SESSION_TOKEN = "session_token"
        const val DEVICE_NAME = "device_name"
        const val MANUFACTURER = "manufacturer"
        const val MODEL = "model"
        const val OS_VERSION = "os_version"
        const val APP_VERSION = "app_version"
        const val PLATFORM = "platform"
        const val SESSION_STATUS = "session_status"
        const val SIGNED_IN_AT = "signed_in_at"
        const val LAST_ACTIVE_AT = "last_active_at"
        const val REVOKED_AT = "revoked_at"
        const val REVOKED_BY_DEVICE_ID = "revoked_by_device_id"
        const val REVOKED_BY_DEVICE_NAME = "revoked_by_device_name"
        const val UPDATED_AT = "updated_at"
    }

    object UserNotificationFields {
        const val ID = "id"
        const val USER_ID = "user_id"
        const val ACTOR_UID = "actor_uid"
        const val DEDUP_KEY = "dedup_key"
        const val TYPE = "type"
        const val TITLE = "title"
        const val BODY = "body"
        const val SONG_ID = "song_id"
        const val ALBUM_ID = "album_id"
        const val ARTIST_ID = "artist_id"
        const val PLAYLIST_ID = "playlist_id"
        const val TARGET_ROUTE = "target_route"
        const val IS_CRITICAL = "is_critical"
        const val SOURCE = "source"
        const val IS_READ = "is_read"
        const val READ_AT = "read_at"
        const val CREATED_AT = "created_at"
    }

    object NotificationSources {
        const val FCM = "fcm"
        const val RELEASE_MONITOR = "release_monitor"
        const val CLOUD_FUNCTION = "cloud_function"
        const val SOCIAL = "social"
        const val GOVERNANCE = "governance"
        const val BILLING = "billing"
        const val SYSTEM = "system"
    }

    object PublisherFields {
        const val ID = "id"
        const val NAME = "name"
        const val REPRESENTATIVE_UID = "representative_uid"
        const val LOGO_URL = "logo_url"
        const val IS_VERIFIED = "is_verified"
        const val STATUS = "status"
        const val CREATED_AT = "created_at"
    }

    object GenreFields {
        const val ID = "id"
        const val NAME = "name"
    }

    object ArtistFields {
        const val ID = "id"
        const val NAME = "name"
        const val BIO = "bio"
        const val AVATAR_URL = "avatar_url"
        const val COVER_URL = "cover_url"
        const val IS_VERIFIED = "is_verified"
        const val UPDATED_AT = "updated_at"
    }

    object AlbumFields {
        const val ID = "id"
        const val TITLE = "title"
        const val ARTIST_ID = "artist_id"
        const val PUBLISHER_ID = "publisher_id"
        const val COVER_URL = "cover_url"
        const val RELEASE_DATE = "release_date"
        const val MODERATION_STATUS = "moderation_status"
        const val SUBMITTED_BY_UID = "submitted_by_uid"
        const val REVIEWED_BY = "reviewed_by"
        const val REVIEWED_AT = "reviewed_at"
        const val REVIEW_NOTE = "review_note"
        const val CREATED_AT = "created_at"
    }

    object SongFields {
        const val ID = "id"
        const val TITLE = "title"
        const val GENRE_ID = "genre_id"
        const val MOOD = "mood"
        const val BPM = "bpm"
        const val VIBE_TAGS = "vibe_tags"
        const val ALBUM_ID = "album_id"
        const val TRACK_NUMBER = "track_number"
        const val PUBLISHER_ID = "publisher_id"
        const val COVER_URL = "cover_url"
        const val SHORT_VIDEO_URL = "short_video_url"
        const val DURATION_MS = "duration_ms"
        const val RELEASE_AT = "release_at"
        const val PLAY_COUNT = "play_count"
        const val LYRICS = "lyrics"
        const val IS_PREMIUM = "is_premium"
        const val MODERATION_STATUS = "moderation_status"
        const val SUBMITTED_BY_UID = "submitted_by_uid"
        const val REVIEWED_BY = "reviewed_by"
        const val REVIEWED_AT = "reviewed_at"
        const val REVIEW_NOTE = "review_note"
        const val CREATED_AT = "created_at"
    }

    object SongArtistFields {
        const val SONG_ID = "song_id"
        const val ARTIST_ID = "artist_id"
        const val ARTIST_ROLE = "artist_role"
        const val ROLE = "role"
        const val POSITION = "position"
    }

    object SongAudioTierFields {
        const val SONG_ID = "song_id"
        const val QUALITY_TIER = "quality_tier"
        const val AUDIO_URL = "audio_url"
        const val BITRATE_KBPS = "bitrate_kbps"
        const val REQUIRES_PREMIUM = "requires_premium"
    }

    object PlaylistFields {
        const val ID = "id"
        const val NAME = "name"
        const val DESCRIPTION = "description"
        const val OWNER_ID = "owner_id"
        const val COVER_URL = "cover_url"
        const val CATEGORY = "category"
        const val IS_PUBLIC = "is_public"
        const val IS_COLLABORATIVE = "is_collaborative"
        const val LAST_EDITED_BY = "last_edited_by"
        const val CREATED_AT = "created_at"
        const val UPDATED_AT = "updated_at"
    }

    object PlaylistSongFields {
        const val PLAYLIST_ID = "playlist_id"
        const val SONG_ID = "song_id"
        const val POSITION = "position"
        const val ADDED_BY = "added_by"
        const val ADDED_AT = "added_at"
    }

    object PlaylistMemberFields {
        const val PLAYLIST_ID = "playlist_id"
        const val USER_ID = "user_id"
        const val MEMBER_ROLE = "member_role"
        const val JOINED_AT = "joined_at"
    }

    object LibraryRelationFields {
        const val USER_ID = "user_id"
        const val SONG_ID = "song_id"
        const val ARTIST_ID = "artist_id"
        const val PUBLISHER_ID = "publisher_id"
        const val ALBUM_ID = "album_id"
        const val PLAYLIST_ID = "playlist_id"
        const val FOLLOWER_UID = "follower_uid"
        const val TARGET_UID = "target_uid"
        const val IS_PINNED = "is_pinned"
        const val PLAYED_AT = "played_at"
        const val PLAY_COUNT_BY_USER = "play_count_by_user"
        const val CREATED_AT = "created_at"
    }

    object HomeBannerFields {
        const val ID = "id"
        const val TITLE = "title"
        const val SUBTITLE = "subtitle"
        const val DETAIL_CONTENT = "detail_content"
        const val IMAGE_URL = "image_url"
        const val ATTACHMENT_URL = "attachment_url"
        const val ATTACHMENT_NAME = "attachment_name"
        const val ATTACHMENT_MIME_TYPE = "attachment_mime_type"
        const val TARGET_TYPE = "target_type"
        const val TARGET_ID = "target_id"
        const val PRIORITY = "priority"
        const val IS_ACTIVE = "is_active"
        const val UPDATED_BY = "updated_by"
        const val UPDATED_AT = "updated_at"
    }
}
