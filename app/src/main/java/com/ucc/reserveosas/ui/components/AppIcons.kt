package com.ucc.reserveosas.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The website's own line icons (the icon() list in views/layouts/sidebar-header.php, plus a few
 * from its pages), drawn the same way: 24x24, 2px stroke, round ends, no fill. No icon library
 * needed. Use with Icon(AppIcons.Home, contentDescription, tint = ...).
 */
object AppIcons {
    val Home: ImageVector by lazy {
        icon("Home",
        "M3 11.5 12 4l9 7.5",
        "M5.5 9.5V20a1 1 0 0 0 1 1H9.5a1 1 0 0 0 1-1v-4a1 1 0 0 1 1-1h1a1 1 0 0 1 1 1v4a1 1 0 0 0 1 1h3a1 1 0 0 0 1-1V9.5",
        )
    }

    val Calendar: ImageVector by lazy {
        icon("Calendar",
        "M8 2v3M16 2v3M3.5 9h17M5 4h14a2 2 0 0 1 2 2v13a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z",
        )
    }

    val History: ImageVector by lazy {
        icon("History",
        "M3 12a9 9 0 1 0 2.64-6.36",
        "M3 4L3 9L8 9",
        "M12 7v5l3 3",
        )
    }

    val Plus: ImageVector by lazy {
        icon("Plus",
        "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0",
        "M12 8v8M8 12h8",
        )
    }

    val List: ImageVector by lazy {
        icon("List",
        "M8 6h13M8 12h13M8 18h13",
        "M3 6a1 1 0 1 0 2 0a1 1 0 1 0 -2 0",
        "M3 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0",
        "M3 18a1 1 0 1 0 2 0a1 1 0 1 0 -2 0",
        )
    }

    val Pin: ImageVector by lazy {
        icon("Pin",
        "M12 21s7-7.2 7-12a7 7 0 1 0-14 0c0 4.8 7 12 7 12z",
        "M9.5 9a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0",
        )
    }

    val Bell: ImageVector by lazy {
        icon("Bell",
        "M18 8a6 6 0 1 0-12 0c0 7-3 9-3 9h18s-3-2-3-9",
        "M13.73 21a2 2 0 0 1-3.46 0",
        )
    }

    val User: ImageVector by lazy {
        icon("User",
        "M8 8a4 4 0 1 0 8 0a4 4 0 1 0 -8 0",
        "M4 21c0-4 4-7 8-7s8 3 8 7",
        )
    }

    val Book: ImageVector by lazy {
        icon("Book",
        "M4 19.5A2.5 2.5 0 0 1 6.5 17H20M4 19.5A2.5 2.5 0 0 0 6.5 22H20V2H6.5A2.5 2.5 0 0 0 4 4.5z",
        )
    }

    val Gear: ImageVector by lazy {
        icon("Gear",
        "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
        "M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z",
        )
    }

    val Logout: ImageVector by lazy {
        icon("Logout",
        "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4",
        "M16 17L21 12L16 7",
        "M21 12L9 12",
        )
    }

    val Chart: ImageVector by lazy {
        icon("Chart",
        "M4 20V10M11 20V4M18 20v-7",
        "M2 20h20",
        )
    }

    val Clipboard: ImageVector by lazy {
        icon("Clipboard",
        "M7 4h10a2 2 0 0 1 2 2v13a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-13a2 2 0 0 1 2 -2z",
        "M9 4V3h6v1M9 10h6M9 14h6M9 18h3",
        )
    }

    val Tag: ImageVector by lazy {
        icon("Tag",
        "M20.6 13.4 13.4 20.6a2 2 0 0 1-2.8 0L3 13V3h10l7.6 7.6a2 2 0 0 1 0 2.8z",
        "M6 7.5a1.5 1.5 0 1 0 3 0a1.5 1.5 0 1 0 -3 0",
        )
    }

    val Users: ImageVector by lazy {
        icon("Users",
        "M5.8 8a3.2 3.2 0 1 0 6.4 0a3.2 3.2 0 1 0 -6.4 0",
        "M2.5 20c0-3.5 3-6 6.5-6s6.5 2.5 6.5 6",
        "M16.5 4.3a3.2 3.2 0 0 1 0 6.2",
        "M21.5 20c0-2.7-1.9-4.9-4.5-5.7",
        )
    }

    val Menu: ImageVector by lazy {
        icon("Menu",
        "M4 7h16M4 12h16M4 17h16",
        )
    }

    val Back: ImageVector by lazy {
        icon("Back",
        "M15 18l-6-6 6-6",
        )
    }

    val ChevronRight: ImageVector by lazy {
        icon("ChevronRight",
        "M9 18l6-6-6-6",
        )
    }

    val Close: ImageVector by lazy {
        icon("Close",
        "M18 6 6 18M6 6l12 12",
        )
    }

    val Search: ImageVector by lazy {
        icon("Search",
        "M4 11a7 7 0 1 0 14 0a7 7 0 1 0 -14 0",
        "M21 21l-4.35-4.35",
        )
    }

    val Qr: ImageVector by lazy {
        icon("Qr",
        "M4 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z",
        "M15 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z",
        "M4 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z",
        "M14 14h3v3h-3zM20 14v1M14 20h1M17 17h4v4h-4z",
        )
    }

    val Lock: ImageVector by lazy {
        icon("Lock",
        "M6 11h12a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2z",
        "M8 11V7a4 4 0 0 1 8 0v4",
        )
    }

    val Mail: ImageVector by lazy {
        icon("Mail",
        "M4 5h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z",
        "M22 7l-10 6L2 7",
        )
    }

    private fun icon(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .apply {
                paths.forEach { d ->
                    addPath(
                        pathData = addPathNodes(d),
                        fill = null,
                        stroke = SolidColor(Color.Black),
                        strokeLineWidth = 2f,
                        strokeLineCap = StrokeCap.Round,
                        strokeLineJoin = StrokeJoin.Round,
                    )
                }
            }
            .build()
}
