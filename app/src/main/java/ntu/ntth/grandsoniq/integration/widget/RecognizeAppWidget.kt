package ntu.ntth.grandsoniq.integration.widget

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image as GlanceImage
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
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

/**
 * Widget Nhận diện bài hát (1x1, 2x1), hỗ trợ nền sáng/tối và nút Đăng nhập khi chưa đăng nhập.
 */
class RecognizeAppWidget : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = RecognizeGlanceWidget()

    companion object {
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateAllWidgets(context: Context) {
            val appContext = context.applicationContext
            widgetScope.launch {
                runCatching {
                    RecognizeGlanceWidget().updateAll(appContext)
                }
            }
        }
    }
}

private class RecognizeGlanceWidget : GlanceAppWidget() {

    companion object {
        private val SIZE_1X1 = DpSize(56.dp, 56.dp)
        private val SIZE_2X1 = DpSize(120.dp, 56.dp)
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(SIZE_1X1, SIZE_2X1))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initialState = WidgetPlaybackCache(context).read()
        val openRecognize = openAppAction(
            context = context,
            destination = WidgetDeepLinks.DEST_RECOGNIZE,
            noticeMessage = null,
            uriSuffix = "recognize"
        )
        val openAuth = openAuthAction(context, uriSuffix = "recognize_auth")

        provideContent {
            val state by WidgetPlaybackCache.observe(context).collectAsState(initial = initialState)
            val size = LocalSize.current
            val isWide = size.width >= SIZE_2X1.width
            val primaryAction = if (state.isLoggedIn) openRecognize else openAuth

            if (isWide) {
                GlanceRow(
                    modifier = GlanceModifier
                        .glanceFillMaxSize()
                        .glanceBackground(ImageProvider(R.drawable.widget_bg))
                        .cornerRadius(18.dp)
                        .glancePadding(horizontal = 12.dp, vertical = 10.dp)
                        .clickable(primaryAction),
                    verticalAlignment = GlanceAlignment.Vertical.CenterVertically
                ) {
                    GlanceBox(
                        modifier = GlanceModifier
                            .glanceSize(40.dp)
                            .glanceBackground(ImageProvider(R.drawable.widget_play_btn_bg))
                            .cornerRadius(20.dp)
                            .glancePadding(9.dp),
                        contentAlignment = GlanceAlignment.Center
                    ) {
                        GlanceImage(
                            provider = ImageProvider(R.drawable.ic_widget_mic),
                            contentDescription = context.getString(R.string.widget_recognize_title),
                            contentScale = GlanceContentScale.Fit,
                            modifier = GlanceModifier.glanceFillMaxSize()
                        )
                    }
                    GlanceSpacer(modifier = GlanceModifier.glanceWidth(10.dp))
                    GlanceColumn(modifier = GlanceModifier.defaultWeight()) {
                        GlanceText(
                            text = context.getString(R.string.widget_recognize_title),
                            style = GlanceTextStyle(
                                color = WidgetColors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = GlanceFontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        GlanceText(
                            text = if (state.isLoggedIn) {
                                WidgetPlaybackCache(context).readLastRecognition()?.let { "${it.title} · ${it.artistName}" }
                                    ?: context.getString(R.string.widget_recognize_idle_subtitle)
                            } else {
                                context.getString(R.string.widget_login_button)
                            },
                            style = GlanceTextStyle(
                                color = WidgetColors.accent,
                                fontSize = 11.sp
                            ),
                            maxLines = 1
                        )
                    }
                    if (!state.isLoggedIn) {
                        GlanceSpacer(modifier = GlanceModifier.glanceWidth(6.dp))
                        WidgetLoginButton(
                            label = context.getString(R.string.widget_login_button),
                            action = openAuth
                        )
                    }
                }
            } else {
                GlanceColumn(
                    modifier = GlanceModifier
                        .glanceFillMaxSize()
                        .glanceBackground(ImageProvider(R.drawable.widget_bg))
                        .cornerRadius(18.dp)
                        .glancePadding(8.dp)
                        .clickable(primaryAction),
                    horizontalAlignment = GlanceAlignment.Horizontal.CenterHorizontally,
                    verticalAlignment = GlanceAlignment.Vertical.CenterVertically
                ) {
                    GlanceBox(
                        modifier = GlanceModifier
                            .glanceSize(34.dp)
                            .glanceBackground(ImageProvider(R.drawable.widget_play_btn_bg))
                            .cornerRadius(17.dp)
                            .glancePadding(7.dp),
                        contentAlignment = GlanceAlignment.Center
                    ) {
                        GlanceImage(
                            provider = ImageProvider(R.drawable.ic_widget_mic),
                            contentDescription = context.getString(R.string.widget_recognize_title),
                            contentScale = GlanceContentScale.Fit,
                            modifier = GlanceModifier.glanceFillMaxSize()
                        )
                    }
                    GlanceSpacer(modifier = GlanceModifier.glanceHeight(4.dp))
                    GlanceText(
                        text = if (state.isLoggedIn) {
                            WidgetPlaybackCache(context).readLastRecognition()?.title
                                ?: context.getString(R.string.widget_recognize_idle_title)
                        } else {
                            context.getString(R.string.widget_login_button)
                        },
                        style = GlanceTextStyle(
                            color = if (state.isLoggedIn) WidgetColors.textMuted else WidgetColors.accent,
                            fontSize = 9.sp,
                            fontWeight = GlanceFontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}
