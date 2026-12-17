package ntu.ntth.grandsoniq.integration.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.unit.ColorProvider
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import ntu.ntth.grandsoniq.R

/**
 * Danh sách 6 loại Widget Android đang có trong hệ thống GrandSoniq.
 */
enum class GrandSoniqWidgetType(
    val key: String,
    @param:StringRes val titleRes: Int,
    @param:StringRes val descriptionRes: Int,
    val receiverClass: Class<out GlanceAppWidgetReceiver>,
    val supportedStyles: List<WidgetLayoutStyle>
) {
    NOW_PLAYING(
        key = "now_playing",
        titleRes = R.string.widget_now_playing_label,
        descriptionRes = R.string.widget_description,
        receiverClass = MusicAppWidget::class.java,
        supportedStyles = listOf(
            WidgetLayoutStyle.AUTO,
            WidgetLayoutStyle.COMPACT,
            WidgetLayoutStyle.MEDIUM,
            WidgetLayoutStyle.LARGE
        )
    ),
    QUICK_ACCESS(
        key = "quick_access",
        titleRes = R.string.widget_quick_label,
        descriptionRes = R.string.widget_quick_description,
        receiverClass = QuickAccessAppWidget::class.java,
        supportedStyles = listOf(
            WidgetLayoutStyle.AUTO,
            WidgetLayoutStyle.COMPACT,
            WidgetLayoutStyle.LARGE
        )
    ),
    LYRICS(
        key = "lyrics",
        titleRes = R.string.widget_lyrics_label,
        descriptionRes = R.string.widget_lyrics_description,
        receiverClass = LyricsAppWidget::class.java,
        supportedStyles = listOf(WidgetLayoutStyle.AUTO)
    ),
    RECOGNIZE(
        key = "recognize",
        titleRes = R.string.widget_recognize_label,
        descriptionRes = R.string.widget_recognize_description,
        receiverClass = RecognizeAppWidget::class.java,
        supportedStyles = listOf(
            WidgetLayoutStyle.AUTO,
            WidgetLayoutStyle.COMPACT,
            WidgetLayoutStyle.MEDIUM
        )
    ),
    MUSIC_DNA(
        key = "music_dna",
        titleRes = R.string.widget_dna_label,
        descriptionRes = R.string.widget_dna_description,
        receiverClass = MusicDnaAppWidget::class.java,
        supportedStyles = listOf(
            WidgetLayoutStyle.AUTO,
            WidgetLayoutStyle.COMPACT,
            WidgetLayoutStyle.MEDIUM
        )
    ),
    FRIENDS_LISTENING(
        key = "friends_listening",
        titleRes = R.string.widget_friends_label,
        descriptionRes = R.string.widget_friends_description,
        receiverClass = FriendsListeningAppWidget::class.java,
        supportedStyles = listOf(WidgetLayoutStyle.AUTO)
    );

    companion object {
        fun fromKey(raw: String?): GrandSoniqWidgetType? =
            entries.firstOrNull { it.key == raw?.trim()?.lowercase() }
    }

    fun receiverClassFor(style: WidgetLayoutStyle): Class<out GlanceAppWidgetReceiver> = when (this) {
        NOW_PLAYING -> when (style) {
            WidgetLayoutStyle.COMPACT -> MusicCompactAppWidget::class.java
            WidgetLayoutStyle.LARGE -> MusicLargeAppWidget::class.java
            WidgetLayoutStyle.MEDIUM, WidgetLayoutStyle.AUTO -> MusicAppWidget::class.java
        }
        QUICK_ACCESS -> when (style) {
            WidgetLayoutStyle.LARGE -> QuickAccessLargeAppWidget::class.java
            WidgetLayoutStyle.COMPACT, WidgetLayoutStyle.MEDIUM, WidgetLayoutStyle.AUTO -> QuickAccessAppWidget::class.java
        }
        RECOGNIZE -> when (style) {
            WidgetLayoutStyle.COMPACT -> RecognizeCompactAppWidget::class.java
            WidgetLayoutStyle.MEDIUM, WidgetLayoutStyle.LARGE, WidgetLayoutStyle.AUTO -> RecognizeAppWidget::class.java
        }
        MUSIC_DNA -> when (style) {
            WidgetLayoutStyle.COMPACT -> MusicDnaCompactAppWidget::class.java
            WidgetLayoutStyle.MEDIUM, WidgetLayoutStyle.LARGE, WidgetLayoutStyle.AUTO -> MusicDnaAppWidget::class.java
        }
        LYRICS -> LyricsAppWidget::class.java
        FRIENDS_LISTENING -> FriendsListeningAppWidget::class.java
    }

    fun allReceiverClasses(): List<Class<out GlanceAppWidgetReceiver>> = when (this) {
        NOW_PLAYING -> listOf(
            MusicAppWidget::class.java,
            MusicCompactAppWidget::class.java,
            MusicLargeAppWidget::class.java
        )
        QUICK_ACCESS -> listOf(
            QuickAccessAppWidget::class.java,
            QuickAccessLargeAppWidget::class.java
        )
        RECOGNIZE -> listOf(
            RecognizeAppWidget::class.java,
            RecognizeCompactAppWidget::class.java
        )
        MUSIC_DNA -> listOf(
            MusicDnaAppWidget::class.java,
            MusicDnaCompactAppWidget::class.java
        )
        LYRICS -> listOf(LyricsAppWidget::class.java)
        FRIENDS_LISTENING -> listOf(FriendsListeningAppWidget::class.java)
    }
}

enum class WidgetLayoutStyle(val key: String) {
    AUTO("auto"),
    COMPACT("compact"),
    MEDIUM("medium"),
    LARGE("large");

    companion object {
        fun fromKey(raw: String?): WidgetLayoutStyle =
            entries.firstOrNull { it.key == raw?.trim()?.lowercase() } ?: AUTO
    }
}

enum class WidgetThemeMode(val key: String) {
    SYSTEM("system"),
    DARK("dark"),
    LIGHT("light"),
    AMOLED("amoled");

    companion object {
        fun fromKey(raw: String?): WidgetThemeMode =
            entries.firstOrNull { it.key == raw?.trim()?.lowercase() } ?: SYSTEM
    }
}

enum class WidgetAccentColor(
    val key: String,
    val darkAccent: Color,
    val lightAccent: Color,
    val fillColor: Color,
    val onAccentColor: Color = Color(0xFF111514)
) {
    LIME(
        key = "lime",
        darkAccent = Color(0xFFD5F47A),
        lightAccent = Color(0xFF567310),
        fillColor = Color(0xFFDFFF73)
    ),
    EMERALD(
        key = "emerald",
        darkAccent = Color(0xFF4ADE80),
        lightAccent = Color(0xFF047857),
        fillColor = Color(0xFF4ADE80)
    ),
    CYAN(
        key = "cyan",
        darkAccent = Color(0xFF38BDF8),
        lightAccent = Color(0xFF0369A1),
        fillColor = Color(0xFF38BDF8)
    ),
    AMBER(
        key = "amber",
        darkAccent = Color(0xFFFBBF24),
        lightAccent = Color(0xFFB45309),
        fillColor = Color(0xFFFBBF24)
    ),
    ROSE(
        key = "rose",
        darkAccent = Color(0xFFFB7185),
        lightAccent = Color(0xFFBE123C),
        fillColor = Color(0xFFFB7185)
    ),
    VIOLET(
        key = "violet",
        darkAccent = Color(0xFFA78BFA),
        lightAccent = Color(0xFF6D28D9),
        fillColor = Color(0xFFA78BFA)
    );

    companion object {
        fun fromKey(raw: String?): WidgetAccentColor =
            entries.firstOrNull { it.key == raw?.trim()?.lowercase() } ?: LIME
    }
}

enum class WidgetCornerStyle(val key: String, val radiusDp: Int) {
    SOFT("soft", 24),
    MEDIUM("medium", 18),
    SHARP("sharp", 10);

    companion object {
        fun fromKey(raw: String?): WidgetCornerStyle =
            entries.firstOrNull { it.key == raw?.trim()?.lowercase() } ?: MEDIUM
    }
}

enum class WidgetBlurMode(val key: String) {
    NONE("none"),
    SOFT("soft"),
    STRONG("strong");

    companion object {
        fun fromKey(raw: String?): WidgetBlurMode =
            entries.firstOrNull { it.key == raw?.trim()?.lowercase() } ?: NONE
    }
}

/**
 * Cấu hình tùy chỉnh hiển thị & giao diện cho toàn bộ Widget Android của GrandSoniq.
 */
data class WidgetCustomizationConfig(
    val enabledWidgets: Set<GrandSoniqWidgetType> = GrandSoniqWidgetType.entries.toSet(),
    val layoutStyles: Map<GrandSoniqWidgetType, WidgetLayoutStyle> = emptyMap(),
    val themeMode: WidgetThemeMode = WidgetThemeMode.SYSTEM,
    val accentColor: WidgetAccentColor = WidgetAccentColor.LIME,
    val cornerStyle: WidgetCornerStyle = WidgetCornerStyle.MEDIUM,
    val blurMode: WidgetBlurMode = WidgetBlurMode.NONE,
    val surfaceAlphaPercent: Int = DEFAULT_ALPHA_PERCENT,
    val showArtwork: Boolean = true,
    val showStatusLabel: Boolean = true,
    val showFavoriteButton: Boolean = true,
    val showUpcomingQueue: Boolean = true,
    val showLyricsSongHeader: Boolean = true,
    val showNextLyricLine: Boolean = true,
    val showQuickAccessSongCounts: Boolean = true,
    val showDnaShareButton: Boolean = true,
    val showLastRecognizedSong: Boolean = true
) {
    val normalizedAlphaPercent: Int
        get() = surfaceAlphaPercent.coerceIn(MIN_ALPHA_PERCENT, MAX_ALPHA_PERCENT)

    fun isWidgetEnabled(type: GrandSoniqWidgetType): Boolean = type in enabledWidgets

    fun styleFor(type: GrandSoniqWidgetType): WidgetLayoutStyle {
        val candidate = layoutStyles[type] ?: WidgetLayoutStyle.AUTO
        return if (candidate in type.supportedStyles) candidate else WidgetLayoutStyle.AUTO
    }

    fun toJsonString(): String = JsonObject().apply {
        add(
            "enabledWidgets",
            JsonArray().apply {
                enabledWidgets.forEach { add(it.key) }
            }
        )
        add(
            "layoutStyles",
            JsonObject().apply {
                layoutStyles.forEach { (type, style) ->
                    addProperty(type.key, style.key)
                }
            }
        )
        addProperty("themeMode", themeMode.key)
        addProperty("accentColor", accentColor.key)
        addProperty("cornerStyle", cornerStyle.key)
        addProperty("blurMode", blurMode.key)
        addProperty("surfaceAlphaPercent", normalizedAlphaPercent)
        addProperty("showArtwork", showArtwork)
        addProperty("showStatusLabel", showStatusLabel)
        addProperty("showFavoriteButton", showFavoriteButton)
        addProperty("showUpcomingQueue", showUpcomingQueue)
        addProperty("showLyricsSongHeader", showLyricsSongHeader)
        addProperty("showNextLyricLine", showNextLyricLine)
        addProperty("showQuickAccessSongCounts", showQuickAccessSongCounts)
        addProperty("showDnaShareButton", showDnaShareButton)
        addProperty("showLastRecognizedSong", showLastRecognizedSong)
    }.toString()

    companion object {
        const val MIN_ALPHA_PERCENT = 0
        const val MAX_ALPHA_PERCENT = 100
        const val DEFAULT_ALPHA_PERCENT = 100

        fun fromJsonString(raw: String?): WidgetCustomizationConfig {
            if (raw.isNullOrBlank()) return WidgetCustomizationConfig()
            return runCatching {
                val obj = JsonParser.parseString(raw).asJsonObject
                val enabled = if (obj.has("enabledWidgets") && obj.get("enabledWidgets").isJsonArray) {
                    val arr = obj.getAsJsonArray("enabledWidgets")
                    buildSet {
                        arr.forEach { element ->
                            runCatching { element.asString }.getOrNull()
                                ?.let(GrandSoniqWidgetType::fromKey)
                                ?.let(::add)
                        }
                    }
                } else {
                    GrandSoniqWidgetType.entries.toSet()
                }

                val stylesObj = obj.get("layoutStyles")?.takeIf { it.isJsonObject }?.asJsonObject
                val styles = buildMap {
                    if (stylesObj != null) {
                        for (type in GrandSoniqWidgetType.entries) {
                            val styleEl = stylesObj.get(type.key)
                            if (styleEl != null && styleEl.isJsonPrimitive) {
                                val parsed = WidgetLayoutStyle.fromKey(styleEl.asString)
                                if (parsed in type.supportedStyles && parsed != WidgetLayoutStyle.AUTO) {
                                    put(type, parsed)
                                }
                            }
                        }
                    }
                }

                WidgetCustomizationConfig(
                    enabledWidgets = enabled,
                    layoutStyles = styles,
                    themeMode = WidgetThemeMode.fromKey(obj.optStringOrNull("themeMode")),
                    accentColor = WidgetAccentColor.fromKey(obj.optStringOrNull("accentColor")),
                    cornerStyle = WidgetCornerStyle.fromKey(obj.optStringOrNull("cornerStyle")),
                    blurMode = WidgetBlurMode.fromKey(obj.optStringOrNull("blurMode")),
                    surfaceAlphaPercent = (obj.optIntOrNull("surfaceAlphaPercent") ?: DEFAULT_ALPHA_PERCENT)
                        .coerceIn(MIN_ALPHA_PERCENT, MAX_ALPHA_PERCENT),
                    showArtwork = obj.optBooleanOrDefault("showArtwork", true),
                    showStatusLabel = obj.optBooleanOrDefault("showStatusLabel", true),
                    showFavoriteButton = obj.optBooleanOrDefault("showFavoriteButton", true),
                    showUpcomingQueue = obj.optBooleanOrDefault("showUpcomingQueue", true),
                    showLyricsSongHeader = obj.optBooleanOrDefault("showLyricsSongHeader", true),
                    showNextLyricLine = obj.optBooleanOrDefault("showNextLyricLine", true),
                    showQuickAccessSongCounts = obj.optBooleanOrDefault("showQuickAccessSongCounts", true),
                    showDnaShareButton = obj.optBooleanOrDefault("showDnaShareButton", true),
                    showLastRecognizedSong = obj.optBooleanOrDefault("showLastRecognizedSong", true)
                )
            }.getOrDefault(WidgetCustomizationConfig())
        }

        private fun JsonObject.optStringOrNull(key: String): String? =
            get(key)?.takeIf { it.isJsonPrimitive }?.asString

        private fun JsonObject.optIntOrNull(key: String): Int? =
            runCatching { get(key)?.takeIf { it.isJsonPrimitive }?.asInt }.getOrNull()

        private fun JsonObject.optBooleanOrDefault(key: String, default: Boolean): Boolean =
            runCatching { get(key)?.takeIf { it.isJsonPrimitive }?.asBoolean }.getOrNull() ?: default
    }
}

/**
 * Bảng màu đã giải quyết cho Glance Widget (hỗ trợ Day/Night hoặc ép theo chủ đề đã chọn).
 */
internal data class WidgetGlancePalette(
    val surface: ColorProvider,
    val tile: ColorProvider,
    val control: ColorProvider,
    val accent: ColorProvider,
    val accentFill: ColorProvider,
    val onAccent: ColorProvider,
    val textPrimary: ColorProvider,
    val textMuted: ColorProvider,
    val divider: ColorProvider,
    val cornerRadius: Dp
)

/**
 * Bảng màu Compose để dựng bản xem trước trực tiếp ngay trong ứng dụng.
 */
data class WidgetPreviewPalette(
    val surface: Color,
    val surfaceStroke: Color,
    val tile: Color,
    val control: Color,
    val accent: Color,
    val accentFill: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val divider: Color,
    val cornerRadius: Dp
)

private data class RawThemeTones(
    val daySurface: Color,
    val nightSurface: Color,
    val dayStroke: Color,
    val nightStroke: Color,
    val dayTile: Color,
    val nightTile: Color,
    val dayControl: Color,
    val nightControl: Color,
    val dayTextPrimary: Color,
    val nightTextPrimary: Color,
    val dayTextMuted: Color,
    val nightTextMuted: Color,
    val dayDivider: Color,
    val nightDivider: Color,
    val dayAccent: Color,
    val nightAccent: Color,
    val accentFill: Color,
    val onAccent: Color
)

private fun WidgetCustomizationConfig.toRawThemeTones(): RawThemeTones {
    val baseAlpha = normalizedAlphaPercent / 100f
    val surfaceAlpha = when (blurMode) {
        WidgetBlurMode.NONE -> baseAlpha
        WidgetBlurMode.SOFT -> (baseAlpha * 0.72f).coerceIn(0f, 0.78f)
        WidgetBlurMode.STRONG -> (baseAlpha * 0.48f).coerceIn(0f, 0.56f)
    }
    val tileAlpha = when (blurMode) {
        WidgetBlurMode.NONE -> if (baseAlpha < 0.35f) 0.48f else 1f
        WidgetBlurMode.SOFT -> 0.56f
        WidgetBlurMode.STRONG -> 0.38f
    }
    val controlAlpha = when (blurMode) {
        WidgetBlurMode.NONE -> if (baseAlpha < 0.35f) 0.56f else 1f
        WidgetBlurMode.SOFT -> 0.64f
        WidgetBlurMode.STRONG -> 0.46f
    }
    val strokeAlpha = when (blurMode) {
        WidgetBlurMode.NONE -> if (baseAlpha < 0.25f) 0.35f else 1f
        WidgetBlurMode.SOFT -> 0.45f
        WidgetBlurMode.STRONG -> 0.55f
    }
    val accent = accentColor
    return when (themeMode) {
        WidgetThemeMode.SYSTEM -> RawThemeTones(
            daySurface = Color(0xFFF5F7F4).copy(alpha = surfaceAlpha),
            nightSurface = Color(0xFF1B211E).copy(alpha = surfaceAlpha),
            dayStroke = Color(0xFFD5DDD6).copy(alpha = strokeAlpha),
            nightStroke = Color(0xFF2A322E).copy(alpha = strokeAlpha),
            dayTile = Color(0xFFE7EDE8).copy(alpha = tileAlpha),
            nightTile = Color(0xFF232A26).copy(alpha = tileAlpha),
            dayControl = Color(0xFFE2E9E3).copy(alpha = controlAlpha),
            nightControl = Color(0xFF232A26).copy(alpha = controlAlpha),
            dayTextPrimary = Color(0xFF121714),
            nightTextPrimary = Color(0xFFF3F5EF),
            dayTextMuted = Color(0xFF526056),
            nightTextMuted = Color(0xFFB2BBB4),
            dayDivider = Color(0xFFD0D8D1),
            nightDivider = Color(0xFF2E3833),
            dayAccent = accent.lightAccent,
            nightAccent = accent.darkAccent,
            accentFill = accent.fillColor,
            onAccent = accent.onAccentColor
        )

        WidgetThemeMode.DARK -> {
            val s = Color(0xFF1B211E).copy(alpha = surfaceAlpha)
            val stroke = Color(0xFF2A322E).copy(alpha = strokeAlpha)
            val tile = Color(0xFF232A26).copy(alpha = tileAlpha)
            val ctrl = Color(0xFF232A26).copy(alpha = controlAlpha)
            val text = Color(0xFFF3F5EF)
            val muted = Color(0xFFB2BBB4)
            val div = Color(0xFF2E3833)
            RawThemeTones(
                daySurface = s, nightSurface = s,
                dayStroke = stroke, nightStroke = stroke,
                dayTile = tile, nightTile = tile,
                dayControl = ctrl, nightControl = ctrl,
                dayTextPrimary = text, nightTextPrimary = text,
                dayTextMuted = muted, nightTextMuted = muted,
                dayDivider = div, nightDivider = div,
                dayAccent = accent.darkAccent, nightAccent = accent.darkAccent,
                accentFill = accent.fillColor, onAccent = accent.onAccentColor
            )
        }

        WidgetThemeMode.LIGHT -> {
            val s = Color(0xFFF5F7F4).copy(alpha = surfaceAlpha)
            val stroke = Color(0xFFD5DDD6).copy(alpha = strokeAlpha)
            val tile = Color(0xFFE7EDE8).copy(alpha = tileAlpha)
            val ctrl = Color(0xFFE2E9E3).copy(alpha = controlAlpha)
            val text = Color(0xFF121714)
            val muted = Color(0xFF526056)
            val div = Color(0xFFD0D8D1)
            RawThemeTones(
                daySurface = s, nightSurface = s,
                dayStroke = stroke, nightStroke = stroke,
                dayTile = tile, nightTile = tile,
                dayControl = ctrl, nightControl = ctrl,
                dayTextPrimary = text, nightTextPrimary = text,
                dayTextMuted = muted, nightTextMuted = muted,
                dayDivider = div, nightDivider = div,
                dayAccent = accent.lightAccent, nightAccent = accent.lightAccent,
                accentFill = accent.fillColor, onAccent = accent.onAccentColor
            )
        }

        WidgetThemeMode.AMOLED -> {
            val s = Color(0xFF080A09).copy(alpha = surfaceAlpha)
            val stroke = Color(0xFF1F2622).copy(alpha = strokeAlpha)
            val tile = Color(0xFF151A17).copy(alpha = tileAlpha)
            val ctrl = Color(0xFF151A17).copy(alpha = controlAlpha)
            val text = Color(0xFFF6F8F4)
            val muted = Color(0xFF9EA8A1)
            val div = Color(0xFF222925)
            RawThemeTones(
                daySurface = s, nightSurface = s,
                dayStroke = stroke, nightStroke = stroke,
                dayTile = tile, nightTile = tile,
                dayControl = ctrl, nightControl = ctrl,
                dayTextPrimary = text, nightTextPrimary = text,
                dayTextMuted = muted, nightTextMuted = muted,
                dayDivider = div, nightDivider = div,
                dayAccent = accent.darkAccent, nightAccent = accent.darkAccent,
                accentFill = accent.fillColor, onAccent = accent.onAccentColor
            )
        }
    }
}

internal fun WidgetCustomizationConfig.toGlancePalette(): WidgetGlancePalette {
    val tones = toRawThemeTones()
    return WidgetGlancePalette(
        surface = DayNightColorProvider(day = tones.daySurface, night = tones.nightSurface),
        tile = DayNightColorProvider(day = tones.dayTile, night = tones.nightTile),
        control = DayNightColorProvider(day = tones.dayControl, night = tones.nightControl),
        accent = DayNightColorProvider(day = tones.dayAccent, night = tones.nightAccent),
        accentFill = DayNightColorProvider(day = tones.accentFill, night = tones.accentFill),
        onAccent = DayNightColorProvider(day = tones.onAccent, night = tones.onAccent),
        textPrimary = DayNightColorProvider(day = tones.dayTextPrimary, night = tones.nightTextPrimary),
        textMuted = DayNightColorProvider(day = tones.dayTextMuted, night = tones.nightTextMuted),
        divider = DayNightColorProvider(day = tones.dayDivider, night = tones.nightDivider),
        cornerRadius = cornerStyle.radiusDp.dp
    )
}

fun WidgetCustomizationConfig.toPreviewPalette(isSystemDark: Boolean = true): WidgetPreviewPalette {
    val tones = toRawThemeTones()
    val useNight = when (themeMode) {
        WidgetThemeMode.SYSTEM -> isSystemDark
        WidgetThemeMode.DARK, WidgetThemeMode.AMOLED -> true
        WidgetThemeMode.LIGHT -> false
    }
    return WidgetPreviewPalette(
        surface = if (useNight) tones.nightSurface else tones.daySurface,
        surfaceStroke = if (useNight) tones.nightStroke else tones.dayStroke,
        tile = if (useNight) tones.nightTile else tones.dayTile,
        control = if (useNight) tones.nightControl else tones.dayControl,
        accent = if (useNight) tones.nightAccent else tones.dayAccent,
        accentFill = tones.accentFill,
        onAccent = tones.onAccent,
        textPrimary = if (useNight) tones.nightTextPrimary else tones.dayTextPrimary,
        textMuted = if (useNight) tones.nightTextMuted else tones.dayTextMuted,
        divider = if (useNight) tones.nightDivider else tones.dayDivider,
        cornerRadius = cornerStyle.radiusDp.dp
    )
}

internal fun Context.activeWidgetCount(type: GrandSoniqWidgetType): Int = runCatching {
    val manager = AppWidgetManager.getInstance(this) ?: return 0
    type.allReceiverClasses().sumOf { cls ->
        manager.getAppWidgetIds(ComponentName(this, cls)).size
    }
}.getOrDefault(0)

internal fun Context.isPinWidgetSupported(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    val manager = AppWidgetManager.getInstance(this) ?: return false
    return runCatching { manager.isRequestPinAppWidgetSupported }.getOrDefault(false)
}

internal fun Context.requestPinWidget(
    type: GrandSoniqWidgetType,
    style: WidgetLayoutStyle = WidgetLayoutStyle.AUTO
): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    val manager = AppWidgetManager.getInstance(this) ?: return false
    if (!runCatching { manager.isRequestPinAppWidgetSupported }.getOrDefault(false)) return false

    val sizeOptions = widgetSizeBundleForStyle(type, style)
    val callbackIntent = Intent(this, WidgetPinCallbackReceiver::class.java).apply {
        putExtra(WidgetPinCallbackReceiver.EXTRA_WIDGET_TYPE_KEY, type.key)
        putExtra(WidgetPinCallbackReceiver.EXTRA_WIDGET_STYLE_KEY, style.key)
    }
    val flags = PendingIntent.FLAG_UPDATE_CURRENT or
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
    val callbackPendingIntent = PendingIntent.getBroadcast(
        this,
        type.ordinal * 10 + style.ordinal,
        callbackIntent,
        flags
    )

    return runCatching {
        manager.requestPinAppWidget(
            ComponentName(this, type.receiverClassFor(style)),
            sizeOptions,
            callbackPendingIntent
        )
    }.getOrDefault(false)
}

internal fun widgetSizeBundleForStyle(
    type: GrandSoniqWidgetType,
    style: WidgetLayoutStyle
): Bundle {
    val (minW, minH) = when (type) {
        GrandSoniqWidgetType.NOW_PLAYING -> when (style) {
            WidgetLayoutStyle.COMPACT -> 120 to 110
            WidgetLayoutStyle.MEDIUM, WidgetLayoutStyle.AUTO -> 240 to 110
            WidgetLayoutStyle.LARGE -> 240 to 220
        }
        GrandSoniqWidgetType.QUICK_ACCESS -> when (style) {
            WidgetLayoutStyle.LARGE -> 240 to 220
            WidgetLayoutStyle.COMPACT, WidgetLayoutStyle.MEDIUM, WidgetLayoutStyle.AUTO -> 240 to 110
        }
        GrandSoniqWidgetType.RECOGNIZE -> when (style) {
            WidgetLayoutStyle.COMPACT -> 56 to 56
            WidgetLayoutStyle.MEDIUM, WidgetLayoutStyle.LARGE, WidgetLayoutStyle.AUTO -> 120 to 56
        }
        GrandSoniqWidgetType.MUSIC_DNA -> when (style) {
            WidgetLayoutStyle.COMPACT -> 120 to 110
            WidgetLayoutStyle.MEDIUM, WidgetLayoutStyle.LARGE, WidgetLayoutStyle.AUTO -> 240 to 110
        }
        GrandSoniqWidgetType.LYRICS,
        GrandSoniqWidgetType.FRIENDS_LISTENING -> 240 to 110
    }
    return Bundle().apply {
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, minW)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, minW)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, minH)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, minH)
    }
}

class WidgetPinCallbackReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val type = GrandSoniqWidgetType.fromKey(intent?.getStringExtra(EXTRA_WIDGET_TYPE_KEY))
        val style = WidgetLayoutStyle.fromKey(intent?.getStringExtra(EXTRA_WIDGET_STYLE_KEY))
        val appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (type != null && appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            runCatching {
                AppWidgetManager.getInstance(context)
                    ?.updateAppWidgetOptions(appWidgetId, widgetSizeBundleForStyle(type, style))
            }
        }
        when (type) {
            GrandSoniqWidgetType.NOW_PLAYING -> MusicAppWidget.updateAllWidgets(context)
            GrandSoniqWidgetType.QUICK_ACCESS -> QuickAccessAppWidget.updateAllWidgets(context)
            GrandSoniqWidgetType.LYRICS -> LyricsAppWidget.updateAllWidgets(context)
            GrandSoniqWidgetType.RECOGNIZE -> RecognizeAppWidget.updateAllWidgets(context)
            GrandSoniqWidgetType.MUSIC_DNA -> MusicDnaAppWidget.updateAllWidgets(context)
            GrandSoniqWidgetType.FRIENDS_LISTENING -> FriendsListeningAppWidget.updateAllWidgets(context)
            null -> {
                MusicAppWidget.updateAllWidgets(context)
                QuickAccessAppWidget.updateAllWidgets(context)
                LyricsAppWidget.updateAllWidgets(context)
                RecognizeAppWidget.updateAllWidgets(context)
                MusicDnaAppWidget.updateAllWidgets(context)
                FriendsListeningAppWidget.updateAllWidgets(context)
            }
        }
        WidgetPlaybackCache.notifyWidgetsPinned()
    }

    companion object {
        const val EXTRA_WIDGET_TYPE_KEY = "extra_widget_type_key"
        const val EXTRA_WIDGET_STYLE_KEY = "extra_widget_style_key"
    }
}
