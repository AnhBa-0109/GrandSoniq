package ntu.ntth.grandsoniq.integration.widget

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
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
import androidx.glance.text.FontWeight as GlanceFontWeight
import androidx.glance.text.Text as GlanceText
import androidx.glance.text.TextStyle as GlanceTextStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.R

/**
 * Widget Lời bài hát (4x2) hỗ trợ nền sáng/tối và hiển thị nút Đăng nhập khi chưa đăng nhập và chưa có bài đang phát.
 */
class LyricsAppWidget : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = LyricsGlanceWidget()

    companion object {
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateAllWidgets(context: Context) {
            val appContext = context.applicationContext
            widgetScope.launch {
                runCatching {
                    LyricsGlanceWidget().updateAll(appContext)
                }
            }
        }
    }
}

private class LyricsGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initialState = WidgetPlaybackCache(context).read()
        val openLyrics = openAppAction(
            context = context,
            destination = WidgetDeepLinks.DEST_LYRICS,
            uriSuffix = "lyrics"
        )
        val openHome = openAppAction(
            context = context,
            destination = WidgetDeepLinks.DEST_HOME,
            uriSuffix = "lyrics_home"
        )
        val openAuth = openAuthAction(context, uriSuffix = "lyrics_auth")
        val openWidgets = openWidgetManagerAction(context, uriSuffix = "lyrics_widgets")

        provideContent {
            val state by WidgetPlaybackCache.observe(context).collectAsState(initial = initialState)
            val song = state.song
            val config = state.customization
            val palette = config.toGlancePalette()

            val headerText = if (song != null) {
                "${song.title} · ${song.artistName}"
            } else {
                context.getString(R.string.widget_lyrics_title)
            }
            val currentLine = when {
                song == null -> context.getString(R.string.widget_lyrics_idle_line)
                state.currentLyricLine.isNotBlank() -> state.currentLyricLine
                else -> context.getString(R.string.widget_lyrics_missing)
            }
            val nextLine = when {
                song == null -> context.getString(R.string.widget_lyrics_tap_hint)
                state.nextLyricLine.isNotBlank() -> state.nextLyricLine
                else -> context.getString(R.string.widget_lyrics_tap_hint)
            }
            if (!config.isWidgetEnabled(GrandSoniqWidgetType.LYRICS)) {
                WidgetDisabledCard(
                    title = context.getString(R.string.widget_lyrics_label),
                    message = context.getString(R.string.widget_disabled_card_message),
                    actionLabel = context.getString(R.string.widget_disabled_card_action),
                    openManagerAction = openWidgets,
                    palette = palette
                )
            } else if (!state.isLoggedIn && song == null) {
                WidgetSignInCard(
                    title = context.getString(R.string.widget_lyrics_badge),
                    message = context.getString(R.string.widget_login_prompt_lyrics),
                    loginLabel = context.getString(R.string.widget_login_button),
                    loginAction = openAuth,
                    palette = palette
                )
            } else {
                GlanceColumn(
                    modifier = GlanceModifier
                        .glanceFillMaxSize()
                        .glanceBackground(palette.surface)
                        .cornerRadius(palette.cornerRadius)
                        .glancePadding(12.dp)
                        .clickable(if (song != null) openLyrics else openHome),
                    verticalAlignment = GlanceAlignment.Vertical.CenterVertically
                ) {
                    GlanceRow(
                        modifier = GlanceModifier.glanceFillMaxWidth(),
                        verticalAlignment = GlanceAlignment.Vertical.CenterVertically
                    ) {
                        GlanceText(
                            text = context.getString(R.string.widget_lyrics_badge),
                            style = GlanceTextStyle(
                                color = palette.accent,
                                fontSize = 10.sp,
                                fontWeight = GlanceFontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        if (config.showLyricsSongHeader) {
                            GlanceSpacer(modifier = GlanceModifier.defaultWeight())
                            GlanceText(
                                text = headerText,
                                style = GlanceTextStyle(
                                    color = palette.textMuted,
                                    fontSize = 10.sp
                                ),
                                maxLines = 1
                            )
                        }
                    }

                    GlanceSpacer(modifier = GlanceModifier.glanceHeight(8.dp))

                    GlanceText(
                        text = currentLine,
                        style = GlanceTextStyle(
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = GlanceFontWeight.Bold
                        ),
                        maxLines = 2
                    )

                    if (config.showNextLyricLine) {
                        GlanceSpacer(modifier = GlanceModifier.glanceHeight(4.dp))

                        GlanceText(
                            text = nextLine,
                            style = GlanceTextStyle(
                                color = palette.textMuted,
                                fontSize = 12.sp
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
