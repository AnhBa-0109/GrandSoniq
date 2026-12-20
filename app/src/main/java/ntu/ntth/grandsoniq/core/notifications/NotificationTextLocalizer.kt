package ntu.ntth.grandsoniq.core.notifications

import android.content.Context
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.UserNotification

internal data class LocalizedNotificationText(
    val title: String,
    val body: String
)

/**
 * Chuẩn hóa và bản địa hóa nội dung thông báo theo ngôn ngữ hiện tại (VI / EN),
 * giúp cả thông báo đẩy mới lẫn thông báo đã lưu trong `user_notifications` tự chuyển
 * ngôn ngữ khi người dùng đổi giữa Tiếng Việt và English.
 */
internal object NotificationTextLocalizer {

    private val songTitleArtistFirstRegex = Regex(
        """^(.+?)\s+(?:vừa phát hành bài hát mới|released a new song)$""",
        RegexOption.IGNORE_CASE
    )
    private val songTitlePrefixRegex = Regex(
        """^(?:Bài hát mới từ|New song from|New track from)\s+(.+?)$""",
        RegexOption.IGNORE_CASE
    )
    private val songBodyRegex = Regex(
        """^(?:Nghe ngay|Listen to)\s+"([^"]+)"(?:\s+.*)?$""",
        RegexOption.IGNORE_CASE
    )

    private val albumTitleArtistFirstRegex = Regex(
        """^(.+?)\s+(?:vừa phát hành album mới|released a new album)$""",
        RegexOption.IGNORE_CASE
    )
    private val albumTitlePrefixRegex = Regex(
        """^(?:Album mới từ|New album from)\s+(.+?)$""",
        RegexOption.IGNORE_CASE
    )
    private val albumBodyRegex = Regex(
        """^(?:Khám phá album|Explore the album)\s+"([^"]+)"(?:\s+.*)?$""",
        RegexOption.IGNORE_CASE
    )

    private val premiumValidUntilRegex = Regex(
        """^(?:(Gói năm|Gói tháng)\s+có hiệu lực đến|Your\s+(Annual|Monthly)\s+plan is valid until)\s+([^.!]+)[.!]?.*$""",
        RegexOption.IGNORE_CASE
    )

    private val accountLockedBodyReasonRegex = Regex(
        """^(?:Tài khoản GrandSoniq của bạn đã bị khóa|Your GrandSoniq account has been locked):\s*(.+?)\.?$""",
        RegexOption.IGNORE_CASE
    )

    private val userFollowTitleRegex = Regex(
        """^(.+?)\s+(?:đã bắt đầu theo dõi bạn|started following you)$""",
        RegexOption.IGNORE_CASE
    )

    private val artistFollowTitleRegex = Regex(
        """^(.+?)\s+(?:đã theo dõi hồ sơ nghệ sĩ|followed artist)\s+(.+?)$""",
        RegexOption.IGNORE_CASE
    )

    private val reactionTitleRegex = Regex(
        """^(.+?)\s+(?:đã gửi biểu cảm|sent you a)\s+(.+?)(?:\s+(?:cho bạn|reaction))?$""",
        RegexOption.IGNORE_CASE
    )

    private val liveJamInviteTitleRegex = Regex(
        """^(.+?)\s+(?:mời bạn tham gia Live Jam|invited you to Live Jam)$""",
        RegexOption.IGNORE_CASE
    )

    private val collabAddedBodyRegex = Regex(
        """^(.+?)\s+(?:đã mời bạn tham gia playlist|invited you to playlist)\s+"([^"]+)"[.!]?$""",
        RegexOption.IGNORE_CASE
    )

    private val collabTrackTitleRegex = Regex(
        """^(?:Playlist\s+"([^"]+)"\s+có bài hát mới|New track in playlist\s+"([^"]+)")$""",
        RegexOption.IGNORE_CASE
    )

    private val collabTrackBodyRegex = Regex(
        """^(.+?)\s+(?:vừa thêm|just added)\s+"([^"]+)"[.!]?$""",
        RegexOption.IGNORE_CASE
    )

    private val submissionApprovedTitleRegex = Regex(
        """^(?:Nội dung\s+"([^"]+)"\s+đã được duyệt|"([^"]+)"\s+has been approved)$""",
        RegexOption.IGNORE_CASE
    )

    private val submissionRejectedTitleRegex = Regex(
        """^(?:Nội dung\s+"([^"]+)"\s+chưa được duyệt|"([^"]+)"\s+was not approved)$""",
        RegexOption.IGNORE_CASE
    )

    private val contentRemovedTitleRegex = Regex(
        """^(?:Nội dung\s+"([^"]+)"\s+đã bị gỡ|"([^"]+)"\s+has been removed)$""",
        RegexOption.IGNORE_CASE
    )

    private val reasonBodyRegex = Regex(
        """^(?:Lý do|Reason):\s*(.+?)$""",
        RegexOption.IGNORE_CASE
    )

    private val rolesUpdatedBodyRegex = Regex(
        """^(?:Quyền quản trị hiện tại|Active roles):\s*(.+?)\.?$""",
        RegexOption.IGNORE_CASE
    )

    private val reportHandledTitleRegex = Regex(
        """^(?:Báo cáo\s+"([^"]+)"\s+đã được xử lý|Report\s+"([^"]+)"\s+has been reviewed)$""",
        RegexOption.IGNORE_CASE
    )

    fun localize(context: Context, item: UserNotification): LocalizedNotificationText =
        localize(
            category = item.category,
            rawTitle = item.title,
            rawBody = item.body,
            stringProvider = { resId, args ->
                if (args.isEmpty()) context.getString(resId) else context.getString(resId, *args)
            }
        )

    fun localize(localeManager: AppLocaleManager, request: PushNavigationRequest): LocalizedNotificationText =
        localize(
            category = request.category,
            rawTitle = request.title,
            rawBody = request.body,
            stringProvider = { resId, args -> localeManager.getString(resId, *args) }
        )

    internal fun localize(
        category: PushNotificationCategory,
        rawTitle: String,
        rawBody: String,
        stringProvider: (Int, Array<out Any>) -> String
    ): LocalizedNotificationText {
        val titleTrimmed = rawTitle.trim()
        val bodyTrimmed = rawBody.trim()

        return when (category) {
            PushNotificationCategory.NEW_SONG -> {
                val artist = extractArtist(titleTrimmed, songTitleArtistFirstRegex, songTitlePrefixRegex)
                val resolvedTitle = when {
                    artist != null -> stringProvider(R.string.notif_new_song_title, arrayOf(artist))
                    isGenericNewSongTitle(titleTrimmed) -> stringProvider(
                        R.string.notif_new_song_title,
                        arrayOf(stringProvider(R.string.notif_followed_artist_fallback, emptyArray()))
                    )
                    else -> titleTrimmed.ifBlank { stringProvider(R.string.notif_new_song_fallback_title, emptyArray()) }
                }
                val songName = songBodyRegex.matchEntire(bodyTrimmed)?.groupValues?.getOrNull(1)?.trim()
                val resolvedBody = if (!songName.isNullOrBlank()) {
                    stringProvider(R.string.notif_new_song_body, arrayOf(songName))
                } else {
                    bodyTrimmed
                }
                LocalizedNotificationText(resolvedTitle, resolvedBody)
            }

            PushNotificationCategory.NEW_ALBUM -> {
                val artist = extractArtist(titleTrimmed, albumTitleArtistFirstRegex, albumTitlePrefixRegex)
                val resolvedTitle = when {
                    artist != null -> stringProvider(R.string.notif_new_album_title, arrayOf(artist))
                    isGenericNewAlbumTitle(titleTrimmed) -> stringProvider(
                        R.string.notif_new_album_title,
                        arrayOf(stringProvider(R.string.notif_followed_artist_fallback, emptyArray()))
                    )
                    else -> titleTrimmed.ifBlank { stringProvider(R.string.notif_new_album_fallback_title, emptyArray()) }
                }
                val albumName = albumBodyRegex.matchEntire(bodyTrimmed)?.groupValues?.getOrNull(1)?.trim()
                val resolvedBody = if (!albumName.isNullOrBlank()) {
                    stringProvider(R.string.notif_new_album_body, arrayOf(albumName))
                } else {
                    bodyTrimmed
                }
                LocalizedNotificationText(resolvedTitle, resolvedBody)
            }

            PushNotificationCategory.PREMIUM -> {
                val resolvedTitle = when {
                    titleTrimmed.equals("GrandSoniq Premium đã được kích hoạt", ignoreCase = true) ||
                        titleTrimmed.equals("GrandSoniq Premium is now active", ignoreCase = true) ->
                        stringProvider(R.string.notif_premium_activated_title, emptyArray())
                    titleTrimmed.isBlank() ||
                        titleTrimmed.equals("GrandSoniq Premium", ignoreCase = true) ->
                        stringProvider(R.string.notif_default_premium, emptyArray())
                    else -> titleTrimmed
                }
                val validMatch = premiumValidUntilRegex.matchEntire(bodyTrimmed)
                val resolvedBody = when {
                    bodyTrimmed.equals("Tài khoản của bạn đã được nâng cấp lên gói Premium.", ignoreCase = true) ||
                        bodyTrimmed.equals("Your account has been upgraded to Premium.", ignoreCase = true) ->
                        stringProvider(R.string.notif_premium_activated_body_generic, emptyArray())
                    validMatch != null -> {
                        val rawPlan = validMatch.groupValues[1].ifBlank { validMatch.groupValues[2] }
                        val isYearly = rawPlan.contains("năm", ignoreCase = true) ||
                            rawPlan.contains("annual", ignoreCase = true)
                        val planRes = if (isYearly) {
                            R.string.notif_premium_plan_yearly
                        } else {
                            R.string.notif_premium_plan_monthly
                        }
                        val planLabel = stringProvider(planRes, emptyArray())
                        val untilDate = validMatch.groupValues[3].trim()
                        stringProvider(R.string.notif_premium_activated_body_until, arrayOf(planLabel, untilDate))
                    }
                    else -> bodyTrimmed
                }
                LocalizedNotificationText(resolvedTitle, resolvedBody)
            }

            PushNotificationCategory.SECURITY -> {
                val resolvedTitle = when {
                    titleTrimmed.equals("Tài khoản tạm thời bị khóa", ignoreCase = true) ||
                        titleTrimmed.equals("Account temporarily locked", ignoreCase = true) ->
                        stringProvider(R.string.notif_account_locked_title, emptyArray())
                    titleTrimmed.equals("Tài khoản đã được mở khóa", ignoreCase = true) ||
                        titleTrimmed.equals("Account unlocked", ignoreCase = true) ->
                        stringProvider(R.string.notif_account_unlocked_title, emptyArray())
                    titleTrimmed.isBlank() ||
                        titleTrimmed.equals("Cảnh báo bảo mật GrandSoniq", ignoreCase = true) ||
                        titleTrimmed.equals("GrandSoniq Security Alert", ignoreCase = true) ->
                        stringProvider(R.string.notif_default_security, emptyArray())
                    else -> titleTrimmed
                }
                val lockReasonMatch = accountLockedBodyReasonRegex.matchEntire(bodyTrimmed)
                val resolvedBody = when {
                    lockReasonMatch != null -> stringProvider(
                        R.string.notif_account_locked_body_reason,
                        arrayOf(lockReasonMatch.groupValues[1].trim())
                    )
                    bodyTrimmed.equals("Tài khoản GrandSoniq của bạn đã bị khóa.", ignoreCase = true) ||
                        bodyTrimmed.equals("Your GrandSoniq account has been locked.", ignoreCase = true) ->
                        stringProvider(R.string.notif_account_locked_body, emptyArray())
                    bodyTrimmed.equals("Tài khoản GrandSoniq của bạn đã được kích hoạt trở lại.", ignoreCase = true) ||
                        bodyTrimmed.equals("Your GrandSoniq account has been reactivated.", ignoreCase = true) ->
                        stringProvider(R.string.notif_account_unlocked_body, emptyArray())
                    else -> bodyTrimmed
                }
                LocalizedNotificationText(resolvedTitle, resolvedBody)
            }

            PushNotificationCategory.ACCOUNT -> {
                val approvedMatch = submissionApprovedTitleRegex.matchEntire(titleTrimmed)
                val rejectedMatch = submissionRejectedTitleRegex.matchEntire(titleTrimmed)
                val removedMatch = contentRemovedTitleRegex.matchEntire(titleTrimmed)
                val reportMatch = reportHandledTitleRegex.matchEntire(titleTrimmed)
                val resolvedTitle = when {
                    approvedMatch != null -> {
                        val contentName = approvedMatch.groupValues[1].ifBlank { approvedMatch.groupValues[2] }
                        stringProvider(R.string.notif_submission_approved_title, arrayOf(contentName))
                    }
                    rejectedMatch != null -> {
                        val contentName = rejectedMatch.groupValues[1].ifBlank { rejectedMatch.groupValues[2] }
                        stringProvider(R.string.notif_submission_rejected_title, arrayOf(contentName))
                    }
                    removedMatch != null -> {
                        val contentName = removedMatch.groupValues[1].ifBlank { removedMatch.groupValues[2] }
                        stringProvider(R.string.notif_content_removed_title, arrayOf(contentName))
                    }
                    titleTrimmed.equals("Vai trò tài khoản đã được cập nhật", ignoreCase = true) ||
                        titleTrimmed.equals("Account roles updated", ignoreCase = true) ->
                        stringProvider(R.string.notif_roles_updated_title, emptyArray())
                    reportMatch != null -> {
                        val reportTitle = reportMatch.groupValues[1].ifBlank { reportMatch.groupValues[2] }
                        stringProvider(R.string.notif_report_handled_title, arrayOf(reportTitle))
                    }
                    titleTrimmed.isBlank() ||
                        titleTrimmed.equals("Thông báo tài khoản", ignoreCase = true) ||
                        titleTrimmed.equals("Account notification", ignoreCase = true) ->
                        stringProvider(R.string.notif_default_account, emptyArray())
                    else -> titleTrimmed
                }
                val reasonMatch = reasonBodyRegex.matchEntire(bodyTrimmed)
                val rolesMatch = rolesUpdatedBodyRegex.matchEntire(bodyTrimmed)
                val resolvedBody = when {
                    bodyTrimmed.equals("Nội dung của bạn đã xuất hiện công khai trên GrandSoniq.", ignoreCase = true) ||
                        bodyTrimmed.equals("Your submission is now live on GrandSoniq.", ignoreCase = true) ->
                        stringProvider(R.string.notif_submission_approved_body, emptyArray())
                    reasonMatch != null && removedMatch != null ->
                        stringProvider(R.string.notif_content_removed_body, arrayOf(reasonMatch.groupValues[1].trim()))
                    reasonMatch != null ->
                        stringProvider(R.string.notif_submission_rejected_body, arrayOf(reasonMatch.groupValues[1].trim()))
                    rolesMatch != null ->
                        stringProvider(R.string.notif_roles_updated_body, arrayOf(rolesMatch.groupValues[1].trim()))
                    bodyTrimmed.equals("Tài khoản của bạn đã trở về quyền người nghe tiêu chuẩn.", ignoreCase = true) ||
                        bodyTrimmed.equals("Your account has returned to standard listener permissions.", ignoreCase = true) ->
                        stringProvider(R.string.notif_roles_revoked_body, emptyArray())
                    else -> bodyTrimmed
                }
                LocalizedNotificationText(resolvedTitle, resolvedBody)
            }

            PushNotificationCategory.SOCIAL -> {
                val followMatch = userFollowTitleRegex.matchEntire(titleTrimmed)
                val artistFollowMatch = artistFollowTitleRegex.matchEntire(titleTrimmed)
                val reactionMatch = reactionTitleRegex.matchEntire(titleTrimmed)
                val liveJamMatch = liveJamInviteTitleRegex.matchEntire(titleTrimmed)
                val collabTrackTitle = collabTrackTitleRegex.matchEntire(titleTrimmed)
                val resolvedTitle = when {
                    followMatch != null ->
                        stringProvider(R.string.notif_user_follow_title, arrayOf(followMatch.groupValues[1].trim()))
                    artistFollowMatch != null ->
                        stringProvider(
                            R.string.notif_artist_follow_title,
                            arrayOf(artistFollowMatch.groupValues[1].trim(), artistFollowMatch.groupValues[2].trim())
                        )
                    reactionMatch != null ->
                        stringProvider(
                            R.string.notif_reaction_title,
                            arrayOf(reactionMatch.groupValues[1].trim(), reactionMatch.groupValues[2].trim())
                        )
                    liveJamMatch != null ->
                        stringProvider(R.string.notif_live_jam_invite_title, arrayOf(liveJamMatch.groupValues[1].trim()))
                    collabTrackTitle != null -> {
                        val plName = collabTrackTitle.groupValues[1].ifBlank { collabTrackTitle.groupValues[2] }.trim()
                        stringProvider(R.string.notif_collab_track_title, arrayOf(plName))
                    }
                    titleTrimmed.equals("Bạn được mời cộng tác playlist", ignoreCase = true) ||
                        titleTrimmed.equals("Playlist collaboration invite", ignoreCase = true) ->
                        stringProvider(R.string.notif_collab_added_title, emptyArray())
                    titleTrimmed.isBlank() ||
                        titleTrimmed.equals("Hoạt động bạn bè", ignoreCase = true) ||
                        titleTrimmed.equals("Social activity", ignoreCase = true) ->
                        stringProvider(R.string.notif_default_social, emptyArray())
                    else -> titleTrimmed
                }
                val collabAddedBody = collabAddedBodyRegex.matchEntire(bodyTrimmed)
                val collabTrackBody = collabTrackBodyRegex.matchEntire(bodyTrimmed)
                val resolvedBody = when {
                    bodyTrimmed.equals("Chạm để xem hồ sơ và kết nối lại.", ignoreCase = true) ||
                        bodyTrimmed.equals("Tap to view their profile and follow back.", ignoreCase = true) ->
                        stringProvider(R.string.notif_user_follow_body, emptyArray())
                    bodyTrimmed.equals("Lượt theo dõi nghệ sĩ của bạn vừa tăng thêm.", ignoreCase = true) ||
                        bodyTrimmed.equals("Your artist profile just gained a new follower.", ignoreCase = true) ->
                        stringProvider(R.string.notif_artist_follow_body, emptyArray())
                    bodyTrimmed.equals("Chạm để xem trang cá nhân của bạn bè.", ignoreCase = true) ||
                        bodyTrimmed.equals("Tap to view your friend's profile.", ignoreCase = true) ->
                        stringProvider(R.string.notif_reaction_body, emptyArray())
                    bodyTrimmed.equals("Vào nghe nhạc trực tiếp cùng phòng ngay!", ignoreCase = true) ||
                        bodyTrimmed.equals("Join the live listening room together now!", ignoreCase = true) ->
                        stringProvider(R.string.notif_live_jam_invite_body, emptyArray())
                    collabAddedBody != null ->
                        stringProvider(
                            R.string.notif_collab_added_body,
                            arrayOf(collabAddedBody.groupValues[1].trim(), collabAddedBody.groupValues[2].trim())
                        )
                    collabTrackBody != null ->
                        stringProvider(
                            R.string.notif_collab_track_body,
                            arrayOf(collabTrackBody.groupValues[1].trim(), collabTrackBody.groupValues[2].trim())
                        )
                    else -> bodyTrimmed
                }
                LocalizedNotificationText(resolvedTitle, resolvedBody)
            }

            PushNotificationCategory.SYSTEM -> {
                val resolvedTitle = if (
                    titleTrimmed.isBlank() ||
                    titleTrimmed.equals("Thông báo từ GrandSoniq", ignoreCase = true) ||
                    titleTrimmed.equals("GrandSoniq Notification", ignoreCase = true)
                ) {
                    stringProvider(R.string.notif_default_system, emptyArray())
                } else {
                    titleTrimmed
                }
                LocalizedNotificationText(resolvedTitle, bodyTrimmed)
            }
        }
    }

    private fun extractArtist(
        title: String,
        artistFirstRegex: Regex,
        prefixRegex: Regex
    ): String? {
        val m1 = artistFirstRegex.matchEntire(title)?.groupValues?.getOrNull(1)?.trim()
        if (!m1.isNullOrBlank()) return m1
        val m2 = prefixRegex.matchEntire(title)?.groupValues?.getOrNull(1)?.trim()
        if (!m2.isNullOrBlank()) return m2
        return null
    }

    private fun isGenericNewSongTitle(title: String): Boolean =
        title.isBlank() ||
            title.equals("Bài hát mới phát hành", ignoreCase = true) ||
            title.equals("Bài hát mới", ignoreCase = true) ||
            title.equals("New track", ignoreCase = true) ||
            title.equals("New song released", ignoreCase = true)

    private fun isGenericNewAlbumTitle(title: String): Boolean =
        title.isBlank() ||
            title.equals("Album mới phát hành", ignoreCase = true) ||
            title.equals("Album mới", ignoreCase = true) ||
            title.equals("New album", ignoreCase = true) ||
            title.equals("New album released", ignoreCase = true)
}
