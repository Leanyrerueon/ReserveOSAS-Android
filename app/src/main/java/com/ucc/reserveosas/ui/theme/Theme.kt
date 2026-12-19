package com.ucc.reserveosas.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Phase 2a: the website's palette (theme.css) mapped onto Material 3.
private val LightColorScheme = lightColorScheme(
    primary = WebActiveGreen,
    onPrimary = Color.White,
    primaryContainer = WebActiveGreenLight,
    onPrimaryContainer = WebActiveGreen,
    inversePrimary = WebDarkActiveText,
    secondary = WebDarkGreen,
    onSecondary = Color.White,
    secondaryContainer = WebActiveGreenLight,   // selected filter chips, like the website's chips
    onSecondaryContainer = WebDarkGreen,
    tertiary = Color(0xFF1D4ED8),               // pre-approved blue
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0ECFF),
    onTertiaryContainer = Color(0xFF1D4ED8),
    background = WebCream,
    onBackground = WebDarkGreen,
    surface = WebCard,
    onSurface = WebDarkGreen,
    surfaceVariant = Color(0xFFF1EEE4),
    onSurfaceVariant = WebMuted,
    surfaceTint = Color.Transparent,
    surfaceBright = WebCard,
    surfaceDim = WebCream,
    surfaceContainerLowest = WebCard,
    surfaceContainerLow = WebCard,
    surfaceContainer = WebCard,
    surfaceContainerHigh = WebCard,
    surfaceContainerHighest = Color(0xFFF1EEE4),
    inverseSurface = WebDarkGreen,
    inverseOnSurface = WebTextLight,
    error = WebDanger,
    onError = Color.White,
    errorContainer = Color(0xFFFBDEDB),
    onErrorContainer = Color(0xFFB03A2B),
    outline = Color(0xFFC5CDC8),                // form field borders
    outlineVariant = Color(0xFFE6E4DC),         // dividers (the website's 10% border on cream)
    scrim = Color(0x800A1611),
)

private val DarkColorScheme = darkColorScheme(
    primary = WebDarkActiveText,
    onPrimary = WebDarkTopBar,
    primaryContainer = WebDarkActiveLight,
    onPrimaryContainer = WebDarkActiveText,
    inversePrimary = WebActiveGreen,
    secondary = WebDarkText,
    onSecondary = WebDarkTopBar,
    secondaryContainer = WebDarkActiveLight,
    onSecondaryContainer = WebDarkText,
    tertiary = Color(0xFF93C5FD),
    onTertiary = WebDarkTopBar,
    tertiaryContainer = Color(0x2E3B82F6),
    onTertiaryContainer = Color(0xFF93C5FD),
    background = WebDarkBg,
    onBackground = WebDarkText,
    surface = WebDarkCard,
    onSurface = WebDarkText,
    surfaceVariant = Color(0xFF22332B),
    onSurfaceVariant = WebDarkMuted,
    surfaceTint = Color.Transparent,
    surfaceBright = WebDarkCard,
    surfaceDim = WebDarkBg,
    surfaceContainerLowest = WebDarkBg,
    surfaceContainerLow = WebDarkCard,
    surfaceContainer = WebDarkCard,
    surfaceContainerHigh = WebDarkCard,
    surfaceContainerHighest = Color(0xFF22332B),
    inverseSurface = WebDarkText,
    inverseOnSurface = WebDarkBg,
    error = WebDarkDanger,
    onError = WebDarkTopBar,
    errorContainer = Color(0xFF3D211C),
    onErrorContainer = WebDarkDanger,
    outline = Color(0xFF3E5048),
    outlineVariant = Color(0xFF2A3A33),
    scrim = Color(0x99000000),
)

// The website's corner radii: 6px chips, 8px small boxes, 0.6rem (~10px) buttons, inputs and alerts,
// 14px cards, larger for dialogs.
private val WebShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),  // text fields
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

@Composable
fun ReserveOSASTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    // Status and navigation bar icons follow the app's theme (the menu switch can differ from the phone).
    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(darkTheme) {
            val window = (view.context as? android.app.Activity)?.window
            window?.let {
                WindowCompat.getInsetsController(it, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
            onDispose { }
        }
    }
    CompositionLocalProvider(LocalWebColors provides if (darkTheme) DarkWebColors else LightWebColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = Typography,
            shapes = WebShapes,
            content = content,
        )
    }
}

/** The website colours Material has no slot for: MaterialTheme.webColors.topBar, .muted, ... */
val MaterialTheme.webColors: WebColors
    @Composable @ReadOnlyComposable get() = LocalWebColors.current
