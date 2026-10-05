package com.umang.chatapp.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/*
 * ============================================================================
 *  THEME — binds the palette to M3's colour roles and exposes both schemes.
 *
 *  Sky Blue is `primary`; White is `secondary`. Every M3 role is assigned
 *  explicitly (including the surfaceContainer* family) so no baseline Material
 *  purple can leak through a component default we never set by hand.
 * ============================================================================
 */

private val LightColorScheme = lightColorScheme(
    primary = SkyBlue500,
    onPrimary = White,
    primaryContainer = SkyBlue100,
    onPrimaryContainer = SkyBlue900,
    inversePrimary = SkyBlue200,

    secondary = White,
    onSecondary = SkyBlue700,
    secondaryContainer = Neutral100,
    onSecondaryContainer = Neutral800,

    tertiary = Teal500,
    onTertiary = White,
    tertiaryContainer = Teal200,
    onTertiaryContainer = Teal900,

    background = Neutral50,
    onBackground = Neutral900,

    surface = White,
    onSurface = Neutral900,
    surfaceVariant = Neutral100,
    onSurfaceVariant = Neutral500,
    surfaceTint = SkyBlue500,
    inverseSurface = Neutral900,
    inverseOnSurface = Neutral50,

    surfaceBright = White,
    surfaceDim = Neutral200,
    surfaceContainerLowest = White,
    surfaceContainerLow = Neutral50,
    surfaceContainer = Neutral100,
    surfaceContainerHigh = White,
    surfaceContainerHighest = Neutral100,

    error = Red500,
    onError = White,
    errorContainer = Red100,
    onErrorContainer = Red900,

    outline = Neutral300,
    outlineVariant = Neutral200,
    scrim = Black
)

private val DarkColorScheme = darkColorScheme(
    primary = SkyBlue400,
    onPrimary = SkyBlue900,
    primaryContainer = SkyBlue800,
    onPrimaryContainer = SkyBlue100,
    inversePrimary = SkyBlue600,

    secondary = White,
    onSecondary = SkyBlue800,
    secondaryContainer = Neutral700,
    onSecondaryContainer = Neutral100,

    tertiary = Teal400,
    onTertiary = Teal900,
    tertiaryContainer = Teal900,
    onTertiaryContainer = Teal200,

    background = Neutral900,
    onBackground = Neutral50,

    surface = Neutral800,
    onSurface = Neutral50,
    surfaceVariant = Neutral700,
    onSurfaceVariant = Neutral400,
    surfaceTint = SkyBlue400,
    inverseSurface = Neutral50,
    inverseOnSurface = Neutral900,

    surfaceBright = Neutral700,
    surfaceDim = Neutral900,
    surfaceContainerLowest = Black,
    surfaceContainerLow = Neutral900,
    surfaceContainer = Neutral800,
    surfaceContainerHigh = Neutral700,
    surfaceContainerHighest = Neutral600,

    error = Red400,
    onError = Red900,
    errorContainer = Red900,
    onErrorContainer = Red100,

    outline = Neutral600,
    outlineVariant = Neutral700,
    scrim = Black
)

/**
 * Accessor for the app-specific colour roles that M3's `ColorScheme` has no
 * slot for — read them as `VidChatTheme.colors.bubbleOutgoing`, mirroring how
 * `MaterialTheme.colorScheme` reads.
 */
object VidChatTheme {
    val colors: VidChatColors
        @Composable @ReadOnlyComposable
        get() = LocalVidChatColors.current
}

@Composable
fun ChatAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // Deliberately no Material You / dynamic colour: the whole point of this
    // theme is that VidChat is Sky Blue on every device. Dynamic colour would
    // let the wallpaper repaint the brand.
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkVidChatColors else LightVidChatColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            // Matches the top app bar so the bar and the status strip read as one surface.
            window.statusBarColor = extendedColors.topBarContainer.toArgb()
            window.navigationBarColor = extendedColors.navBarContainer.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                // topBarContainer is dark-on-light in both themes, so icons stay light.
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalVidChatColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = Shapes,
            content = content
        )
    }
}
