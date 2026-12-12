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

    /** Replaces the current screen (e.g. the filled-in form by the new request's details). */
    fun replace(destination: Destination) {
        if (stack.size <= 1) stack.add(destination) else stack[stack.lastIndex] = destination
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
