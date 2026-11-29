package ntu.ntth.grandsoniq.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = GrandSoniqAccent,
    onPrimary = GrandSoniqOnAccent,
    secondary = GrandSoniqElevated,
    onSecondary = GrandSoniqTextPrimary,
    tertiary = GrandSoniqArtworkBg,
    background = GrandSoniqBackground,
    onBackground = GrandSoniqTextPrimary,
    surface = GrandSoniqPanel,
    onSurface = GrandSoniqTextPrimary,
    surfaceVariant = GrandSoniqElevated,
    onSurfaceVariant = GrandSoniqTextMuted,
    outline = GrandSoniqDivider,
    error = GrandSoniqError
)

private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40
)

@Composable
fun GrandSoniqTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
