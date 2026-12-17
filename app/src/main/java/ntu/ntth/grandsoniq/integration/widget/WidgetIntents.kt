package ntu.ntth.grandsoniq.integration.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter as GlanceColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image as GlanceImage
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.action.actionStartService
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background as glanceBackground
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.layout.Alignment as GlanceAlignment
import androidx.glance.layout.Box as GlanceBox
import androidx.glance.layout.Column as GlanceColumn
import androidx.glance.layout.ContentScale as GlanceContentScale
import androidx.glance.layout.Spacer as GlanceSpacer
import androidx.glance.layout.fillMaxSize as glanceFillMaxSize
import androidx.glance.layout.height as glanceHeight
import androidx.glance.layout.padding as glancePadding
import androidx.glance.layout.size as glanceSize
import androidx.glance.text.FontWeight as GlanceFontWeight
import androidx.glance.text.Text as GlanceText
import androidx.glance.text.TextStyle as GlanceTextStyle
import androidx.glance.unit.ColorProvider
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.transform.RoundedCornersTransformation
import ntu.ntth.grandsoniq.MainActivity
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.feature.player.service.PlaybackService

internal object WidgetColors {
    val accent: ColorProvider = DayNightColorProvider(
        day = Color(0xFF567310),
        night = Color(0xFFD5F47A)
    )
    val onAccent: ColorProvider = DayNightColorProvider(
        day = Color(0xFF111514),
        night = Color(0xFF111514)
    )
    val textPrimary: ColorProvider = DayNightColorProvider(
        day = Color(0xFF121714),
        night = Color(0xFFF3F5EF)
    )
    val textMuted: ColorProvider = DayNightColorProvider(
        day = Color(0xFF526056),
        night = Color(0xFFB2BBB4)
    )
    val divider: ColorProvider = DayNightColorProvider(
        day = Color(0xFFD0D8D1),
        night = Color(0xFF2E3833)
    )
}

internal object WidgetDeepLinks {
    const val DEST_PLAYER = "player"
    const val DEST_LYRICS = "lyrics"
    const val DEST_DISCOVER = "discover"
    const val DEST_RECOGNIZE = "recognize"
    const val DEST_FRIENDS = "friends"
    const val DEST_LIBRARY = "library"
    const val DEST_HOME = "home"
    const val DEST_PROFILE = "profile"
    const val DEST_MUSIC_DNA = "music_dna"
    const val DEST_AUTH = "auth"
    const val DEST_WIDGETS = "widgets"
}

internal fun openAppAction(
    context: Context,
    destination: String,
    noticeMessage: String? = null,
    uriSuffix: String = destination
): Action = actionStartActivity(
    Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        data = Uri.parse("grandsoniq://widget/$uriSuffix")
        putExtra(PlaybackService.EXTRA_WIDGET_DESTINATION, destination)
        if (destination == WidgetDeepLinks.DEST_PLAYER) {
            putExtra(PlaybackService.EXTRA_OPEN_PLAYER, true)
        }
        if (!noticeMessage.isNullOrBlank()) {
            putExtra(PlaybackService.EXTRA_WIDGET_NOTICE, noticeMessage)
        }
    }
)

internal fun openAuthAction(
    context: Context,
    uriSuffix: String = "auth"
): Action = openAppAction(
    context = context,
    destination = WidgetDeepLinks.DEST_AUTH,
    uriSuffix = uriSuffix
)

internal fun openWidgetManagerAction(
    context: Context,
    uriSuffix: String = "widgets"
): Action = openAppAction(
    context = context,
    destination = WidgetDeepLinks.DEST_WIDGETS,
    uriSuffix = uriSuffix
)

internal fun playbackServiceAction(
    context: Context,
    action: String,
    uriSuffix: String = action,
    configure: Intent.() -> Unit = {}
): Action = actionStartService(
    intent = Intent(context, PlaybackService::class.java).apply {
        this.action = action
        data = Uri.parse("grandsoniq://widget/service/$uriSuffix")
        configure()
    },
    isForegroundService = true
)

internal suspend fun loadRoundedWidgetBitmap(
    context: Context,
    url: String,
    sizePx: Int = 160
): Bitmap? = runCatching {
    val request = ImageRequest.Builder(context)
        .data(url)
        .size(sizePx)
        .transformations(RoundedCornersTransformation(24f))
        .allowHardware(false)
        .build()
    val result = context.imageLoader.execute(request) as? SuccessResult
    (result?.drawable as? BitmapDrawable)?.bitmap?.takeUnless { it.isRecycled }
}.getOrNull()

@Composable
internal fun WidgetIconButton(
    iconRes: Int,
    contentDescription: String,
    buttonSize: Dp,
    iconPadding: Dp,
    action: Action,
    bgColor: ColorProvider = DayNightColorProvider(
        day = Color(0xFFE2E9E3),
        night = Color(0xFF232A26)
    ),
    iconTint: ColorProvider? = null
) {
    GlanceBox(
        modifier = GlanceModifier
            .glanceSize(buttonSize)
            .glanceBackground(bgColor)
            .cornerRadius(buttonSize / 2)
            .clickable(action)
            .glancePadding(iconPadding),
        contentAlignment = GlanceAlignment.Center
    ) {
        GlanceImage(
            provider = ImageProvider(iconRes),
            contentDescription = contentDescription,
            contentScale = GlanceContentScale.Fit,
            colorFilter = iconTint?.let { GlanceColorFilter.tint(it) },
            modifier = GlanceModifier.glanceFillMaxSize()
        )
    }
}

@Composable
internal fun WidgetLoginButton(
    label: String,
    action: Action,
    palette: WidgetGlancePalette = WidgetCustomizationConfig().toGlancePalette()
) {
    GlanceBox(
        modifier = GlanceModifier
            .glanceBackground(palette.accentFill)
            .cornerRadius(50.dp)
            .glancePadding(horizontal = 14.dp, vertical = 7.dp)
            .clickable(action),
        contentAlignment = GlanceAlignment.Center
    ) {
        GlanceText(
            text = label,
            style = GlanceTextStyle(
                color = palette.onAccent,
                fontSize = 12.sp,
                fontWeight = GlanceFontWeight.Bold
            ),
            maxLines = 1
        )
    }
}

@Composable
internal fun WidgetSignInCard(
    title: String,
    message: String,
    loginLabel: String,
    loginAction: Action,
    palette: WidgetGlancePalette = WidgetCustomizationConfig().toGlancePalette()
) {
    GlanceColumn(
        modifier = GlanceModifier
            .glanceFillMaxSize()
            .glanceBackground(palette.surface)
            .cornerRadius(palette.cornerRadius)
            .glancePadding(12.dp)
            .clickable(loginAction),
        verticalAlignment = GlanceAlignment.Vertical.CenterVertically
    ) {
        GlanceText(
            text = title,
            style = GlanceTextStyle(
                color = palette.accent,
                fontSize = 11.sp,
                fontWeight = GlanceFontWeight.Bold
            ),
            maxLines = 1
        )
        GlanceSpacer(modifier = GlanceModifier.glanceHeight(4.dp))
        GlanceText(
            text = message,
            style = GlanceTextStyle(
                color = palette.textPrimary,
                fontSize = 12.sp
            ),
            maxLines = 2
        )
        GlanceSpacer(modifier = GlanceModifier.glanceHeight(8.dp))
        WidgetLoginButton(
            label = loginLabel,
            action = loginAction,
            palette = palette
        )
    }
}

@Composable
internal fun WidgetDisabledCard(
    title: String,
    message: String,
    actionLabel: String,
    openManagerAction: Action,
    palette: WidgetGlancePalette
) {
    GlanceColumn(
        modifier = GlanceModifier
            .glanceFillMaxSize()
            .glanceBackground(palette.surface)
            .cornerRadius(palette.cornerRadius)
            .glancePadding(12.dp)
            .clickable(openManagerAction),
        verticalAlignment = GlanceAlignment.Vertical.CenterVertically
    ) {
        GlanceText(
            text = title,
            style = GlanceTextStyle(
                color = palette.textMuted,
                fontSize = 11.sp,
                fontWeight = GlanceFontWeight.Bold
            ),
            maxLines = 1
        )
        GlanceSpacer(modifier = GlanceModifier.glanceHeight(4.dp))
        GlanceText(
            text = message,
            style = GlanceTextStyle(
                color = palette.textPrimary,
                fontSize = 12.sp
            ),
            maxLines = 2
        )
        GlanceSpacer(modifier = GlanceModifier.glanceHeight(6.dp))
        GlanceText(
            text = actionLabel,
            style = GlanceTextStyle(
                color = palette.accent,
                fontSize = 11.sp,
                fontWeight = GlanceFontWeight.Bold
            ),
            maxLines = 1
        )
    }
}
