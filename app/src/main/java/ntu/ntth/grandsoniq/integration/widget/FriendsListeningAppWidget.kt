package ntu.ntth.grandsoniq.integration.widget

import android.app.KeyguardManager
import android.content.Context
import androidx.core.content.edit
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background as glanceBackground
import androidx.glance.layout.Alignment as GlanceAlignment
import androidx.glance.layout.Column as GlanceColumn
import androidx.glance.layout.Row as GlanceRow
import androidx.glance.layout.Spacer as GlanceSpacer
import androidx.glance.layout.fillMaxSize as glanceFillMaxSize
import androidx.glance.layout.fillMaxWidth as glanceFillMaxWidth
import androidx.glance.layout.height as glanceHeight
import androidx.glance.layout.padding as glancePadding
import androidx.glance.layout.width as glanceWidth
import androidx.glance.text.FontWeight as GlanceFontWeight
import androidx.glance.text.Text as GlanceText
import androidx.glance.text.TextStyle as GlanceTextStyle
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.feature.social.data.FriendProfile
import ntu.ntth.grandsoniq.feature.social.data.SocialRepository
import org.json.JSONArray
import org.json.JSONObject

class FriendsListeningAppWidget : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = FriendsListeningGlanceWidget()

    companion object {
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateAllWidgets(context: Context) {
            val appContext = context.applicationContext
            widgetScope.launch {
                runCatching {
                    val manager = GlanceAppWidgetManager(appContext)
                    if (manager.getGlanceIds(FriendsListeningGlanceWidget::class.java).isEmpty()) {
                        return@runCatching
                    }
                    FriendsListeningGlanceWidget().updateAll(appContext)
                }
            }
        }
    }
}

private const val FRIENDS_WIDGET_CACHE_PREFS = "grandsoniq_friends_widget_cache"
private const val KEY_CACHED_FRIENDS_JSON = "cached_friends_json"
private const val KEY_CACHED_FRIENDS_AT_MS = "cached_friends_at_ms"
private const val FRIENDS_WIDGET_CACHE_TTL_MS = 10L * 60_000L

private fun readCachedFriends(context: Context): Pair<List<FriendProfile>, Long> {
    val prefs = context.getSharedPreferences(FRIENDS_WIDGET_CACHE_PREFS, Context.MODE_PRIVATE)
    val savedAt = prefs.getLong(KEY_CACHED_FRIENDS_AT_MS, 0L)
    val raw = prefs.getString(KEY_CACHED_FRIENDS_JSON, null).orEmpty()
    if (raw.isBlank()) return emptyList<FriendProfile>() to savedAt
    val list = runCatching {
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                add(
                    FriendProfile(
                        id = obj.optString("id"),
                        name = obj.optString("name"),
                        avatarUrl = "",
                        isPrivateListening = obj.optBoolean("isPrivateListening", false),
                        currentSongTitle = obj.optString("currentSongTitle").takeIf { it.isNotBlank() },
                        currentSongArtist = obj.optString("currentSongArtist").takeIf { it.isNotBlank() },
                        lastListenedMinutesAgo = if (obj.has("lastListenedMinutesAgo") && !obj.isNull("lastListenedMinutesAgo")) {
                            obj.optInt("lastListenedMinutesAgo")
                        } else {
                            null
                        }
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
    return list to savedAt
}

private fun saveCachedFriends(context: Context, friends: List<FriendProfile>, now: Long) {
    val array = JSONArray()
    friends.take(3).forEach { f ->
        array.put(
            JSONObject().apply {
                put("id", f.id)
                put("name", f.name)
                put("isPrivateListening", f.isPrivateListening)
                put("currentSongTitle", f.currentSongTitle.orEmpty())
                put("currentSongArtist", f.currentSongArtist.orEmpty())
                if (f.lastListenedMinutesAgo != null) {
                    put("lastListenedMinutesAgo", f.lastListenedMinutesAgo)
                }
            }
        )
    }
    context.getSharedPreferences(FRIENDS_WIDGET_CACHE_PREFS, Context.MODE_PRIVATE).edit {
        putString(KEY_CACHED_FRIENDS_JSON, array.toString())
        putLong(KEY_CACHED_FRIENDS_AT_MS, now)
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface FriendsWidgetEntryPoint {
    fun socialRepository(): SocialRepository
}

private class FriendsListeningGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initialState = WidgetPlaybackCache(context).read()
        val initiallyLocked = context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
        val (cachedFriends, cachedAtMs) = readCachedFriends(context)
        val now = System.currentTimeMillis()
        val canFetchFriends = initialState.isLoggedIn &&
            !(initialState.hideFriendsOnLockScreen && initiallyLocked) &&
            !initialState.privateListeningEnabled
        val friends = if (!canFetchFriends) {
            cachedFriends
        } else if ((now - cachedAtMs) <= FRIENDS_WIDGET_CACHE_TTL_MS && cachedAtMs > 0L) {
            cachedFriends
        } else {
            val fetched = withTimeoutOrNull(3_000L) {
                runCatching {
                    val repo = runCatching {
                        EntryPointAccessors.fromApplication(
                            context.applicationContext,
                            FriendsWidgetEntryPoint::class.java
                        ).socialRepository()
                    }.getOrElse { SocialRepository() }
                    repo.fetchWidgetFriendsSnapshot()
                }.getOrNull()
            }
            if (fetched != null) {
                saveCachedFriends(context, fetched, now)
                fetched
            } else {
                cachedFriends
            }
        }
        val openAuth = openAuthAction(context, uriSuffix = "friends_auth")
        val openFriends = openAppAction(
            context = context,
            destination = WidgetDeepLinks.DEST_FRIENDS,
            uriSuffix = "friends_listening"
        )
        val openFriendsPlain = openAppAction(
            context = context,
            destination = WidgetDeepLinks.DEST_FRIENDS,
            uriSuffix = "friends_locked"
        )
        val openWidgets = openWidgetManagerAction(context, uriSuffix = "friends_widgets")

        provideContent {
            val state by WidgetPlaybackCache.observe(context).collectAsState(initial = initialState)
            val config = state.customization
            val palette = config.toGlancePalette()
            @Suppress("UNUSED_VARIABLE")
            val lockTick by WidgetPlaybackCache.observeLockTick().collectAsState()
            val isDeviceLocked = context.getSystemService(KeyguardManager::class.java)
                ?.isKeyguardLocked == true
            when {
                !config.isWidgetEnabled(GrandSoniqWidgetType.FRIENDS_LISTENING) -> {
                    WidgetDisabledCard(
                        title = context.getString(R.string.widget_friends_label),
                        message = context.getString(R.string.widget_disabled_card_message),
                        actionLabel = context.getString(R.string.widget_disabled_card_action),
                        openManagerAction = openWidgets,
                        palette = palette
                    )
                }

                !state.isLoggedIn -> {
                    WidgetSignInCard(
                        title = context.getString(R.string.widget_friends_title),
                        message = context.getString(R.string.widget_login_prompt_friends),
                        loginLabel = context.getString(R.string.widget_login_button),
                        loginAction = openAuth,
                        palette = palette
                    )
                }

                state.hideFriendsOnLockScreen && isDeviceLocked -> {
                    GlanceColumn(
                        modifier = GlanceModifier
                            .glanceFillMaxSize()
                            .glanceBackground(palette.surface)
                            .cornerRadius(palette.cornerRadius)
                            .glancePadding(12.dp)
                            .clickable(openFriendsPlain),
                        verticalAlignment = GlanceAlignment.Vertical.CenterVertically
                    ) {
                        GlanceText(
                            text = context.getString(R.string.widget_friends_title),
                            style = GlanceTextStyle(
                                color = palette.accent,
                                fontSize = 11.sp,
                                fontWeight = GlanceFontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        GlanceSpacer(modifier = GlanceModifier.glanceHeight(6.dp))
                        GlanceText(
                            text = context.getString(R.string.widget_friends_lock_hidden_title),
                            style = GlanceTextStyle(
                                color = palette.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = GlanceFontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        GlanceSpacer(modifier = GlanceModifier.glanceHeight(2.dp))
                        GlanceText(
                            text = context.getString(R.string.widget_friends_lock_hidden_subtitle),
                            style = GlanceTextStyle(
                                color = palette.textMuted,
                                fontSize = 11.sp
                            ),
                            maxLines = 2
                        )
                    }
                }

                state.privateListeningEnabled -> {
                    GlanceColumn(
                        modifier = GlanceModifier
                            .glanceFillMaxSize()
                            .glanceBackground(palette.surface)
                            .cornerRadius(palette.cornerRadius)
                            .glancePadding(12.dp)
                            .clickable(openFriends),
                        verticalAlignment = GlanceAlignment.Vertical.CenterVertically
                    ) {
                        GlanceText(
                            text = context.getString(R.string.widget_friends_title),
                            style = GlanceTextStyle(
                                color = palette.accent,
                                fontSize = 11.sp,
                                fontWeight = GlanceFontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        GlanceSpacer(modifier = GlanceModifier.glanceHeight(6.dp))
                        GlanceText(
                            text = context.getString(R.string.widget_friends_private_title),
                            style = GlanceTextStyle(
                                color = palette.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = GlanceFontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        GlanceSpacer(modifier = GlanceModifier.glanceHeight(2.dp))
                        GlanceText(
                            text = context.getString(R.string.widget_friends_private_subtitle),
                            style = GlanceTextStyle(
                                color = palette.textMuted,
                                fontSize = 11.sp
                            ),
                            maxLines = 2
                        )
                    }
                }

                else -> {
                    val nowPlayingCount = friends.count { it.isNowPlaying }
                    val badgeText = if (nowPlayingCount > 0) {
                        context.getString(R.string.widget_friends_active_count, nowPlayingCount)
                    } else {
                        context.getString(R.string.widget_friends_live_jam_ready)
                    }
                    GlanceColumn(
                        modifier = GlanceModifier
                            .glanceFillMaxSize()
                            .glanceBackground(palette.surface)
                            .cornerRadius(palette.cornerRadius)
                            .glancePadding(12.dp)
                            .clickable(openFriends)
                    ) {
                        GlanceRow(
                            modifier = GlanceModifier.glanceFillMaxWidth(),
                            verticalAlignment = GlanceAlignment.Vertical.CenterVertically
                        ) {
                            GlanceText(
                                text = context.getString(R.string.widget_friends_title),
                                style = GlanceTextStyle(
                                    color = palette.accent,
                                    fontSize = 11.sp,
                                    fontWeight = GlanceFontWeight.Bold
                                ),
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight()
                            )
                            GlanceText(
                                text = badgeText,
                                style = GlanceTextStyle(
                                    color = if (nowPlayingCount > 0) palette.accent else palette.textMuted,
                                    fontSize = 10.sp
                                ),
                                maxLines = 1
                            )
                        }

                        GlanceSpacer(modifier = GlanceModifier.glanceHeight(6.dp))

                        if (friends.isEmpty()) {
                            GlanceColumn(
                                modifier = GlanceModifier
                                    .glanceFillMaxWidth()
                                    .glanceBackground(palette.tile)
                                    .cornerRadius(10.dp)
                                    .glancePadding(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                GlanceText(
                                    text = context.getString(R.string.widget_friends_empty_title),
                                    style = GlanceTextStyle(
                                        color = palette.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = GlanceFontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                                GlanceSpacer(modifier = GlanceModifier.glanceHeight(2.dp))
                                GlanceText(
                                    text = context.getString(R.string.widget_friends_empty_subtitle),
                                    style = GlanceTextStyle(
                                        color = palette.textMuted,
                                        fontSize = 10.sp
                                    ),
                                    maxLines = 1
                                )
                            }
                        } else {
                            friends.forEachIndexed { index, friend ->
                                if (index > 0) {
                                    GlanceSpacer(modifier = GlanceModifier.glanceHeight(4.dp))
                                }
                                val activityText = when {
                                    friend.isNowPlaying -> {
                                        val songTitle = friend.currentSongTitle.orEmpty().trim()
                                        val songArtist = friend.currentSongArtist.orEmpty().trim()
                                        if (songArtist.isNotBlank()) "$songTitle · $songArtist" else songTitle
                                    }
                                    friend.isPrivateListening -> context.getString(R.string.widget_friends_private_mode)
                                    friend.lastListenedMinutesAgo != null -> {
                                        val minutes = friend.lastListenedMinutesAgo
                                        if (minutes in 0 until 60) {
                                            context.getString(R.string.friends_listened_minutes_ago, minutes)
                                        } else {
                                            context.getString(R.string.friends_listened_hours_ago, minutes / 60)
                                        }
                                    }
                                    else -> context.getString(R.string.widget_friends_idle_status)
                                }
                                GlanceRow(
                                    modifier = GlanceModifier
                                        .glanceFillMaxWidth()
                                        .glanceBackground(palette.tile)
                                        .cornerRadius(10.dp)
                                        .glancePadding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = GlanceAlignment.Vertical.CenterVertically
                                ) {
                                    GlanceText(
                                        text = friend.name,
                                        style = GlanceTextStyle(
                                            color = palette.textPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = GlanceFontWeight.Bold
                                        ),
                                        maxLines = 1
                                    )
                                    GlanceSpacer(modifier = GlanceModifier.glanceWidth(8.dp))
                                    GlanceText(
                                        text = activityText,
                                        style = GlanceTextStyle(
                                            color = if (friend.isNowPlaying) palette.accent else palette.textMuted,
                                            fontSize = 10.sp
                                        ),
                                        maxLines = 1,
                                        modifier = GlanceModifier.defaultWeight()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
