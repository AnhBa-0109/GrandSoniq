package ntu.ntth.grandsoniq.integration.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image as GlanceImage
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.action.actionStartService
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
import androidx.glance.layout.padding as glancePadding
import androidx.glance.layout.size as glanceSize
import androidx.glance.layout.width as glanceWidth
import androidx.glance.text.FontWeight as GlanceFontWeight
import androidx.glance.text.Text as GlanceText
import androidx.glance.text.TextStyle as GlanceTextStyle
import androidx.glance.unit.ColorProvider
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.transform.RoundedCornersTransformation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.MainActivity
import ntu.ntth.grandsoniq.R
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

/**
 * App Widget tích hợp hoàn toàn giao diện Glance Compose ngay trong [MusicAppWidget]
 * (không cần file XML layout rời) và đồng bộ hai chiều với [PlaybackService].
 */
class MusicAppWidget : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = MusicGlanceWidget()

    companion object {
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateAllWidgets(context: Context) {
            val appContext = context.applicationContext
            widgetScope.launch {
                runCatching {
                    MusicGlanceWidget().updateAll(appContext)
                }
            }
        }
    }
}

private class MusicGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = WidgetPlaybackCache(context).read()
        val song = state.song
        val artworkBitmap = song?.coverUrl
            ?.takeIf { it.isNotBlank() }
            ?.let { loadRoundedBitmap(context, it) }

        val openAppAction = actionStartActivity(
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(PlaybackService.EXTRA_OPEN_PLAYER, true)
            }
        )

        val statusText = when {
            song == null -> context.getString(R.string.widget_status_idle)
            state.isPlaying -> context.getString(R.string.widget_status_playing)
            else -> context.getString(R.string.widget_status_paused)
        }
        val titleText = song?.title?.ifBlank { context.getString(R.string.app_name) }
            ?: context.getString(R.string.app_name)
        val artistText = song?.artistName?.ifBlank { context.getString(R.string.widget_subtitle_idle) }
            ?: context.getString(R.string.widget_subtitle_idle)

        val prevAction: Action = if (song != null) {
            serviceAction(context, PlaybackService.ACTION_WIDGET_PREV)
        } else {
            openAppAction
        }
        val playPauseAction: Action = if (song != null) {
            serviceAction(context, PlaybackService.ACTION_WIDGET_PLAY_PAUSE)
        } else {
            openAppAction
        }
        val nextAction: Action = if (song != null) {
            serviceAction(context, PlaybackService.ACTION_WIDGET_NEXT)
        } else {
            openAppAction
        }

        provideContent {
            GlanceRow(
                modifier = GlanceModifier
                    .glanceFillMaxSize()
                    .glanceBackground(ImageProvider(R.drawable.widget_bg))
                    .cornerRadius(18.dp)
                    .glancePadding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = GlanceAlignment.Vertical.CenterVertically
            ) {
                GlanceBox(
                    modifier = GlanceModifier
                        .glanceSize(52.dp)
                        .glanceBackground(ImageProvider(R.drawable.widget_art_bg))
                        .cornerRadius(12.dp)
                        .clickable(openAppAction),
                    contentAlignment = GlanceAlignment.Center
                ) {
                    GlanceImage(
                        provider = if (artworkBitmap != null) {
                            ImageProvider(artworkBitmap)
                        } else {
                            ImageProvider(R.drawable.logo)
                        },
                        contentDescription = context.getString(R.string.widget_artwork_desc),
                        contentScale = GlanceContentScale.Crop,
                        modifier = GlanceModifier
                            .glanceFillMaxSize()
                            .cornerRadius(12.dp)
                    )
                }

                GlanceSpacer(modifier = GlanceModifier.glanceWidth(12.dp))

                GlanceColumn(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(openAppAction)
                ) {
                    GlanceText(
                        text = statusText,
                        style = GlanceTextStyle(
                            color = ColorProvider(GrandSoniqAccent),
                            fontSize = 11.sp,
                            fontWeight = GlanceFontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    GlanceText(
                        text = titleText,
                        style = GlanceTextStyle(
                            color = ColorProvider(GrandSoniqTextPrimary),
                            fontSize = 15.sp,
                            fontWeight = GlanceFontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    GlanceText(
                        text = artistText,
                        style = GlanceTextStyle(
                            color = ColorProvider(GrandSoniqTextMuted),
                            fontSize = 12.sp
                        ),
                        maxLines = 1
                    )
                }

                GlanceSpacer(modifier = GlanceModifier.glanceWidth(8.dp))

                WidgetIconButton(
                    iconRes = R.drawable.ic_widget_prev,
                    bgRes = R.drawable.widget_control_bg,
                    contentDescription = context.getString(R.string.widget_prev_desc),
                    buttonSize = 36.dp,
                    iconPadding = 8.dp,
                    action = prevAction
                )

                GlanceSpacer(modifier = GlanceModifier.glanceWidth(8.dp))

                WidgetIconButton(
                    iconRes = if (song != null && state.isPlaying) {
                        R.drawable.ic_widget_pause
                    } else {
                        R.drawable.ic_widget_play
                    },
                    bgRes = R.drawable.widget_play_btn_bg,
                    contentDescription = context.getString(R.string.widget_play_pause_desc),
                    buttonSize = 42.dp,
                    iconPadding = 9.dp,
                    action = playPauseAction
                )

                GlanceSpacer(modifier = GlanceModifier.glanceWidth(8.dp))

                WidgetIconButton(
                    iconRes = R.drawable.ic_widget_next,
                    bgRes = R.drawable.widget_control_bg,
                    contentDescription = context.getString(R.string.widget_next_desc),
                    buttonSize = 36.dp,
                    iconPadding = 8.dp,
                    action = nextAction
                )
            }
        }
    }

    private fun serviceAction(context: Context, action: String): Action =
        actionStartService(
            intent = Intent(context, PlaybackService::class.java).apply {
                this.action = action
            },
            isForegroundService = true
        )

    private suspend fun loadRoundedBitmap(context: Context, url: String): Bitmap? = runCatching {
        val request = ImageRequest.Builder(context)
            .data(url)
            .size(160)
            .transformations(RoundedCornersTransformation(24f))
            .allowHardware(false)
            .build()
        val result = context.imageLoader.execute(request) as? SuccessResult
        (result?.drawable as? BitmapDrawable)?.bitmap?.takeUnless { it.isRecycled }
    }.getOrNull()
}

@Composable
private fun WidgetIconButton(
    iconRes: Int,
    bgRes: Int,
    contentDescription: String,
    buttonSize: androidx.compose.ui.unit.Dp,
    iconPadding: androidx.compose.ui.unit.Dp,
    action: Action
) {
    GlanceBox(
        modifier = GlanceModifier
            .glanceSize(buttonSize)
            .glanceBackground(ImageProvider(bgRes))
            .cornerRadius(buttonSize / 2)
            .clickable(action)
            .glancePadding(iconPadding),
        contentAlignment = GlanceAlignment.Center
    ) {
        GlanceImage(
            provider = ImageProvider(iconRes),
            contentDescription = contentDescription,
            contentScale = GlanceContentScale.Fit,
            modifier = GlanceModifier.glanceFillMaxSize()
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
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(GrandSoniqArtworkBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = GrandSoniqAccent,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Đang phát",
                        color = GrandSoniqAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Sau cơn mưa",
                        color = GrandSoniqTextPrimary,
                        fontSize = 15.sp,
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
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(GrandSoniqElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = null,
                        tint = GrandSoniqTextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(GrandSoniqAccent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Pause,
                        contentDescription = null,
                        tint = GrandSoniqOnAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(GrandSoniqElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = null,
                        tint = GrandSoniqTextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
