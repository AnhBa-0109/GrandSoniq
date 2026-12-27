package ntu.ntth.grandsoniq.integration.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image as GlanceImage
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background as glanceBackground
import androidx.glance.layout.Alignment as GlanceAlignment
import androidx.glance.layout.Box as GlanceBox
import androidx.glance.layout.Column as GlanceColumn
import androidx.glance.layout.ContentScale as GlanceContentScale
import androidx.glance.layout.Row as GlanceRow
import androidx.glance.layout.Spacer as GlanceSpacer
import androidx.glance.layout.fillMaxSize as glanceFillMaxSize
import androidx.glance.layout.fillMaxWidth as glanceFillMaxWidth
import androidx.glance.layout.height as glanceHeight
import androidx.glance.layout.padding as glancePadding
import androidx.glance.layout.size as glanceSize
import androidx.glance.layout.width as glanceWidth
import androidx.glance.text.FontWeight as GlanceFontWeight
import androidx.glance.text.Text as GlanceText
import androidx.glance.text.TextStyle as GlanceTextStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.common.DateTimeUtils
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.feature.player.service.PlaybackService
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqArtworkBg
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqBackground
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqDivider
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqElevated
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqOnAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqPanel
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextMuted
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTextPrimary
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import ntu.ntth.grandsoniq.core.ui.icons.GrandSoniqIcons

/**
 * Widget Đang phát hỗ trợ nền sáng/tối và kích thước responsive 2x2, 4x2, 4x4:
 * - Điều khiển Trước / Phát-Tạm dừng / Sau / Yêu thích qua MediaSessionService không cần mở app.
 * - Khi chưa đăng nhập và chưa có bài đang phát sẽ hiện nút Đăng nhập.
 */
class MusicAppWidget : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = MusicGlanceWidget()

    companion object {
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateAllWidgets(context: Context) {
            val appContext = context.applicationContext
            widgetScope.launch {
                runCatching { MusicGlanceWidget().updateAll(appContext) }
                runCatching { MusicCompactGlanceWidget().updateAll(appContext) }
                runCatching { MusicLargeGlanceWidget().updateAll(appContext) }
            }
        }
    }
}

class MusicCompactAppWidget : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MusicCompactGlanceWidget()
}

class MusicLargeAppWidget : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MusicLargeGlanceWidget()
}

private class MusicCompactGlanceWidget : MusicGlanceWidget(forcedStyle = WidgetLayoutStyle.COMPACT)

private class MusicLargeGlanceWidget : MusicGlanceWidget(forcedStyle = WidgetLayoutStyle.LARGE)

private open class MusicGlanceWidget(
    private val forcedStyle: WidgetLayoutStyle? = null
) : GlanceAppWidget() {

    companion object {
        private val SIZE_COMPACT_2X2 = DpSize(120.dp, 110.dp)
        private val SIZE_MEDIUM_4X2 = DpSize(220.dp, 110.dp)
        private val SIZE_LARGE_4X4 = DpSize(220.dp, 180.dp)
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(SIZE_COMPACT_2X2, SIZE_MEDIUM_4X2, SIZE_LARGE_4X4)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initialState = WidgetPlaybackCache(context).read()
        val initialCoverUrl = initialState.song?.coverUrl.orEmpty()
        val initialBitmap = initialCoverUrl
            .takeIf { it.isNotBlank() }
            ?.let { loadRoundedWidgetBitmap(context, it) }

        val openPlayer = openAppAction(context, WidgetDeepLinks.DEST_PLAYER, uriSuffix = "now_playing")
        val openHome = openAppAction(context, WidgetDeepLinks.DEST_HOME, uriSuffix = "now_playing_home")
        val openAuth = openAuthAction(context, uriSuffix = "now_playing_auth")
        val openWidgets = openWidgetManagerAction(context, uriSuffix = "now_playing_widgets")

        provideContent {
            val state by WidgetPlaybackCache.observe(context).collectAsState(initial = initialState)
            val song = state.song
            val config = state.customization
            val palette = config.toGlancePalette()

            var artworkBitmap by remember { mutableStateOf(initialBitmap) }
            var loadedCoverUrl by remember { mutableStateOf(initialCoverUrl) }
            LaunchedEffect(song?.coverUrl) {
                val targetUrl = song?.coverUrl.orEmpty()
                if (targetUrl != loadedCoverUrl) {
                    loadedCoverUrl = targetUrl
                    artworkBitmap = targetUrl
                        .takeIf { it.isNotBlank() }
                        ?.let { loadRoundedWidgetBitmap(context, it) }
                }
            }

            val statusText = when {
                song == null -> context.getString(R.string.widget_status_idle)
                state.isPlaying -> context.getString(R.string.widget_status_playing)
                else -> context.getString(R.string.widget_status_paused)
            }
            val titleText = song?.title?.ifBlank { context.getString(R.string.app_name) }
                ?: context.getString(R.string.app_name)
            val artistText = song?.artistName?.ifBlank { context.getString(R.string.widget_subtitle_idle) }
                ?: context.getString(R.string.widget_subtitle_idle)

            val cardTapAction: Action = if (song != null) openPlayer else openHome
            val prevAction: Action = if (song != null) {
                playbackServiceAction(context, PlaybackService.ACTION_WIDGET_PREV, "prev")
            } else {
                openHome
            }
            val playPauseAction: Action = if (song != null) {
                playbackServiceAction(context, PlaybackService.ACTION_WIDGET_PLAY_PAUSE, "play_pause")
            } else {
                openHome
            }
            val nextAction: Action = if (song != null) {
                playbackServiceAction(context, PlaybackService.ACTION_WIDGET_NEXT, "next")
            } else {
                openHome
            }
            val favoriteAction: Action = if (song != null) {
                playbackServiceAction(
                    context,
                    PlaybackService.ACTION_WIDGET_TOGGLE_FAVORITE,
                    "fav_${song.id}"
                )
            } else {
                openHome
            }

            val upcomingSongs = if (state.currentIndex >= 0 && state.currentIndex + 1 < state.queue.size) {
                val rawUpcoming = ((state.currentIndex + 1) until state.queue.size)
                    .map { idx -> idx to state.queue[idx] }
                    .filter { (_, upcoming) -> upcoming.id !in state.autoplaySongIds }
                val userQueued = rawUpcoming.takeWhile { (_, upcoming) -> upcoming.id in state.userQueuedSongIds }
                val playlistUpcoming = rawUpcoming.drop(userQueued.size)
                (userQueued + playlistUpcoming).take(3)
            } else {
                emptyList()
            }

            val size = LocalSize.current
            if (!config.isWidgetEnabled(GrandSoniqWidgetType.NOW_PLAYING)) {
                WidgetDisabledCard(
                    title = context.getString(R.string.widget_now_playing_label),
                    message = context.getString(R.string.widget_disabled_card_message),
                    actionLabel = context.getString(R.string.widget_disabled_card_action),
                    openManagerAction = openWidgets,
                    palette = palette
                )
            } else if (!state.isLoggedIn && song == null) {
                WidgetSignInCard(
                    title = context.getString(R.string.widget_now_playing_label),
                    message = context.getString(R.string.widget_login_prompt_music),
                    loginLabel = context.getString(R.string.widget_login_button),
                    loginAction = openAuth,
                    palette = palette
                )
            } else {
                val preferredStyle = forcedStyle ?: config.styleFor(GrandSoniqWidgetType.NOW_PLAYING)
                val useCompact = when (preferredStyle) {
                    WidgetLayoutStyle.COMPACT -> true
                    WidgetLayoutStyle.MEDIUM, WidgetLayoutStyle.LARGE -> false
                    WidgetLayoutStyle.AUTO -> size.width < SIZE_MEDIUM_4X2.width
                }
                val useLarge = when (preferredStyle) {
                    WidgetLayoutStyle.LARGE -> true
                    WidgetLayoutStyle.COMPACT, WidgetLayoutStyle.MEDIUM -> false
                    WidgetLayoutStyle.AUTO -> size.height >= SIZE_LARGE_4X4.height &&
                        size.width >= SIZE_LARGE_4X4.width
                }
                val isCompactHeightForLarge = size.height < SIZE_LARGE_4X4.height
                when {
                    useLarge -> {
                        LargeNowPlayingWidgetContent(
                            context = context,
                            state = state,
                            config = config,
                            palette = palette,
                            artworkBitmap = artworkBitmap,
                            statusText = statusText,
                            titleText = titleText,
                            artistText = artistText,
                            upcomingSongs = upcomingSongs,
                            compactHeight = isCompactHeightForLarge,
                            openPlayer = cardTapAction,
                            favoriteAction = favoriteAction,
                            prevAction = prevAction,
                            playPauseAction = playPauseAction,
                            nextAction = nextAction
                        )
                    }

                    useCompact -> {
                        CompactNowPlayingWidgetContent(
                            context = context,
                            state = state,
                            config = config,
                            palette = palette,
                            artworkBitmap = artworkBitmap,
                            titleText = titleText,
                            artistText = artistText,
                            openPlayer = cardTapAction,
                            favoriteAction = favoriteAction,
                            prevAction = prevAction,
                            playPauseAction = playPauseAction,
                            nextAction = nextAction
                        )
                    }

                    else -> {
                        MediumNowPlayingWidgetContent(
                            context = context,
                            state = state,
                            config = config,
                            palette = palette,
                            artworkBitmap = artworkBitmap,
                            statusText = statusText,
                            titleText = titleText,
                            artistText = artistText,
                            openPlayer = cardTapAction,
                            favoriteAction = favoriteAction,
                            prevAction = prevAction,
                            playPauseAction = playPauseAction,
                            nextAction = nextAction
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactNowPlayingWidgetContent(
    context: Context,
    state: WidgetPlaybackState,
    config: WidgetCustomizationConfig,
    palette: WidgetGlancePalette,
    artworkBitmap: Bitmap?,
    titleText: String,
    artistText: String,
    openPlayer: Action,
    favoriteAction: Action,
    prevAction: Action,
    playPauseAction: Action,
    nextAction: Action
) {
    val song = state.song
    GlanceColumn(
        modifier = GlanceModifier
            .glanceFillMaxSize()
            .glanceBackground(palette.surface)
            .cornerRadius(palette.cornerRadius)
            .glancePadding(10.dp),
        verticalAlignment = GlanceAlignment.Vertical.CenterVertically
    ) {
        GlanceRow(
            modifier = GlanceModifier.glanceFillMaxWidth(),
            verticalAlignment = GlanceAlignment.Vertical.CenterVertically
        ) {
            if (config.showArtwork) {
                WidgetArtworkBox(
                    artworkBitmap = artworkBitmap,
                    contentDescription = context.getString(R.string.widget_artwork_desc),
                    sizeDp = 42,
                    palette = palette,
                    onClick = openPlayer
                )
                GlanceSpacer(modifier = GlanceModifier.glanceWidth(8.dp))
            }
            GlanceColumn(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(openPlayer)
            ) {
                GlanceText(
                    text = titleText,
                    style = GlanceTextStyle(
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = GlanceFontWeight.Bold
                    ),
                    maxLines = 1
                )
                GlanceText(
                    text = artistText,
                    style = GlanceTextStyle(
                        color = palette.textMuted,
                        fontSize = 11.sp
                    ),
                    maxLines = 1
                )
            }
            if (config.showFavoriteButton) {
                GlanceSpacer(modifier = GlanceModifier.glanceWidth(4.dp))
                WidgetIconButton(
                    iconRes = if (state.isFavorite) {
                        R.drawable.ic_widget_heart_filled
                    } else {
                        R.drawable.ic_widget_heart_outline
                    },
                    contentDescription = context.getString(R.string.widget_favorite_desc),
                    buttonSize = 28.dp,
                    iconPadding = 6.dp,
                    action = favoriteAction,
                    bgColor = palette.control,
                    iconTint = if (state.isFavorite) palette.accent else palette.textPrimary
                )
            }
        }

        GlanceSpacer(modifier = GlanceModifier.glanceHeight(8.dp))

        GlanceRow(
            modifier = GlanceModifier.glanceFillMaxWidth(),
            horizontalAlignment = GlanceAlignment.Horizontal.CenterHorizontally,
            verticalAlignment = GlanceAlignment.Vertical.CenterVertically
        ) {
            WidgetIconButton(
                iconRes = R.drawable.ic_widget_prev,
                contentDescription = context.getString(R.string.widget_prev_desc),
                buttonSize = 32.dp,
                iconPadding = 7.dp,
                action = prevAction,
                bgColor = palette.control,
                iconTint = palette.textPrimary
            )
            GlanceSpacer(modifier = GlanceModifier.glanceWidth(8.dp))
            WidgetIconButton(
                iconRes = if (song != null && state.isPlaying) {
                    R.drawable.ic_widget_pause
                } else {
                    R.drawable.ic_widget_play
                },
                contentDescription = context.getString(R.string.widget_play_pause_desc),
                buttonSize = 36.dp,
                iconPadding = 8.dp,
                action = playPauseAction,
                bgColor = palette.accentFill,
                iconTint = palette.onAccent
            )
            GlanceSpacer(modifier = GlanceModifier.glanceWidth(8.dp))
            WidgetIconButton(
                iconRes = R.drawable.ic_widget_next,
                contentDescription = context.getString(R.string.widget_next_desc),
                buttonSize = 32.dp,
                iconPadding = 7.dp,
                action = nextAction,
                bgColor = palette.control,
                iconTint = palette.textPrimary
            )
        }
    }
}

@Composable
private fun MediumNowPlayingWidgetContent(
    context: Context,
    state: WidgetPlaybackState,
    config: WidgetCustomizationConfig,
    palette: WidgetGlancePalette,
    artworkBitmap: Bitmap?,
    statusText: String,
    titleText: String,
    artistText: String,
    openPlayer: Action,
    favoriteAction: Action,
    prevAction: Action,
    playPauseAction: Action,
    nextAction: Action
) {
    val song = state.song
    GlanceRow(
        modifier = GlanceModifier
            .glanceFillMaxSize()
            .glanceBackground(palette.surface)
            .cornerRadius(palette.cornerRadius)
            .glancePadding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = GlanceAlignment.Vertical.CenterVertically
    ) {
        if (config.showArtwork) {
            WidgetArtworkBox(
                artworkBitmap = artworkBitmap,
                contentDescription = context.getString(R.string.widget_artwork_desc),
                sizeDp = 50,
                palette = palette,
                onClick = openPlayer
            )
            GlanceSpacer(modifier = GlanceModifier.glanceWidth(10.dp))
        }

        GlanceColumn(
            modifier = GlanceModifier
                .defaultWeight()
                .clickable(openPlayer)
        ) {
            if (config.showStatusLabel) {
                GlanceText(
                    text = statusText,
                    style = GlanceTextStyle(
                        color = palette.accent,
                        fontSize = 10.sp,
                        fontWeight = GlanceFontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
            GlanceText(
                text = titleText,
                style = GlanceTextStyle(
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = GlanceFontWeight.Bold
                ),
                maxLines = 1
            )
            GlanceText(
                text = artistText,
                style = GlanceTextStyle(
                    color = palette.textMuted,
                    fontSize = 12.sp
                ),
                maxLines = 1
            )
        }

        if (config.showFavoriteButton) {
            GlanceSpacer(modifier = GlanceModifier.glanceWidth(6.dp))
            WidgetIconButton(
                iconRes = if (state.isFavorite) {
                    R.drawable.ic_widget_heart_filled
                } else {
                    R.drawable.ic_widget_heart_outline
                },
                contentDescription = context.getString(R.string.widget_favorite_desc),
                buttonSize = 32.dp,
                iconPadding = 7.dp,
                action = favoriteAction,
                bgColor = palette.control,
                iconTint = if (state.isFavorite) palette.accent else palette.textPrimary
            )
        }

        GlanceSpacer(modifier = GlanceModifier.glanceWidth(6.dp))

        WidgetIconButton(
            iconRes = R.drawable.ic_widget_prev,
            contentDescription = context.getString(R.string.widget_prev_desc),
            buttonSize = 32.dp,
            iconPadding = 7.dp,
            action = prevAction,
            bgColor = palette.control,
            iconTint = palette.textPrimary
        )

        GlanceSpacer(modifier = GlanceModifier.glanceWidth(6.dp))

        WidgetIconButton(
            iconRes = if (song != null && state.isPlaying) {
                R.drawable.ic_widget_pause
            } else {
                R.drawable.ic_widget_play
            },
            contentDescription = context.getString(R.string.widget_play_pause_desc),
            buttonSize = 38.dp,
            iconPadding = 8.dp,
            action = playPauseAction,
            bgColor = palette.accentFill,
            iconTint = palette.onAccent
        )

        GlanceSpacer(modifier = GlanceModifier.glanceWidth(6.dp))

        WidgetIconButton(
            iconRes = R.drawable.ic_widget_next,
            contentDescription = context.getString(R.string.widget_next_desc),
            buttonSize = 32.dp,
            iconPadding = 7.dp,
            action = nextAction,
            bgColor = palette.control,
            iconTint = palette.textPrimary
        )
    }
}

@Composable
private fun LargeNowPlayingWidgetContent(
    context: Context,
    state: WidgetPlaybackState,
    config: WidgetCustomizationConfig,
    palette: WidgetGlancePalette,
    artworkBitmap: Bitmap?,
    statusText: String,
    titleText: String,
    artistText: String,
    upcomingSongs: List<Pair<Int, Song>>,
    compactHeight: Boolean,
    openPlayer: Action,
    favoriteAction: Action,
    prevAction: Action,
    playPauseAction: Action,
    nextAction: Action
) {
    val song = state.song
    val durationMs = state.durationMs
    val progress = if (durationMs > 0L) {
        (state.currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        state.progress.coerceIn(0f, 1f)
    }

    GlanceColumn(
        modifier = GlanceModifier
            .glanceFillMaxSize()
            .glanceBackground(palette.surface)
            .cornerRadius(palette.cornerRadius)
            .glancePadding(if (compactHeight) 10.dp else 12.dp)
    ) {
        GlanceRow(
            modifier = GlanceModifier.glanceFillMaxWidth(),
            verticalAlignment = GlanceAlignment.Vertical.CenterVertically
        ) {
            if (config.showArtwork) {
                WidgetArtworkBox(
                    artworkBitmap = artworkBitmap,
                    contentDescription = context.getString(R.string.widget_artwork_desc),
                    sizeDp = if (compactHeight) 38 else 52,
                    palette = palette,
                    onClick = openPlayer
                )
                GlanceSpacer(modifier = GlanceModifier.glanceWidth(if (compactHeight) 8.dp else 10.dp))
            }
            GlanceColumn(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(openPlayer)
            ) {
                if (config.showStatusLabel) {
                    GlanceText(
                        text = statusText,
                        style = GlanceTextStyle(
                            color = palette.accent,
                            fontSize = 10.sp,
                            fontWeight = GlanceFontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
                GlanceText(
                    text = titleText,
                    style = GlanceTextStyle(
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = GlanceFontWeight.Bold
                    ),
                    maxLines = 1
                )
                GlanceText(
                    text = artistText,
                    style = GlanceTextStyle(
                        color = palette.textMuted,
                        fontSize = 12.sp
                    ),
                    maxLines = 1
                )
            }
            if (config.showFavoriteButton) {
                GlanceSpacer(modifier = GlanceModifier.glanceWidth(6.dp))
                WidgetIconButton(
                    iconRes = if (state.isFavorite) {
                        R.drawable.ic_widget_heart_filled
                    } else {
                        R.drawable.ic_widget_heart_outline
                    },
                    contentDescription = context.getString(R.string.widget_favorite_desc),
                    buttonSize = 34.dp,
                    iconPadding = 8.dp,
                    action = favoriteAction,
                    bgColor = palette.control,
                    iconTint = if (state.isFavorite) palette.accent else palette.textPrimary
                )
            }
        }

        GlanceSpacer(modifier = GlanceModifier.glanceHeight(if (compactHeight) 5.dp else 8.dp))

        LinearProgressIndicator(
            progress = progress,
            modifier = GlanceModifier
                .glanceFillMaxWidth()
                .glanceHeight(4.dp)
                .cornerRadius(2.dp),
            color = palette.accent,
            backgroundColor = palette.divider
        )

        GlanceSpacer(modifier = GlanceModifier.glanceHeight(if (compactHeight) 3.dp else 4.dp))

        GlanceRow(
            modifier = GlanceModifier.glanceFillMaxWidth(),
            verticalAlignment = GlanceAlignment.Vertical.CenterVertically
        ) {
            GlanceText(
                text = DateTimeUtils.formatTrackDuration(state.currentPositionMs),
                style = GlanceTextStyle(
                    color = palette.textMuted,
                    fontSize = 10.sp
                )
            )
            GlanceSpacer(modifier = GlanceModifier.defaultWeight())
            GlanceRow(verticalAlignment = GlanceAlignment.Vertical.CenterVertically) {
                WidgetIconButton(
                    iconRes = R.drawable.ic_widget_prev,
                    contentDescription = context.getString(R.string.widget_prev_desc),
                    buttonSize = if (compactHeight) 28.dp else 32.dp,
                    iconPadding = if (compactHeight) 6.dp else 7.dp,
                    action = prevAction,
                    bgColor = palette.control,
                    iconTint = palette.textPrimary
                )
                GlanceSpacer(modifier = GlanceModifier.glanceWidth(8.dp))
                WidgetIconButton(
                    iconRes = if (song != null && state.isPlaying) {
                        R.drawable.ic_widget_pause
                    } else {
                        R.drawable.ic_widget_play
                    },
                    contentDescription = context.getString(R.string.widget_play_pause_desc),
                    buttonSize = if (compactHeight) 34.dp else 38.dp,
                    iconPadding = if (compactHeight) 7.dp else 8.dp,
                    action = playPauseAction,
                    bgColor = palette.accentFill,
                    iconTint = palette.onAccent
                )
                GlanceSpacer(modifier = GlanceModifier.glanceWidth(8.dp))
                WidgetIconButton(
                    iconRes = R.drawable.ic_widget_next,
                    contentDescription = context.getString(R.string.widget_next_desc),
                    buttonSize = if (compactHeight) 28.dp else 32.dp,
                    iconPadding = if (compactHeight) 6.dp else 7.dp,
                    action = nextAction,
                    bgColor = palette.control,
                    iconTint = palette.textPrimary
                )
            }
            GlanceSpacer(modifier = GlanceModifier.defaultWeight())
            GlanceText(
                text = DateTimeUtils.formatTrackDuration(durationMs),
                style = GlanceTextStyle(
                    color = palette.textMuted,
                    fontSize = 10.sp
                )
            )
        }

        if (config.showUpcomingQueue) {
            GlanceSpacer(modifier = GlanceModifier.glanceHeight(if (compactHeight) 4.dp else 8.dp))

            if (!compactHeight) {
                GlanceText(
                    text = context.getString(R.string.widget_up_next),
                    style = GlanceTextStyle(
                        color = palette.accent,
                        fontSize = 11.sp,
                        fontWeight = GlanceFontWeight.Bold
                    ),
                    maxLines = 1
                )
                GlanceSpacer(modifier = GlanceModifier.glanceHeight(4.dp))
            }

            val visibleUpcoming = if (compactHeight) upcomingSongs.take(1) else upcomingSongs
            if (visibleUpcoming.isEmpty()) {
                GlanceBox(
                    modifier = GlanceModifier
                        .glanceFillMaxWidth()
                        .glanceBackground(palette.tile)
                        .cornerRadius(10.dp)
                        .glancePadding(horizontal = 10.dp, vertical = 8.dp)
                        .clickable(openPlayer)
                ) {
                    GlanceText(
                        text = context.getString(R.string.widget_up_next_empty),
                        style = GlanceTextStyle(
                            color = palette.textMuted,
                            fontSize = 11.sp
                        ),
                        maxLines = 1
                    )
                }
            } else {
                visibleUpcoming.forEachIndexed { idx, (queueIndex, upcomingSong) ->
                    if (idx > 0) {
                        GlanceSpacer(modifier = GlanceModifier.glanceHeight(4.dp))
                    }
                    val playQueueItemAction = playbackServiceAction(
                        context = context,
                        action = PlaybackService.ACTION_WIDGET_PLAY_QUEUE_INDEX,
                        uriSuffix = "queue_$queueIndex"
                    ) {
                        putExtra(PlaybackService.EXTRA_QUEUE_INDEX, queueIndex)
                    }
                    GlanceRow(
                        modifier = GlanceModifier
                            .glanceFillMaxWidth()
                            .glanceBackground(palette.tile)
                            .cornerRadius(10.dp)
                            .glancePadding(horizontal = 10.dp, vertical = 6.dp)
                            .clickable(playQueueItemAction),
                        verticalAlignment = GlanceAlignment.Vertical.CenterVertically
                    ) {
                        GlanceText(
                            text = "${idx + 1}.",
                            style = GlanceTextStyle(
                                color = palette.accent,
                                fontSize = 11.sp,
                                fontWeight = GlanceFontWeight.Bold
                            )
                        )
                        GlanceSpacer(modifier = GlanceModifier.glanceWidth(6.dp))
                        GlanceText(
                            text = upcomingSong.title.ifBlank { context.getString(R.string.app_name) },
                            style = GlanceTextStyle(
                                color = palette.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = GlanceFontWeight.Medium
                            ),
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight()
                        )
                        GlanceSpacer(modifier = GlanceModifier.glanceWidth(6.dp))
                        val isUserQueued = upcomingSong.id in state.userQueuedSongIds
                        val subtitleText = if (isUserQueued) {
                            val userBadge = context.getString(R.string.widget_up_next_user_badge)
                            if (upcomingSong.artistName.isNotBlank()) {
                                "$userBadge · ${upcomingSong.artistName}"
                            } else {
                                userBadge
                            }
                        } else {
                            upcomingSong.artistName
                        }
                        GlanceText(
                            text = subtitleText,
                            style = GlanceTextStyle(
                                color = if (isUserQueued) palette.accent else palette.textMuted,
                                fontSize = 11.sp
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetArtworkBox(
    artworkBitmap: Bitmap?,
    contentDescription: String,
    sizeDp: Int,
    palette: WidgetGlancePalette,
    onClick: Action
) {
    GlanceBox(
        modifier = GlanceModifier
            .glanceSize(sizeDp.dp)
            .glanceBackground(palette.tile)
            .cornerRadius(12.dp)
            .clickable(onClick),
        contentAlignment = GlanceAlignment.Center
    ) {
        GlanceImage(
            provider = if (artworkBitmap != null) {
                ImageProvider(artworkBitmap)
            } else {
                ImageProvider(R.drawable.logo)
            },
            contentDescription = contentDescription,
            contentScale = GlanceContentScale.Crop,
            modifier = GlanceModifier
                .glanceFillMaxSize()
                .cornerRadius(12.dp)
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF111514)
@Composable
private fun MusicAppWidgetPreview() {
    GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
        Box(
            modifier = Modifier
                .background(GrandSoniqBackground)
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(GrandSoniqPanel)
                    .border(1.dp, GrandSoniqDivider, RoundedCornerShape(18.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(GrandSoniqArtworkBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = GrandSoniqIcons.MusicNote,
                        contentDescription = null,
                        tint = GrandSoniqAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Đang phát",
                        color = GrandSoniqAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Sau cơn mưa",
                        color = GrandSoniqTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "An Nhiên",
                        color = GrandSoniqTextMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(GrandSoniqElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = GrandSoniqIcons.FavoriteFilled,
                        contentDescription = null,
                        tint = GrandSoniqAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(GrandSoniqElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = GrandSoniqIcons.SkipPrevious,
                        contentDescription = null,
                        tint = GrandSoniqTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(GrandSoniqAccent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = GrandSoniqIcons.Pause,
                        contentDescription = null,
                        tint = GrandSoniqOnAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(GrandSoniqElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = GrandSoniqIcons.SkipNext,
                        contentDescription = null,
                        tint = GrandSoniqTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
