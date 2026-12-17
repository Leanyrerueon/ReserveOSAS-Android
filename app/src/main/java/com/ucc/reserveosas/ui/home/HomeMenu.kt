package com.ucc.reserveosas.ui.home

import com.ucc.reserveosas.admin.CatalogKind
import com.ucc.reserveosas.nav.Destination

/**
 * What Home lists for each role (PROJECT_CONTEXT.md, "Roles" and "Screen plan").
 * [screen] is the screen-plan number that will build it (shown as "Soon"); null = available now,
 * and [opens] is where tapping it goes. When a screen is built, set [opens] and drop [screen].
 */
data class HomeItem(
    val title: String,
    val description: String,
    val screen: Int?,
    val opens: Destination? = null,
)

data class HomeSection(val title: String, val items: List<HomeItem>)

object HomeMenu {
    private val requesterRoles = setOf("student_rep", "organizer", "institutional")

    fun sectionsFor(role: String): List<HomeSection> {
        val sections = mutableListOf<HomeSection>()
        when {
            role in requesterRoles || role == "faculty_adviser" -> {
                val requests = listOf(
                    HomeItem(
                        "My requests",
                        if (role == "faculty_adviser") "Your requests and those that name you as adviser (endorse them here)"
                        else "Track your activity requests and their QR codes",
                        null, Destination.Requests,
                    ),
                    HomeItem("New request", "File an activity request with its PDF documents", null, Destination.NewRequest(null)),
                    HomeItem("Drafts", "Finish a request you started here or on the website", null, Destination.Drafts),
                    HomeItem("Reschedules", "Move an approved activity to another date", null, Destination.Reschedules),
                )
                sections += HomeSection("Requests", requests)
            }
            role == "osas_staff" || role == "osas_admin" -> {
                sections += HomeSection(
                    "OSAS review",
                    listOf(
                        HomeItem(
                            "All requests",
                            if (role == "osas_admin") "Every campus: search and view any request" else "Your campus: search and view any request",
                            null, Destination.Requests,
                        ),
                        HomeItem("Review queue", "Check documents, then pre-approve or decline", null, Destination.ReviewQueue("review")),
                        HomeItem("For signing", "Accept or return the wet-signed request forms", null, Destination.ReviewQueue("signing")),
                        HomeItem("Reschedule requests", "Approve or reject requested new dates", null, Destination.ReviewQueue("reschedules")),
                        HomeItem("File for an organizer", "Office request, saved as pre-approved", null, Destination.OfficeRequest),
                        HomeItem("Bulk cancel", "Cancel every activity in a date range (e.g. class suspension)", null, Destination.BulkCancel),
                        HomeItem("Reports", "Monthly report and CSV export", null, Destination.Reports),
                        HomeItem("QR scanner", "Check that an activity is authorized", null, Destination.QrScanner),
                    )
                )
                if (role == "osas_admin") {
                    sections += HomeSection(
                        "Super Admin",
                        listOf(
                            HomeItem("Users", "Accounts, roles, temporary passwords", null, Destination.Users),
                            HomeItem("Campuses", "Add, rename, activate or deactivate", null, Destination.Catalog(CatalogKind.Campuses)),
                            HomeItem("Organizations", "Organizations and their advisers", null, Destination.Catalog(CatalogKind.Organizations)),
                            HomeItem("Venues", "What requesters pick from, per campus, with capacity", null, Destination.Catalog(CatalogKind.Venues)),
                            HomeItem("Activity types", "Types on the request form, curricular or non-academic", null, Destination.Catalog(CatalogKind.ActivityTypes)),
                            HomeItem("Holidays", "Closed dates and the holiday feed", null, Destination.Holidays),
                            HomeItem("Post notices", "Announcements for everyone, requesters or OSAS", null, Destination.AdminNotices),
                            HomeItem("System settings", "Lead times, file sizes, timeouts, data clean-up", null, Destination.SystemSettings),
                            HomeItem("Audit log", "Who did what, and when", null, Destination.AuditLog),
                        )
                    )
                }
            }
        }
        sections += HomeSection(
            "General",
            listOf(
                HomeItem("Notifications", "Updates on your requests, with a recycle bin", null, Destination.Notifications),
                HomeItem("Updates & notices", "Announcements from OSAS", null, Destination.Notices),
                HomeItem("Calendar", "Approved activities and closed dates", null, Destination.Calendar),
                HomeItem(
                    "Profile",
                    if (role == "osas_staff" || role == "osas_admin") "Your name, email and password" else "Your name, email, photo and password",
                    null, Destination.Profile,
                ),
            )
        )
        return sections
    }
}
