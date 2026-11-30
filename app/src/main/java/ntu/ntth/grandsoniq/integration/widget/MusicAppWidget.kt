package ntu.ntth.grandsoniq.integration.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.widget.RemoteViews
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
import coil.ImageLoader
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
 * App Widget điều khiển phát/tạm dừng, chuyển bài trên màn hình chính thiết bị
 * và đồng bộ hai chiều với [PlaybackService].
 */
class MusicAppWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                renderWidgets(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateAllWidgets(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(ComponentName(appContext, MusicAppWidget::class.java))
            if (ids.isEmpty()) return
            widgetScope.launch {
                renderWidgets(appContext, manager, ids)
            }
        }

        private suspend fun renderWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val state = WidgetPlaybackCache(context).read()
            val song = state.song
            val artworkBitmap = song?.coverUrl
                ?.takeIf { it.isNotBlank() }
                ?.let { loadRoundedBitmap(context, it) }

            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_music_player)

                if (song == null) {
                    views.setTextViewText(
                        R.id.widget_status,
                        context.getString(R.string.widget_status_idle)
                    )
                    views.setTextViewText(
                        R.id.widget_title,
                        context.getString(R.string.app_name)
                    )
                    views.setTextViewText(
                        R.id.widget_artist,
                        context.getString(R.string.widget_subtitle_idle)
                    )
                    views.setImageViewResource(R.id.widget_artwork, R.drawable.logo)
                    views.setImageViewResource(R.id.widget_btn_play_pause, R.drawable.ic_widget_play)
                } else {
                    views.setTextViewText(
                        R.id.widget_status,
                        context.getString(
                            if (state.isPlaying) R.string.widget_status_playing
                            else R.string.widget_status_paused
                        )
                    )
                    views.setTextViewText(
                        R.id.widget_title,
                        song.title.ifBlank { context.getString(R.string.app_name) }
                    )
                    views.setTextViewText(
                        R.id.widget_artist,
                        song.artistName.ifBlank { context.getString(R.string.widget_subtitle_idle) }
                    )
                    if (artworkBitmap != null) {
                        views.setImageViewBitmap(R.id.widget_artwork, artworkBitmap)
                    } else {
                        views.setImageViewResource(R.id.widget_artwork, R.drawable.logo)
                    }
                    views.setImageViewResource(
                        R.id.widget_btn_play_pause,
                        if (state.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
                    )
                }

                val openAppIntent = buildOpenAppPendingIntent(context)
                views.setOnClickPendingIntent(R.id.widget_artwork, openAppIntent)
                views.setOnClickPendingIntent(R.id.widget_info_container, openAppIntent)

                if (song != null) {
                    views.setOnClickPendingIntent(
                        R.id.widget_btn_play_pause,
                        buildServicePendingIntent(
                            context = context,
                            requestCode = 101,
                            action = PlaybackService.ACTION_WIDGET_PLAY_PAUSE
                        )
                    )
                    views.setOnClickPendingIntent(
                        R.id.widget_btn_prev,
                        buildServicePendingIntent(
                            context = context,
                            requestCode = 102,
                            action = PlaybackService.ACTION_WIDGET_PREV
                        )
                    )
                    views.setOnClickPendingIntent(
                        R.id.widget_btn_next,
                        buildServicePendingIntent(
                            context = context,
                            requestCode = 103,
                            action = PlaybackService.ACTION_WIDGET_NEXT
                        )
                    )
                } else {
                    views.setOnClickPendingIntent(R.id.widget_btn_play_pause, openAppIntent)
                    views.setOnClickPendingIntent(R.id.widget_btn_prev, openAppIntent)
                    views.setOnClickPendingIntent(R.id.widget_btn_next, openAppIntent)
                }

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }

        private fun buildOpenAppPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(PlaybackService.EXTRA_OPEN_PLAYER, true)
            }
            return PendingIntent.getActivity(
                context,
                100,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun buildServicePendingIntent(
            context: Context,
            requestCode: Int,
            action: String
        ): PendingIntent {
            val intent = Intent(context, PlaybackService::class.java).apply {
                this.action = action
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(context, requestCode, intent, flags)
            } else {
                PendingIntent.getService(context, requestCode, intent, flags)
            }
        }

        private suspend fun loadRoundedBitmap(context: Context, url: String): Bitmap? = runCatching {
            val loader = ImageLoader(context)
            val request = ImageRequest.Builder(context)
                .data(url)
                .size(160)
                .transformations(RoundedCornersTransformation(24f))
                .allowHardware(false)
                .build()
            val result = loader.execute(request) as? SuccessResult
            (result?.drawable as? BitmapDrawable)?.bitmap
        }.getOrNull()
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
