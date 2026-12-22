package ntu.ntth.grandsoniq.integration.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background as glanceBackground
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
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.feature.player.service.PlaybackService

/**
 * Widget Truy cập nhanh (4x2, 4x4) hỗ trợ nền sáng/tối và hiển thị nút Đăng nhập khi chưa đăng nhập.
 */
class QuickAccessAppWidget : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = QuickAccessGlanceWidget()

    companion object {
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateAllWidgets(context: Context) {
            val appContext = context.applicationContext
            widgetScope.launch {
                runCatching { QuickAccessGlanceWidget().updateAll(appContext) }
                runCatching { QuickAccessLargeGlanceWidget().updateAll(appContext) }
            }
        }
    }
}

class QuickAccessLargeAppWidget : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickAccessLargeGlanceWidget()
}

private class QuickAccessLargeGlanceWidget : QuickAccessGlanceWidget(forcedStyle = WidgetLayoutStyle.LARGE)

private data class QuickTileItem(
    val title: String,
    val subtitle: String,
    val isReady: Boolean,
    val action: Action
)

private open class QuickAccessGlanceWidget(
    private val forcedStyle: WidgetLayoutStyle? = null
) : GlanceAppWidget() {

    companion object {
        private val SIZE_4X2 = DpSize(220.dp, 110.dp)
        private val SIZE_4X4 = DpSize(220.dp, 180.dp)
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(SIZE_4X2, SIZE_4X4))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        (context.applicationContext as? ntu.ntth.grandsoniq.GrandSoniqApp)
            ?.widgetSyncManager?.requestQuickAccessRefresh()
        val initialState = WidgetPlaybackCache(context).read()
        val openAuth = openAuthAction(context, uriSuffix = "quick_auth")
        val openWidgets = openWidgetManagerAction(context, uriSuffix = "quick_widgets")

        provideContent {
            val state by WidgetPlaybackCache.observe(context).collectAsState(initial = initialState)
            val config = state.customization
            val palette = config.toGlancePalette()
            val favoritesTile = QuickTileItem(
                title = context.getString(R.string.widget_quick_favorites),
                subtitle = if (state.favoriteSongs.isNotEmpty()) {
                    context.getString(R.string.widget_song_count_format, state.favoriteSongs.size)
                } else {
                    context.getString(R.string.widget_quick_empty)
                },
                isReady = state.favoriteSongs.isNotEmpty(),
                action = if (state.favoriteSongs.isNotEmpty()) {
                    playbackServiceAction(
                        context = context,
                        action = PlaybackService.ACTION_WIDGET_PLAY_QUICK_COLLECTION,
                        uriSuffix = "quick_favorites"
                    ) {
                        putExtra(PlaybackService.EXTRA_QUICK_KIND, PlaybackService.QUICK_KIND_FAVORITES)
                    }
                } else {
                    openAppAction(context, WidgetDeepLinks.DEST_LIBRARY, uriSuffix = "quick_fav_lib")
                }
            )

            val recentsTile = QuickTileItem(
                title = context.getString(R.string.widget_quick_recents),
                subtitle = if (state.recentSongs.isNotEmpty()) {
                    context.getString(R.string.widget_song_count_format, state.recentSongs.size)
                } else {
                    context.getString(R.string.widget_quick_empty)
                },
                isReady = state.recentSongs.isNotEmpty(),
                action = if (state.recentSongs.isNotEmpty()) {
                    playbackServiceAction(
                        context = context,
                        action = PlaybackService.ACTION_WIDGET_PLAY_QUICK_COLLECTION,
                        uriSuffix = "quick_recents"
                    ) {
                        putExtra(PlaybackService.EXTRA_QUICK_KIND, PlaybackService.QUICK_KIND_RECENTS)
                    }
                } else {
                    openAppAction(context, WidgetDeepLinks.DEST_HOME, uriSuffix = "quick_recents_home")
                }
            )

            val dailyMixTile = QuickTileItem(
                title = context.getString(R.string.widget_quick_daily_mix),
                subtitle = if (state.dailyMixSongs.isNotEmpty()) {
                    context.getString(R.string.widget_song_count_format, state.dailyMixSongs.size)
                } else {
                    context.getString(R.string.widget_quick_empty)
                },
                isReady = state.dailyMixSongs.isNotEmpty(),
                action = if (state.dailyMixSongs.isNotEmpty()) {
                    playbackServiceAction(
                        context = context,
                        action = PlaybackService.ACTION_WIDGET_PLAY_QUICK_COLLECTION,
                        uriSuffix = "quick_daily_mix"
                    ) {
                        putExtra(PlaybackService.EXTRA_QUICK_KIND, PlaybackService.QUICK_KIND_DAILY_MIX)
                    }
                } else {
                    openAppAction(
                        context = context,
                        destination = WidgetDeepLinks.DEST_HOME,
                        uriSuffix = "quick_daily_mix"
                    )
                }
            )

            val resolvedPinnedPlaylist = state.pinnedPlaylist
                ?: state.libraryPlaylists.firstOrNull { it.songCount > 0 }
                ?: state.libraryPlaylists.firstOrNull()
            val pinnedPlaylistTile = if (resolvedPinnedPlaylist != null) {
                val hasPinnedSongs = resolvedPinnedPlaylist.songCount > 0
                QuickTileItem(
                    title = resolvedPinnedPlaylist.name,
                    subtitle = if (hasPinnedSongs) {
                        context.getString(R.string.widget_song_count_format, resolvedPinnedPlaylist.songCount)
                    } else {
                        context.getString(R.string.widget_quick_empty)
                    },
                    isReady = hasPinnedSongs,
                    action = if (hasPinnedSongs) {
                        playbackServiceAction(
                            context = context,
                            action = PlaybackService.ACTION_WIDGET_PLAY_QUICK_COLLECTION,
                            uriSuffix = "quick_pinned_${resolvedPinnedPlaylist.id}"
                        ) {
                            putExtra(PlaybackService.EXTRA_QUICK_KIND, PlaybackService.QUICK_KIND_PLAYLIST)
                            putExtra(PlaybackService.EXTRA_PLAYLIST_ID, resolvedPinnedPlaylist.id)
                        }
                    } else {
                        openAppAction(
                            context = context,
                            destination = WidgetDeepLinks.DEST_LIBRARY,
                            uriSuffix = "quick_pinned_empty"
                        )
                    }
                )
            } else {
                QuickTileItem(
                    title = context.getString(R.string.widget_quick_pinned_playlist),
                    subtitle = context.getString(R.string.widget_quick_empty),
                    isReady = false,
                    action = openAppAction(
                        context = context,
                        destination = WidgetDeepLinks.DEST_LIBRARY,
                        uriSuffix = "quick_pinned"
                    )
                )
            }

            val baseTiles = listOf(favoritesTile, recentsTile, dailyMixTile, pinnedPlaylistTile)
            val extraPlaylistTiles = state.libraryPlaylists.take(4).mapIndexed { index, playlist ->
                val hasSongs = playlist.songCount > 0
                QuickTileItem(
                    title = playlist.name,
                    subtitle = if (hasSongs) {
                        context.getString(R.string.widget_song_count_format, playlist.songCount)
                    } else {
                        context.getString(R.string.widget_quick_empty)
                    },
                    isReady = hasSongs,
                    action = if (hasSongs) {
                        playbackServiceAction(
                            context = context,
                            action = PlaybackService.ACTION_WIDGET_PLAY_QUICK_COLLECTION,
                            uriSuffix = "quick_pl_$index"
                        ) {
                            putExtra(PlaybackService.EXTRA_QUICK_KIND, PlaybackService.QUICK_KIND_PLAYLIST)
                            putExtra(PlaybackService.EXTRA_PLAYLIST_ID, playlist.id)
                        }
                    } else {
                        openAppAction(context, WidgetDeepLinks.DEST_LIBRARY, uriSuffix = "quick_pl_empty_$index")
                    }
                )
            }

            val size = LocalSize.current
            if (!config.isWidgetEnabled(GrandSoniqWidgetType.QUICK_ACCESS)) {
                WidgetDisabledCard(
                    title = context.getString(R.string.widget_quick_label),
                    message = context.getString(R.string.widget_disabled_card_message),
                    actionLabel = context.getString(R.string.widget_disabled_card_action),
                    openManagerAction = openWidgets,
                    palette = palette
                )
            } else if (!state.isLoggedIn) {
                WidgetSignInCard(
                    title = context.getString(R.string.widget_quick_title),
                    message = context.getString(R.string.widget_login_prompt_quick),
                    loginLabel = context.getString(R.string.widget_login_button),
                    loginAction = openAuth,
                    palette = palette
                )
            } else {
                val preferredStyle = forcedStyle ?: config.styleFor(GrandSoniqWidgetType.QUICK_ACCESS)
                val showExpandedGrid = when (preferredStyle) {
                    WidgetLayoutStyle.COMPACT -> false
                    WidgetLayoutStyle.LARGE -> true
                    WidgetLayoutStyle.MEDIUM -> false
                    WidgetLayoutStyle.AUTO -> size.height >= SIZE_4X4.height
                }
                val isTallSlot = size.height >= SIZE_4X4.height
                val columns = if (showExpandedGrid && !isTallSlot) 3 else 2
                val tiles = when {
                    showExpandedGrid && isTallSlot -> (baseTiles + extraPlaylistTiles).take(8)
                    showExpandedGrid -> (baseTiles + extraPlaylistTiles).take(6)
                    else -> baseTiles
                }

                GlanceColumn(
                    modifier = GlanceModifier
                        .glanceFillMaxSize()
                        .glanceBackground(palette.surface)
                        .cornerRadius(palette.cornerRadius)
                        .glancePadding(if (showExpandedGrid && !isTallSlot) 10.dp else 12.dp)
                ) {
                    GlanceText(
                        text = context.getString(R.string.widget_quick_title),
                        style = GlanceTextStyle(
                            color = palette.accent,
                            fontSize = 11.sp,
                            fontWeight = GlanceFontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    GlanceSpacer(modifier = GlanceModifier.glanceHeight(if (showExpandedGrid && !isTallSlot) 5.dp else 8.dp))

                    tiles.chunked(columns).forEachIndexed { rowIdx, rowItems ->
                        if (rowIdx > 0) {
                            GlanceSpacer(modifier = GlanceModifier.glanceHeight(if (showExpandedGrid && !isTallSlot) 4.dp else 6.dp))
                        }
                        GlanceRow(modifier = GlanceModifier.glanceFillMaxWidth()) {
                            for (col in 0 until columns) {
                                if (col > 0) {
                                    GlanceSpacer(modifier = GlanceModifier.glanceWidth(6.dp))
                                }
                                val item = rowItems.getOrNull(col)
                                if (item != null) {
                                    QuickAccessTileCard(
                                        item = item,
                                        showCountSubtitle = config.showQuickAccessSongCounts,
                                        compactTile = showExpandedGrid && !isTallSlot,
                                        palette = palette,
                                        modifier = GlanceModifier.defaultWeight()
                                    )
                                } else {
                                    GlanceSpacer(modifier = GlanceModifier.defaultWeight())
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAccessTileCard(
    item: QuickTileItem,
    showCountSubtitle: Boolean,
    compactTile: Boolean,
    palette: WidgetGlancePalette,
    modifier: GlanceModifier = GlanceModifier
) {
    GlanceColumn(
        modifier = modifier
            .glanceBackground(palette.tile)
            .cornerRadius(12.dp)
            .glancePadding(
                horizontal = if (compactTile) 8.dp else 10.dp,
                vertical = if (compactTile) 5.dp else 8.dp
            )
            .clickable(item.action)
    ) {
        GlanceText(
            text = item.title,
            style = GlanceTextStyle(
                color = palette.textPrimary,
                fontSize = 12.sp,
                fontWeight = GlanceFontWeight.Bold
            ),
            maxLines = 1
        )
        if (showCountSubtitle) {
            GlanceText(
                text = item.subtitle,
                style = GlanceTextStyle(
                    color = if (item.isReady) palette.accent else palette.textMuted,
                    fontSize = 10.sp
                ),
                maxLines = 1
            )
        }
    }
}
