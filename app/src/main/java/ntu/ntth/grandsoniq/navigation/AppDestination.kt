package ntu.ntth.grandsoniq.navigation

import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import ntu.ntth.grandsoniq.feature.auth.data.PaymentOrigin

private fun encodeRouteSegment(value: String): String =
    URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")

sealed class AppDestination(val route: String) {
    data object Home : AppDestination("home")
    data object Discover : AppDestination("discover")
    data object Library : AppDestination("library")
    data object Friends : AppDestination("friends")

    data object PlaylistDetail : AppDestination("playlist/{playlistId}?collab={collab}") {
        fun createRoute(playlistId: String, isCollabInvite: Boolean = false): String =
            "playlist/${encodeRouteSegment(playlistId)}?collab=$isCollabInvite"
    }

    data object AlbumDetail : AppDestination("album/{albumId}") {
        fun createRoute(albumId: String): String = "album/${encodeRouteSegment(albumId)}"
    }

    data object ArtistDetail : AppDestination("artist/{artistId}") {
        fun createRoute(artistId: String): String = "artist/${encodeRouteSegment(artistId)}"
    }

    data object PublisherDetail : AppDestination("publisher/{publisherId}") {
        fun createRoute(publisherId: String): String = "publisher/${encodeRouteSegment(publisherId)}"
    }

    data object BannerDetail : AppDestination("banner/{bannerId}") {
        fun createRoute(bannerId: String): String = "banner/${encodeRouteSegment(bannerId)}"
    }

    data object Premium : AppDestination("premium")
    data object PremiumManagement : AppDestination("premium_management")
    data object Player : AppDestination("player")
    data object Lyrics : AppDestination("lyrics")
    data object Auth : AppDestination("auth")
    data object Profile : AppDestination("profile")

    data object UserProfile : AppDestination("user-profile/{uid}") {
        fun createRoute(uid: String): String = "user-profile/${encodeRouteSegment(uid)}"
    }

    data object FollowLists : AppDestination("follow-lists/{uid}/{followers}?name={name}") {
        fun createRoute(uid: String, name: String, followers: Boolean): String =
            "follow-lists/${encodeRouteSegment(uid)}/$followers?name=${encodeRouteSegment(name)}"
    }
    data object Settings : AppDestination("settings")
    data object DeviceSessions : AppDestination("device_sessions")
    data object Widgets : AppDestination("widgets")
    data object Governance : AppDestination("governance")
    data object PersonalData : AppDestination("personal_data")
    data object PersonalInfo : AppDestination("personal_info")
    data object ChangeEmail : AppDestination("change_email")
    data object Offline : AppDestination("offline")
    data object MusicDna : AppDestination("music_dna")
    data object AiPlaylist : AppDestination("ai_playlist")
    data object Notifications : AppDestination("notifications")
    data object Forbidden : AppDestination("forbidden")
}

internal fun PaymentOrigin.destinationForPayment(): AppDestination = when (this) {
    PaymentOrigin.UPGRADE -> AppDestination.Premium
    PaymentOrigin.MANAGEMENT -> AppDestination.PremiumManagement
}
