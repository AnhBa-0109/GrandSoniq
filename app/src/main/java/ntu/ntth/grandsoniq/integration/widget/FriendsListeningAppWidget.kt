package ntu.ntth.grandsoniq.integration.widget

import android.app.KeyguardManager
import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.feature.social.data.FriendProfile
import ntu.ntth.grandsoniq.feature.social.data.SocialRepository

class FriendsListeningAppWidget : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = FriendsListeningGlanceWidget()

    companion object {
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateAllWidgets(context: Context) {
            val appContext = context.applicationContext
            widgetScope.launch {
                runCatching {
                    FriendsListeningGlanceWidget().updateAll(appContext)
                }
            }
        }
    }
}

private class FriendsListeningGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initialState = WidgetPlaybackCache(context).read()
        val socialRepo = SocialRepository()
        val connections = withTimeoutOrNull(3_000L) {
            runCatching { socialRepo.connections.firstOrNull() }.getOrNull()
        }
        val people = withTimeoutOrNull(3_000L) {
            runCatching { socialRepo.people.firstOrNull() }.getOrNull()
        }.orEmpty()
        val followingIds = connections?.following.orEmpty()
        val mutualIds = connections?.friends.orEmpty()
        val friends = people
            .let { list ->
                if (followingIds.isEmpty()) list
                else {
                    val followed = list.filter { it.id in followingIds }
                    if (followed.isNotEmpty()) followed else list
                }
            }
            .sortedWith(
                compareByDescending<FriendProfile> { it.isNowPlaying }
                    .thenByDescending { it.id in mutualIds }
                    .thenByDescending { it.id in followingIds }
                    .thenByDescending { it.trendingScore }
            )
            .take(3)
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

        provideContent {
            val state by WidgetPlaybackCache.observe(context).collectAsState(initial = initialState)
            @Suppress("UNUSED_VARIABLE")
            val lockTick by WidgetPlaybackCache.observeLockTick().collectAsState()
            val isDeviceLocked = context.getSystemService(KeyguardManager::class.java)
                ?.isKeyguardLocked == true
            when {
                !state.isLoggedIn -> {
                    WidgetSignInCard(
                        title = context.getString(R.string.widget_friends_title),
                        message = context.getString(R.string.widget_login_prompt_friends),
                        loginLabel = context.getString(R.string.widget_login_button),
                        loginAction = openAuth
                    )
                }

                state.hideFriendsOnLockScreen && isDeviceLocked -> {
                    GlanceColumn(
                        modifier = GlanceModifier
                            .glanceFillMaxSize()
                            .glanceBackground(ImageProvider(R.drawable.widget_bg))
                            .cornerRadius(18.dp)
                            .glancePadding(12.dp)
                            .clickable(openFriendsPlain),
                        verticalAlignment = GlanceAlignment.Vertical.CenterVertically
                    ) {
                        GlanceText(
                            text = context.getString(R.string.widget_friends_title),
                            style = GlanceTextStyle(
                                color = WidgetColors.accent,
                                fontSize = 11.sp,
                                fontWeight = GlanceFontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        GlanceSpacer(modifier = GlanceModifier.glanceHeight(6.dp))
                        GlanceText(
                            text = context.getString(R.string.widget_friends_lock_hidden_title),
                            style = GlanceTextStyle(
                                color = WidgetColors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = GlanceFontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        GlanceSpacer(modifier = GlanceModifier.glanceHeight(2.dp))
                        GlanceText(
                            text = context.getString(R.string.widget_friends_lock_hidden_subtitle),
                            style = GlanceTextStyle(
                                color = WidgetColors.textMuted,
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
                            .glanceBackground(ImageProvider(R.drawable.widget_bg))
                            .cornerRadius(18.dp)
                            .glancePadding(12.dp)
                            .clickable(openFriends),
                        verticalAlignment = GlanceAlignment.Vertical.CenterVertically
                    ) {
                        GlanceText(
                            text = context.getString(R.string.widget_friends_title),
                            style = GlanceTextStyle(
                                color = WidgetColors.accent,
                                fontSize = 11.sp,
                                fontWeight = GlanceFontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        GlanceSpacer(modifier = GlanceModifier.glanceHeight(6.dp))
                        GlanceText(
                            text = context.getString(R.string.widget_friends_private_title),
                            style = GlanceTextStyle(
                                color = WidgetColors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = GlanceFontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        GlanceSpacer(modifier = GlanceModifier.glanceHeight(2.dp))
                        GlanceText(
                            text = context.getString(R.string.widget_friends_private_subtitle),
                            style = GlanceTextStyle(
                                color = WidgetColors.textMuted,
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
                            .glanceBackground(ImageProvider(R.drawable.widget_bg))
                            .cornerRadius(18.dp)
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
                                    color = WidgetColors.accent,
                                    fontSize = 11.sp,
                                    fontWeight = GlanceFontWeight.Bold
                                ),
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight()
                            )
                            GlanceText(
                                text = badgeText,
                                style = GlanceTextStyle(
                                    color = if (nowPlayingCount > 0) WidgetColors.accent else WidgetColors.textMuted,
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
                                    .glanceBackground(ImageProvider(R.drawable.widget_tile_bg))
                                    .cornerRadius(10.dp)
                                    .glancePadding(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                GlanceText(
                                    text = context.getString(R.string.widget_friends_empty_title),
                                    style = GlanceTextStyle(
                                        color = WidgetColors.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = GlanceFontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                                GlanceSpacer(modifier = GlanceModifier.glanceHeight(2.dp))
                                GlanceText(
                                    text = context.getString(R.string.widget_friends_empty_subtitle),
                                    style = GlanceTextStyle(
                                        color = WidgetColors.textMuted,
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
                                        .glanceBackground(ImageProvider(R.drawable.widget_tile_bg))
                                        .cornerRadius(10.dp)
                                        .glancePadding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = GlanceAlignment.Vertical.CenterVertically
                                ) {
                                    GlanceText(
                                        text = friend.name,
                                        style = GlanceTextStyle(
                                            color = WidgetColors.textPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = GlanceFontWeight.Bold
                                        ),
                                        maxLines = 1
                                    )
                                    GlanceSpacer(modifier = GlanceModifier.glanceWidth(8.dp))
                                    GlanceText(
                                        text = activityText,
                                        style = GlanceTextStyle(
                                            color = if (friend.isNowPlaying) WidgetColors.accent else WidgetColors.textMuted,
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
