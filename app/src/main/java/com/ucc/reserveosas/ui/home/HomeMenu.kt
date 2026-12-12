package com.ucc.reserveosas.ui.home

/**
 * What Home lists for each role (PROJECT_CONTEXT.md, "Roles" and "Screen plan").
 * [screen] is the screen-plan number that builds it; null = available now.
 * When a screen is built, give its item a destination and drop the "coming" label.
 */
data class HomeItem(val title: String, val description: String, val screen: Int?)

data class HomeSection(val title: String, val items: List<HomeItem>)

object HomeMenu {
    private val requesterRoles = setOf("student_rep", "organizer", "institutional")

    fun sectionsFor(role: String): List<HomeSection> {
        val sections = mutableListOf<HomeSection>()
        when {
            role in requesterRoles || role == "faculty_adviser" -> {
                val requests = mutableListOf(
                    HomeItem("My requests", "Track your activity requests and their QR codes", 2),
                    HomeItem("New request", "File an activity request with its PDF documents", 3),
                    HomeItem("Drafts", "Finish a request you started here or on the website", 3),
                    HomeItem("Reschedules", "Move an approved activity to another date", 4),
                )
                if (role == "faculty_adviser") {
                    requests.add(1, HomeItem("Requests naming you", "View and endorse requests that list you as adviser", 2))
                }
                sections += HomeSection("Requests", requests)
            }
            role == "osas_staff" || role == "osas_admin" -> {
                sections += HomeSection(
                    "OSAS review",
                    listOf(
                        HomeItem("Review queue", "Check documents, then pre-approve or decline", 7),
                        HomeItem("For signing", "Accept or return the wet-signed request forms", 7),
                        HomeItem("Reschedule requests", "Approve or reject requested new dates", 7),
                        HomeItem("File for an organizer", "Office request, saved as pre-approved", 7),
                        HomeItem("Reports", "Monthly report and CSV export", 8),
                        HomeItem("QR scanner", "Check that an activity is authorized", 6),
                    )
                )
                if (role == "osas_admin") {
                    sections += HomeSection(
                        "Super Admin",
                        listOf(
                            HomeItem("Users", "Accounts, roles, temporary passwords", 8),
                            HomeItem("Campuses, venues and organizations", "What requests can choose from", 8),
                            HomeItem("Activity types and holidays", "Types, closed dates and the holiday feed", 8),
                            HomeItem("Notices and settings", "Announcements, system settings, data clean-up", 8),
                            HomeItem("Audit log", "Who did what, and when", 8),
                        )
                    )
                }
            }
        }
        sections += HomeSection(
            "General",
            listOf(
                HomeItem("Notifications", "Updates on your requests, with a recycle bin", 5),
                HomeItem("Updates & notices", "Announcements from OSAS", 5),
                HomeItem("Calendar", "Approved activities and closed dates", 9),
                HomeItem("Profile", "Your name, email and photo", 9),
            )
        )
        return sections
    }
}
