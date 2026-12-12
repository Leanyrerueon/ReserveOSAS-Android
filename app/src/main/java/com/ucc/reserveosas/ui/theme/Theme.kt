package com.ucc.reserveosas.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColorScheme = lightColorScheme(
    primary = UccGreen,
    onPrimary = Color.White,
    primaryContainer = UccGreenContainer,
    onPrimaryContainer = UccOnGreenContainer,
    secondary = UccSage,
    onSecondary = Color.White,
    background = UccCream,
    onBackground = Color(0xFF1B1C19),
    surface = UccSurface,
    onSurface = Color(0xFF1B1C19),
)

private val DarkColorScheme = darkColorScheme(
    primary = UccGreenLight,
    onPrimary = Color(0xFF00382A),
    primaryContainer = UccDarkGreenContainer,
    onPrimaryContainer = UccGreenContainer,
    secondary = Color(0xFFB5CCC0),
    background = UccDarkBackground,
    surface = UccDarkSurface,
)

@Composable
fun ReserveOSASTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Off: the app uses the website's green and cream instead of the phone's wallpaper colours.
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
