package com.ucc.reserveosas.ui.home

import androidx.compose.ui.graphics.vector.ImageVector
import com.ucc.reserveosas.admin.CatalogKind
import com.ucc.reserveosas.nav.Destination
import com.ucc.reserveosas.ui.components.AppIcons

/**
 * The menu and bottom tabs for each role, from the website's views/layouts/sidebar-header.php
 * ($workspaceMenu, $supportMenu, $mobileTabs). Pages the website reaches another way (tabs inside
 * a page, buttons) are under "More". [badge] marks the item that shows the unread count.
 */
data class MenuItem(
    val label: String,
    val icon: ImageVector,
    val opens: Destination,
    val badge: Boolean = false,
)

data class MenuSection(val label: String, val items: List<MenuItem>)

object AppMenu {
    private fun isOsas(role: String) = role == "osas_staff" || role == "osas_admin"

    fun sections(role: String): List<MenuSection> {
        val notifications = MenuItem("Notifications", AppIcons.Bell, Destination.Notifications, badge = true)
        val notices = MenuItem("Updates & Notices", AppIcons.Book, Destination.Notices)
        return if (isOsas(role)) {
            val workspace = mutableListOf(
                MenuItem("Dashboard", AppIcons.Home, Destination.Home),
                MenuItem("Manage Requests", AppIcons.List, Destination.ReviewQueue("review")),
                MenuItem("All Activities", AppIcons.Clipboard, Destination.Requests),
                MenuItem("Activity Schedule", AppIcons.Calendar, Destination.Calendar),
                MenuItem("History", AppIcons.History, Destination.History),
                MenuItem("Reports", AppIcons.Chart, Destination.Reports),
            )
            val more = mutableListOf(
                MenuItem("QR Scanner", AppIcons.Qr, Destination.QrScanner),
                MenuItem("File for an Organizer", AppIcons.Plus, Destination.OfficeRequest),
                MenuItem("Bulk Cancel", AppIcons.Close, Destination.BulkCancel),
            )
            if (role == "osas_admin") {
                workspace += listOf(
                    MenuItem("Campuses", AppIcons.Pin, Destination.Catalog(CatalogKind.Campuses)),
                    MenuItem("User Management", AppIcons.Users, Destination.Users),
                    MenuItem("Activity Types", AppIcons.Tag, Destination.Catalog(CatalogKind.ActivityTypes)),
                    MenuItem("Settings", AppIcons.Gear, Destination.SystemSettings),
                )
                more += listOf(
                    MenuItem("Venues", AppIcons.Pin, Destination.Catalog(CatalogKind.Venues)),
                    MenuItem("Holidays", AppIcons.Calendar, Destination.Holidays),
                    MenuItem("Post Notices", AppIcons.Book, Destination.AdminNotices),
                    MenuItem("Audit Log", AppIcons.History, Destination.AuditLog),
                )
            }
            listOf(
                MenuSection("Workspace", workspace),
                MenuSection("More", more),
                MenuSection("Support", listOf(notifications, notices)),
            )
        } else {
            listOf(
                MenuSection(
                    "Workspace",
                    listOf(
                        MenuItem("Home", AppIcons.Home, Destination.Home),
                        MenuItem("My Requests", AppIcons.List, Destination.Requests),
                        // The website's "Activity Schedule" opens the request form.
                        MenuItem("Activity Schedule", AppIcons.Calendar, Destination.NewRequest(null)),
                        MenuItem("History", AppIcons.History, Destination.History),
                    ),
                ),
                MenuSection(
                    "More",
                    listOf(
                        MenuItem("Drafts", AppIcons.Clipboard, Destination.Drafts),
                        MenuItem("Reschedules", AppIcons.History, Destination.Reschedules),
                        MenuItem("Availability Calendar", AppIcons.Calendar, Destination.Calendar),
                    ),
                ),
                MenuSection("Support", listOf(notifications, notices)),
            )
        }
    }

    /** The bottom tab bar on phones ($mobileTabs); a fifth "Menu" tab opens the menu. */
    fun tabs(role: String): List<MenuItem> = if (isOsas(role)) listOf(
        MenuItem("Home", AppIcons.Home, Destination.Home),
        MenuItem("Manage", AppIcons.List, Destination.ReviewQueue("review")),
        MenuItem("Activities", AppIcons.Clipboard, Destination.Requests),
        MenuItem("Alerts", AppIcons.Bell, Destination.Notifications, badge = true),
    ) else listOf(
        MenuItem("Home", AppIcons.Home, Destination.Home),
        MenuItem("Requests", AppIcons.List, Destination.Requests),
        MenuItem("New", AppIcons.Plus, Destination.NewRequest(null)),
        MenuItem("Alerts", AppIcons.Bell, Destination.Notifications, badge = true),
    )

    /** Pages opened from the menu or the tabs: they have no back arrow, like the website's pages. */
    fun isRootPage(role: String, destination: Destination): Boolean =
        sections(role).any { s -> s.items.any { it.opens == destination } } || tabs(role).any { it.opens == destination }

    /** The page whose menu item and tab are highlighted: the first page opened on top of Home. */
    fun activePage(stack: List<Destination>): Destination = stack.getOrNull(1) ?: Destination.Home
}
