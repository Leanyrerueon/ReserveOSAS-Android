package com.ucc.reserveosas.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// The website's colours (public/assets/css/theme.css), light and dark.

// Light (:root)
val WebDarkGreen = Color(0xFF16332A)        // --dark-green: top bar, headings, main text
val WebDarkerGreen = Color(0xFF12281F)      // --darker-green
val WebActiveGreen = Color(0xFF2F6F52)      // --active-green: buttons, active items, links
val WebActiveGreenLight = Color(0xFFD7EAD9) // --active-green-light: selected rows, approved badge
val WebCream = Color(0xFFF8F4EA)            // --cream-bg / --main-bg: page background
val WebCard = Color(0xFFFFFFFF)             // --card-bg
val WebMuted = Color(0xFF6B7A72)            // --main-text-muted
val WebBorder = Color(0x1A16332A)           // --border-color: rgba(22,51,42,0.1)
val WebDanger = Color(0xFFE2604F)           // --danger
val WebTextLight = Color(0xFFE7EFE9)        // --text-light: text on the dark green

// Dark (body[data-theme="dark"])
val WebDarkTopBar = Color(0xFF0F2019)
val WebDarkBg = Color(0xFF14201B)
val WebDarkCard = Color(0xFF1C2B24)
val WebDarkText = Color(0xFFEEF3EE)
val WebDarkMuted = Color(0xFFA3B3AB)
val WebDarkActiveLight = Color(0xFF1D3A2C)
val WebDarkActiveText = Color(0xFF7FD1A5)   // active tab / links on dark
val WebDarkBorder = Color(0x14FFFFFF)       // rgba(255,255,255,0.08)
val WebDarkDanger = Color(0xFFEF7A6A)

/**
 * Website colours that Material's colour scheme has no slot for. Read with
 * MaterialTheme.webColors (see Theme.kt).
 */
@Immutable
data class WebColors(
    val topBar: Color,          // the dark green top bar and drawer
    val onTopBar: Color,
    val onTopBarMuted: Color,   // section labels and secondary text in the drawer (--text-muted)
    val activeGreen: Color,     // filled buttons: same green in light and dark, white text
    val activeText: Color,      // green text and icons (active tab, links)
    val activeLight: Color,     // pale green fills (selected, success)
    val muted: Color,
    val border: Color,
    val card: Color,
    val danger: Color,
    val dangerFill: Color,      // app-alert-error background: danger at 8%
    val isDark: Boolean,
)

val LightWebColors = WebColors(
    topBar = WebDarkGreen, onTopBar = Color.White, onTopBarMuted = Color(0xFF9DB3A8), activeGreen = WebActiveGreen, activeText = WebActiveGreen,
    activeLight = WebActiveGreenLight, muted = WebMuted, border = WebBorder, card = WebCard,
    danger = WebDanger, dangerFill = Color(0x14DC2626), isDark = false,
)

val DarkWebColors = WebColors(
    topBar = WebDarkTopBar, onTopBar = Color.White, onTopBarMuted = Color(0xFF7D9187), activeGreen = WebActiveGreen, activeText = WebDarkActiveText,
    activeLight = WebDarkActiveLight, muted = WebDarkMuted, border = WebDarkBorder, card = WebDarkCard,
    danger = WebDarkDanger, dangerFill = Color(0x24EF7A6A), isDark = true,
)

val LocalWebColors = staticCompositionLocalOf { LightWebColors }
