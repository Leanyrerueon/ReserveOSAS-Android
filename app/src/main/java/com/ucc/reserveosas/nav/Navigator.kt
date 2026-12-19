package com.ucc.reserveosas.nav

import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel

/** The screens reachable after sign-in. Add one here for each new screen. */
sealed interface Destination {
    data object Home : Destination
    data object Requests : Destination
    data class RequestDetail(val id: Int) : Destination
    /** [draftId] null = a new, empty form. */
    data class NewRequest(val draftId: Int?) : Destination
    data object Drafts : Destination
    data object Reschedules : Destination
    data class RescheduleForm(val requestId: Int) : Destination
    /** A declined request opened in the New Request form, to fix and resubmit. */
    data class Resubmit(val requestId: Int) : Destination
    data object Notifications : Destination
    data object NotificationBin : Destination
    data object Notices : Destination
    data object QrScanner : Destination
    /** OSAS Manage Requests; [tab] is "review", "signing" or "reschedules". */
    data class ReviewQueue(val tab: String) : Destination
    /** OSAS files a request for an organizer (the New Request form, saved as pre-approved). */
    data object OfficeRequest : Destination
    data object BulkCancel : Destination
    data object Reports : Destination
    data object Users : Destination
    /** Add ([userId] null) or edit an account. */
    data class UserForm(val userId: Int?) : Destination
    /** A Super Admin catalog page: campuses, organizations, venues or activity types. */
    data class Catalog(val kind: com.ucc.reserveosas.admin.CatalogKind) : Destination
    /** Super Admin system pages (screen 8d). AdminNotices posts notices; Notices (above) reads them. */
    data object AdminNotices : Destination
    data object Holidays : Destination
    data object SystemSettings : Destination
    data object AuditLog : Destination
    data object Calendar : Destination
    /** The website's History page: decided requests. */
    data object History : Destination
    data object Profile : Destination
}

/**
 * A small back stack (no navigation library yet). Kept in a ViewModel, so it survives rotation;
 * after the app is killed it starts again at Home.
 */
class Navigator : ViewModel() {
    val stack = mutableStateListOf<Destination>(Destination.Home)

    val current: Destination get() = stack.last()

    fun open(destination: Destination) {
        if (stack.last() != destination) stack.add(destination)
    }

    /**
     * A page from the bottom tabs or the menu (Phase 2b): like the website, it starts fresh, on top
     * of Home only, so Back from it returns Home.
     */
    fun openRoot(destination: Destination) {
        stack.clear()
        stack.add(Destination.Home)
        if (destination != Destination.Home) stack.add(destination)
    }

    /** Replaces the current screen (e.g. the filled-in form by the new request's details). */
    fun replace(destination: Destination) {
        if (stack.size <= 1) stack.add(destination) else stack[stack.lastIndex] = destination
    }

    /**
     * Closes the current screen and shows [destination]: goes back if it is the screen underneath
     * (e.g. a form opened from those details), otherwise replaces the current screen with it.
     */
    fun finishTo(destination: Destination) {
        if (stack.size >= 2 && stack[stack.lastIndex - 1] == destination) back() else replace(destination)
    }

    /** Returns false when already at Home (the system back then closes the app). */
    fun back(): Boolean {
        if (stack.size <= 1) return false
        stack.removeAt(stack.lastIndex)
        return true
    }

    fun reset() {
        stack.clear()
        stack.add(Destination.Home)
    }
}
