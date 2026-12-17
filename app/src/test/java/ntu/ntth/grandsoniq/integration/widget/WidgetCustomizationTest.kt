package ntu.ntth.grandsoniq.integration.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetCustomizationTest {

    @Test
    fun `json round trip preserves enabled widgets styles colors and content toggles`() {
        val original = WidgetCustomizationConfig(
            enabledWidgets = setOf(
                GrandSoniqWidgetType.NOW_PLAYING,
                GrandSoniqWidgetType.LYRICS,
                GrandSoniqWidgetType.MUSIC_DNA
            ),
            layoutStyles = mapOf(
                GrandSoniqWidgetType.NOW_PLAYING to WidgetLayoutStyle.MEDIUM,
                GrandSoniqWidgetType.MUSIC_DNA to WidgetLayoutStyle.COMPACT
            ),
            themeMode = WidgetThemeMode.AMOLED,
            accentColor = WidgetAccentColor.CYAN,
            cornerStyle = WidgetCornerStyle.SOFT,
            blurMode = WidgetBlurMode.STRONG,
            surfaceAlphaPercent = 45,
            showArtwork = false,
            showStatusLabel = true,
            showFavoriteButton = false,
            showUpcomingQueue = false,
            showLyricsSongHeader = false,
            showNextLyricLine = true,
            showQuickAccessSongCounts = false,
            showDnaShareButton = false,
            showLastRecognizedSong = false
        )

        val restored = WidgetCustomizationConfig.fromJsonString(original.toJsonString())

        assertEquals(original, restored)
        assertTrue(restored.isWidgetEnabled(GrandSoniqWidgetType.NOW_PLAYING))
        assertFalse(restored.isWidgetEnabled(GrandSoniqWidgetType.QUICK_ACCESS))
        assertEquals(WidgetLayoutStyle.MEDIUM, restored.styleFor(GrandSoniqWidgetType.NOW_PLAYING))
        assertEquals(WidgetLayoutStyle.COMPACT, restored.styleFor(GrandSoniqWidgetType.MUSIC_DNA))
    }

    @Test
    fun `invalid json falls back to default config and unsupported styles fall back to auto`() {
        val fallback = WidgetCustomizationConfig.fromJsonString("{not-valid-json")
        assertEquals(WidgetCustomizationConfig(), fallback)

        val custom = WidgetCustomizationConfig(
            layoutStyles = mapOf(
                GrandSoniqWidgetType.LYRICS to WidgetLayoutStyle.LARGE,
                GrandSoniqWidgetType.RECOGNIZE to WidgetLayoutStyle.LARGE
            ),
            surfaceAlphaPercent = -10
        )
        assertEquals(WidgetLayoutStyle.AUTO, custom.styleFor(GrandSoniqWidgetType.LYRICS))
        assertEquals(WidgetLayoutStyle.AUTO, custom.styleFor(GrandSoniqWidgetType.RECOGNIZE))
        assertEquals(WidgetCustomizationConfig.MIN_ALPHA_PERCENT, custom.normalizedAlphaPercent)
    }

    @Test
    fun `preview palette applies selected theme accent corner blur and opacity`() {
        val config = WidgetCustomizationConfig(
            themeMode = WidgetThemeMode.LIGHT,
            accentColor = WidgetAccentColor.EMERALD,
            cornerStyle = WidgetCornerStyle.SHARP,
            blurMode = WidgetBlurMode.SOFT,
            surfaceAlphaPercent = 80
        )

        val palette = config.toPreviewPalette(isSystemDark = true)

        assertEquals(WidgetAccentColor.EMERALD.lightAccent, palette.accent)
        assertEquals(WidgetAccentColor.EMERALD.fillColor, palette.accentFill)
        assertEquals(10, palette.cornerRadius.value.toInt())
        assertEquals(0.80f * 0.72f, palette.surface.alpha, 0.02f)
        assertEquals(0.56f, palette.tile.alpha, 0.02f)
    }

    @Test
    fun `zero opacity produces fully transparent surface while preserving readable tiles`() {
        val config = WidgetCustomizationConfig(
            themeMode = WidgetThemeMode.DARK,
            blurMode = WidgetBlurMode.NONE,
            surfaceAlphaPercent = 0
        )

        val palette = config.toPreviewPalette(isSystemDark = true)

        assertEquals(0f, palette.surface.alpha, 0.001f)
        assertTrue(palette.tile.alpha > 0f)
    }

    @Test
    fun `receiverClassFor maps each widget layout style to dedicated size provider`() {
        assertEquals(
            MusicCompactAppWidget::class.java,
            GrandSoniqWidgetType.NOW_PLAYING.receiverClassFor(WidgetLayoutStyle.COMPACT)
        )
        assertEquals(
            MusicAppWidget::class.java,
            GrandSoniqWidgetType.NOW_PLAYING.receiverClassFor(WidgetLayoutStyle.MEDIUM)
        )
        assertEquals(
            MusicLargeAppWidget::class.java,
            GrandSoniqWidgetType.NOW_PLAYING.receiverClassFor(WidgetLayoutStyle.LARGE)
        )
        assertEquals(
            QuickAccessLargeAppWidget::class.java,
            GrandSoniqWidgetType.QUICK_ACCESS.receiverClassFor(WidgetLayoutStyle.LARGE)
        )
        assertEquals(
            RecognizeCompactAppWidget::class.java,
            GrandSoniqWidgetType.RECOGNIZE.receiverClassFor(WidgetLayoutStyle.COMPACT)
        )
        assertEquals(
            MusicDnaCompactAppWidget::class.java,
            GrandSoniqWidgetType.MUSIC_DNA.receiverClassFor(WidgetLayoutStyle.COMPACT)
        )
    }
}
