package ntu.ntth.grandsoniq.core.ui.icons

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme

/**
 * Hệ thống 5 bộ Icon thiết kế riêng cho GrandSoniq (thay thế hoàn toàn Material Icons mặc định):
 * 1. [Nav] — Điều hướng & Khung màn hình
 * 2. [Media] — Trình phát nhạc, Sóng âm & Thiết bị nghe
 * 3. [Actions] — Tìm kiếm, Thư viện, Tải xuống & Chia sẻ
 * 4. [Account] — Tài khoản, Thông báo, Bảo mật & Cài đặt
 * 5. [Status] — Trạng thái mạng, Hạn mức & Phản hồi
 */
object GrandSoniqIcons {
    val Nav = GrandSoniqNavIcons
    val Media = GrandSoniqMediaIcons
    val Actions = GrandSoniqActionIcons
    val Account = GrandSoniqAccountIcons
    val Status = GrandSoniqStatusIcons

    // Navigation & Chrome
    val Home: ImageVector get() = Nav.Home
    val Discover: ImageVector get() = Nav.Discover
    val Library: ImageVector get() = Nav.Library
    val Friends: ImageVector get() = Nav.Friends
    val Back: ImageVector get() = Nav.Back
    val ArrowForward: ImageVector get() = Nav.ArrowForward
    val ChevronRight: ImageVector get() = Nav.ChevronRight
    val ChevronDown: ImageVector get() = Nav.ChevronDown
    val ArrowDownward: ImageVector get() = Nav.ArrowDownward
    val ArrowDropDown: ImageVector get() = Nav.ArrowDropDown
    val Close: ImageVector get() = Nav.Close
    val MoreVert: ImageVector get() = Nav.MoreVert
    val MoreHoriz: ImageVector get() = Nav.MoreHoriz
    val DragHandle: ImageVector get() = Nav.DragHandle
    val OpenInFull: ImageVector get() = Nav.OpenInFull
    val OpenInBrowser: ImageVector get() = Nav.OpenInBrowser
    val SwapVert: ImageVector get() = Nav.SwapVert
    val Widget: ImageVector get() = Nav.Widget

    // Media & Audio
    val Play: ImageVector get() = Media.Play
    val Pause: ImageVector get() = Media.Pause
    val Stop: ImageVector get() = Media.Stop
    val SkipNext: ImageVector get() = Media.SkipNext
    val SkipPrevious: ImageVector get() = Media.SkipPrevious
    val Shuffle: ImageVector get() = Media.Shuffle
    val Repeat: ImageVector get() = Media.Repeat
    val RepeatOne: ImageVector get() = Media.RepeatOne
    val MusicNote: ImageVector get() = Media.MusicNote
    val Album: ImageVector get() = Media.Album
    val QueueMusic: ImageVector get() = Media.QueueMusic
    val PlaylistAdd: ImageVector get() = Media.PlaylistAdd
    val PlaylistPlay: ImageVector get() = Media.PlaylistPlay
    val LibraryMusic: ImageVector get() = Media.LibraryMusic
    val Lyrics: ImageVector get() = Media.Lyrics
    val Equalizer: ImageVector get() = Media.Equalizer
    val AudioWave: ImageVector get() = Media.AudioWave
    val Headphones: ImageVector get() = Media.Headphones
    val BluetoothAudio: ImageVector get() = Media.BluetoothAudio
    val VolumeUp: ImageVector get() = Media.VolumeUp
    val Mic: ImageVector get() = Media.Mic
    val MicFilled: ImageVector get() = Media.MicFilled
    val Speed: ImageVector get() = Media.Speed
    val SleepTimer: ImageVector get() = Media.SleepTimer
    val Alarm: ImageVector get() = Media.Alarm
    val TimerOff: ImageVector get() = Media.TimerOff
    val Schedule: ImageVector get() = Media.Schedule

    // Actions & Library
    val Search: ImageVector get() = Actions.Search
    val Add: ImageVector get() = Actions.Add
    val AddCircle: ImageVector get() = Actions.AddCircle
    val Edit: ImageVector get() = Actions.Edit
    val Delete: ImageVector get() = Actions.Delete
    val DeleteSweep: ImageVector get() = Actions.DeleteSweep
    val Share: ImageVector get() = Actions.Share
    val Link: ImageVector get() = Actions.Link
    val Download: ImageVector get() = Actions.Download
    val DownloadDone: ImageVector get() = Actions.DownloadDone
    val DownloadCircleOutline: ImageVector get() = Actions.DownloadCircleOutline
    val ArrowCircleDownFilled: ImageVector get() = Actions.ArrowCircleDownFilled
    val CloudDownload: ImageVector get() = Actions.CloudDownload
    val CloudOff: ImageVector get() = Actions.CloudOff
    val BookmarkAdd: ImageVector get() = Actions.BookmarkAdd
    val BookmarkAdded: ImageVector get() = Actions.BookmarkAdded
    val FavoriteFilled: ImageVector get() = Actions.FavoriteFilled
    val FavoriteOutline: ImageVector get() = Actions.FavoriteOutline
    val Check: ImageVector get() = Actions.Check
    val CheckCircle: ImageVector get() = Actions.CheckCircle
    val CheckBox: ImageVector get() = Actions.CheckBox
    val Checklist: ImageVector get() = Actions.Checklist
    val DoneAll: ImageVector get() = Actions.DoneAll
    val Refresh: ImageVector get() = Actions.Refresh
    val AddPhoto: ImageVector get() = Actions.AddPhoto
    val Camera: ImageVector get() = Actions.Camera
    val FolderOpen: ImageVector get() = Actions.FolderOpen
    val FormatQuote: ImageVector get() = Actions.FormatQuote
    val Message: ImageVector get() = Actions.Message
    val Sms: ImageVector get() = Actions.Sms

    // Account, Social & Security
    val Person: ImageVector get() = Account.Person
    val PersonOutline: ImageVector get() = Account.PersonOutline
    val PersonAdd: ImageVector get() = Account.PersonAdd
    val Group: ImageVector get() = Account.Group
    val Notifications: ImageVector get() = Account.Notifications
    val NotificationsActive: ImageVector get() = Account.NotificationsActive
    val NotificationsOff: ImageVector get() = Account.NotificationsOff
    val Email: ImageVector get() = Account.Email
    val MarkEmailRead: ImageVector get() = Account.MarkEmailRead
    val MarkEmailUnread: ImageVector get() = Account.MarkEmailUnread
    val Lock: ImageVector get() = Account.Lock
    val Security: ImageVector get() = Account.Security
    val Verified: ImageVector get() = Account.VerifiedBadge
    val Premium: ImageVector get() = Account.Premium
    val Sparkle: ImageVector get() = Account.Sparkle
    val Public: ImageVector get() = Account.Public
    val Settings: ImageVector get() = Account.Settings
    val Language: ImageVector get() = Account.Language
    val ManageAccounts: ImageVector get() = Account.ManageAccounts
    val Logout: ImageVector get() = Account.Logout
    val History: ImageVector get() = Account.History
    val Calendar: ImageVector get() = Account.Calendar
    val Visibility: ImageVector get() = Account.Visibility
    val VisibilityOff: ImageVector get() = Account.VisibilityOff
    val Phone: ImageVector get() = Account.Phone
    val Receipt: ImageVector get() = Account.Receipt

    // Status & Feedback
    val Info: ImageVector get() = Status.Info
    val Help: ImageVector get() = Status.Help
    val Warning: ImageVector get() = Status.Warning
    val Error: ImageVector get() = Status.Error
    val Campaign: ImageVector get() = Status.Campaign
    val Wifi: ImageVector get() = Status.Wifi
    val WifiOff: ImageVector get() = Status.WifiOff
    val Hourglass: ImageVector get() = Status.Hourglass
    val Infinity: ImageVector get() = Status.Infinity

    /** Danh sách toàn bộ icon theo từng bộ để kiểm thử và xem trước. */
    fun allSets(): Map<String, List<Pair<String, ImageVector>>> = linkedMapOf(
        "Navigation" to Nav.allIcons,
        "Media" to Media.allIcons,
        "Actions" to Actions.allIcons,
        "Account" to Account.allIcons,
        "Status" to Status.allIcons
    )
}

@Composable
internal fun GrandSoniqIconSetPreviewPane(
    title: String,
    icons: List<Pair<String, ImageVector>>
) {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(
            modifier = Modifier
                .background(GrandSoniqBackground)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GrandSoniqIconSetSection(title = title, icons = icons)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GrandSoniqIconSetSection(
    title: String,
    icons: List<Pair<String, ImageVector>>
) {
    Text(
        text = title,
        color = GrandSoniqAccent,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold
    )
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        icons.forEach { (label, vector) ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .widthIn(min = 78.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(GrandSoniqPanel)
                    .border(1.dp, GrandSoniqDivider, RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = vector,
                    contentDescription = label,
                    tint = GrandSoniqTextPrimary,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = label,
                    color = GrandSoniqTextMuted,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Preview(name = "All GrandSoniq Icons", showBackground = true, backgroundColor = 0xFF111514, widthDp = 420)
@Composable
private fun GrandSoniqIconsGalleryPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Column(
            modifier = Modifier
                .background(GrandSoniqBackground)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            GrandSoniqIcons.allSets().forEach { (setName, icons) ->
                GrandSoniqIconSetSection(
                    title = "$setName (${icons.size})",
                    icons = icons
                )
            }
        }
    }
}
