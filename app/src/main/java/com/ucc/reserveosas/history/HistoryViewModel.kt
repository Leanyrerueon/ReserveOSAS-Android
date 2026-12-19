package com.ucc.reserveosas.history

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ucc.reserveosas.Outcome
import com.ucc.reserveosas.apiCall
import com.ucc.reserveosas.model.HistoryPage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The website's History page (GET history): decided requests, 15 a page, with the search and,
 * for OSAS, the All / Approved / Rejected / Rescheduled tabs.
 */
class HistoryViewModel : ViewModel() {
    var data by mutableStateOf<HistoryPage?>(null)
        private set
    /** "all", "approved", "rejected" or "rescheduled" (OSAS only). */
    var status by mutableStateOf("all")
        private set
    var query by mutableStateOf("")
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var job: Job? = null
    private var searchJob: Job? = null
    private var loaded = false

    /** Loads the first page when the screen opens (kept when coming back to it). */
    fun open() {
        if (!loaded) goToPage(1)
    }

    fun goToPage(page: Int) {
        job?.cancel()
        searchJob?.cancel()
        job = viewModelScope.launch {
            loading = true
            error = null
            when (val r = apiCall { history(status.takeIf { it != "all" }, query.trim().ifEmpty { null }, page) }) {
                is Outcome.Ok -> {
                    data = r.data
                    loaded = true
                }
                is Outcome.Fail -> error = r.message
            }
            loading = false
        }
    }

    fun refresh() = goToPage(data?.page ?: 1)

    // Named pick…/search…, not setStatus/setQuery: those are the vars' own JVM setters.
    fun pickStatus(value: String) {
        if (value == status) return
        status = value
        goToPage(1)
    }

    /** The search box: waits a moment after typing, as the website submits on Enter. */
    fun searchFor(value: String) {
        query = value
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(400)
            goToPage(1)
        }
    }

    fun clearError() {
        error = null
    }

    /** On sign-out: forget everything. */
    fun reset() {
        job?.cancel(); searchJob?.cancel()
        data = null; status = "all"; query = ""; loading = false; error = null; loaded = false
    }
}
