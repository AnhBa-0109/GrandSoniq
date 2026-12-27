package ntu.ntth.grandsoniq.navigation

import android.content.Context
import androidx.core.content.edit
import androidx.navigation.NavBackStackEntry

/**
 * Lưu lại màn hình và phiên làm việc gần nhất theo từng tài khoản trên thiết bị
 * để khi người dùng thoát ứng dụng rồi mở lại sẽ tiếp tục đúng màn hình đang dùng
 * (ví dụ Profile, Studio, Khám phá...) thay vì tải lại từ đầu về Home.
 */
internal object AppSessionStateStore {
    private const val PREFS_NAME = "grandsoniq_app_session"
    private const val KEY_ROUTE_PREFIX = "last_route_"
    private const val KEY_UPDATED_PREFIX = "last_updated_"
    private const val KEY_STUDIO_TAB_PREFIX = "studio_tab_"
    private const val KEY_STUDIO_SECTION_PREFIX = "studio_section_"
    private const val SESSION_TTL_MS = 7L * 24L * 60L * 60L * 1000L

    private val NonRestorableRoutePatterns = setOf(
        AppDestination.Auth.route,
        AppDestination.Forbidden.route,
        AppDestination.Player.route,
        AppDestination.Lyrics.route,
        AppDestination.ChangeEmail.route,
        AppDestination.FollowLists.route
    )

    private fun accountKey(uid: String?): String =
        uid?.trim().orEmpty().ifBlank { "guest" }

    fun buildConcreteRoute(entry: NavBackStackEntry?): String? {
        val pattern = entry?.destination?.route?.trim().orEmpty()
        if (pattern.isBlank() || pattern in NonRestorableRoutePatterns) return null
        val args = entry?.arguments
        return when (pattern) {
            AppDestination.PlaylistDetail.route -> {
                val id = args?.getString("playlistId")?.trim().orEmpty()
                if (id.isBlank()) null
                else AppDestination.PlaylistDetail.createRoute(id, args?.getBoolean("collab") == true)
            }
            AppDestination.AlbumDetail.route -> {
                val id = args?.getString("albumId")?.trim().orEmpty()
                if (id.isBlank()) null else AppDestination.AlbumDetail.createRoute(id)
            }
            AppDestination.ArtistDetail.route -> {
                val id = args?.getString("artistId")?.trim().orEmpty()
                if (id.isBlank()) null else AppDestination.ArtistDetail.createRoute(id)
            }
            AppDestination.PublisherDetail.route -> {
                val id = args?.getString("publisherId")?.trim().orEmpty()
                if (id.isBlank()) null else AppDestination.PublisherDetail.createRoute(id)
            }
            AppDestination.BannerDetail.route -> {
                val id = args?.getString("bannerId")?.trim().orEmpty()
                if (id.isBlank()) null else AppDestination.BannerDetail.createRoute(id)
            }
            AppDestination.UserProfile.route -> {
                val uid = args?.getString("uid")?.trim().orEmpty()
                if (uid.isBlank()) null else AppDestination.UserProfile.createRoute(uid)
            }
            else -> if ('{' in pattern) null else pattern
        }
    }

    fun routePatternOf(concreteRoute: String): String = when {
        concreteRoute.startsWith("playlist/") -> AppDestination.PlaylistDetail.route
        concreteRoute.startsWith("album/") -> AppDestination.AlbumDetail.route
        concreteRoute.startsWith("artist/") -> AppDestination.ArtistDetail.route
        concreteRoute.startsWith("publisher/") -> AppDestination.PublisherDetail.route
        concreteRoute.startsWith("banner/") -> AppDestination.BannerDetail.route
        concreteRoute.startsWith("user-profile/") -> AppDestination.UserProfile.route
        else -> concreteRoute
    }

    fun saveLastRoute(context: Context, uid: String?, concreteRoute: String) {
        val clean = concreteRoute.trim()
        if (clean.isBlank() || '{' in clean) return
        val pattern = routePatternOf(clean)
        if (pattern in NonRestorableRoutePatterns) return
        val key = accountKey(uid)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                putString("$KEY_ROUTE_PREFIX$key", clean)
                putLong("$KEY_UPDATED_PREFIX$key", System.currentTimeMillis())
            }
    }

    fun readLastRoute(context: Context, uid: String?): String? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = accountKey(uid)
        val route = prefs.getString("$KEY_ROUTE_PREFIX$key", null)?.trim().orEmpty()
        if (route.isBlank()) return null
        val updatedAt = prefs.getLong("$KEY_UPDATED_PREFIX$key", 0L)
        if (updatedAt <= 0L || (System.currentTimeMillis() - updatedAt) > SESSION_TTL_MS) {
            return null
        }
        return route
    }

    fun hasRestorableSession(context: Context, uid: String?): Boolean =
        !readLastRoute(context, uid).isNullOrBlank()

    fun saveStudioSection(context: Context, uid: String?, tabName: String, sectionName: String) {
        val key = accountKey(uid)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                putString("$KEY_STUDIO_TAB_PREFIX$key", tabName)
                putString("$KEY_STUDIO_SECTION_PREFIX$key", sectionName)
            }
    }

    fun readStudioSection(context: Context, uid: String?): Pair<String?, String?> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = accountKey(uid)
        return prefs.getString("$KEY_STUDIO_TAB_PREFIX$key", null) to
            prefs.getString("$KEY_STUDIO_SECTION_PREFIX$key", null)
    }

    fun clearSession(context: Context, uid: String?) {
        val key = accountKey(uid)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                remove("$KEY_ROUTE_PREFIX$key")
                remove("$KEY_UPDATED_PREFIX$key")
                remove("$KEY_STUDIO_TAB_PREFIX$key")
                remove("$KEY_STUDIO_SECTION_PREFIX$key")
            }
    }
}
