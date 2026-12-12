package com.ucc.reserveosas.requests

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ucc.reserveosas.Outcome
import com.ucc.reserveosas.apiCall
import com.ucc.reserveosas.model.EndorseBody
import com.ucc.reserveosas.model.RequestDetail
import com.ucc.reserveosas.model.RequestDocument
import com.ucc.reserveosas.model.RequestSummary
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * Screen 2: the requests list (search, status filter, pages) and one request's details
 * (documents, endorsement). Who sees what is decided by the API: requesters their own,
 * advisers also those naming them, OSAS staff their campus, Super Admin all.
 */
class RequestsViewModel(app: Application) : AndroidViewModel(app) {

    // ---------- List ----------
    var items by mutableStateOf<List<RequestSummary>>(emptyList())
        private set
    var query by mutableStateOf("")
        private set
    var status by mutableStateOf<String?>(null)
        private set
    var total by mutableStateOf(0)
        private set
    var loading by mutableStateOf(false)
        private set
    var refreshing by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var listError by mutableStateOf<String?>(null)
        private set

    private var page = 0
    private var totalPages = 1
    private var loaded = false
    private var stale = false
    private var listJob: Job? = null
    private var searchJob: Job? = null

    val hasMore: Boolean get() = page < totalPages

    /** Called when the list screen shows: loads it the first time, or again after a change. */
    fun openList() {
        if (!loaded || stale) reload()
    }

    /** Something changed elsewhere (e.g. a new request was filed): reload when the list shows next. */
    fun markStale() {
        stale = true
    }

    fun reload(pull: Boolean = false) {
        listJob?.cancel()
        searchJob?.cancel()
        stale = false
        listJob = viewModelScope.launch {
            if (pull) refreshing = true else loading = true
            listError = null
            when (val r = apiCall { requests(status, query.trim().ifEmpty { null }, 1, PER_PAGE) }) {
                is Outcome.Ok -> {
                    items = r.data.items.orEmpty()
                    page = r.data.page
                    totalPages = r.data.total_pages
                    total = r.data.total
                    loaded = true
                }
                is Outcome.Fail -> listError = r.message
            }
            loading = false
            refreshing = false
        }
    }

    fun loadMore() {
        if (loading || loadingMore || refreshing || !hasMore || listError != null) return
        loadingMore = true
        listJob = viewModelScope.launch {
            when (val r = apiCall { requests(status, query.trim().ifEmpty { null }, page + 1, PER_PAGE) }) {
                is Outcome.Ok -> {
                    val seen = items.map { it.id }.toSet()
                    items = items + r.data.items.orEmpty().filter { it.id !in seen }
                    page = r.data.page
                    totalPages = r.data.total_pages
                    total = r.data.total
                }
                is Outcome.Fail -> listError = r.message
            }
            loadingMore = false
        }
    }

    fun setStatusFilter(value: String?) {
        if (value == status) return
        status = value
        reload()
    }

    /** Search as the user types, 400 ms after the last key. */
    fun setSearch(value: String) {
        query = value
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(400)
            reload()
        }
    }

    // ---------- Details ----------
    var detailId by mutableStateOf<Int?>(null)
        private set
    var detail by mutableStateOf<RequestDetail?>(null)
        private set
    var detailLoading by mutableStateOf(false)
        private set
    var detailRefreshing by mutableStateOf(false)
        private set
    var detailError by mutableStateOf<String?>(null)
        private set
    /** Short result of an action (endorse, open document), shown at the top of the details. */
    var actionMessage by mutableStateOf<String?>(null)
        private set
    var actionError by mutableStateOf<String?>(null)
        private set
    /** The document being downloaded, to show its spinner. */
    var downloadingId by mutableStateOf<Int?>(null)
        private set
    var endorsing by mutableStateOf(false)
        private set

    private var detailJob: Job? = null

    /** Called when the details screen shows. Keeps what's loaded on rotation. */
    fun openDetail(id: Int, message: String? = null) {
        if (detailId == id && (detail != null || detailLoading)) return
        detailId = id
        detail = null
        actionMessage = message
        actionError = null
        loadDetail(pull = false)
    }

    fun reloadDetail() = loadDetail(pull = true)

    private fun loadDetail(pull: Boolean) {
        val id = detailId ?: return
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            if (pull) detailRefreshing = true else detailLoading = true
            detailError = null
            when (val r = apiCall { request(id) }) {
                is Outcome.Ok -> if (detailId == id) detail = r.data
                is Outcome.Fail -> if (detailId == id) detailError = r.message
            }
            detailLoading = false
            detailRefreshing = false
        }
    }

    /** Downloads the PDF, then hands the file to [onReady] (the screen opens it in a viewer). */
    fun downloadDocument(doc: RequestDocument, onReady: (File) -> Unit) {
        if (downloadingId != null) return
        downloadingId = doc.id
        actionError = null
        viewModelScope.launch {
            when (val r = DocumentFiles.download(getApplication<Application>(), doc)) {
                is DocumentFiles.Result.Saved -> onReady(r.file)
                is DocumentFiles.Result.Failed -> actionError = r.message
            }
            downloadingId = null
        }
    }

    fun showActionError(message: String) {
        actionError = message
    }

    /** Faculty adviser: endorse the open request (POST requests/endorse). */
    fun endorse(comments: String) {
        val id = detailId ?: return
        if (endorsing) return
        endorsing = true
        actionMessage = null
        actionError = null
        viewModelScope.launch {
            when (val r = apiCall { endorse(EndorseBody(id, comments.trim().ifEmpty { null })) }) {
                is Outcome.Ok -> {
                    actionMessage = r.data.message ?: "Your endorsement was added to the request."
                    stale = true
                    loadDetail(pull = true)
                }
                is Outcome.Fail -> {
                    actionError = r.message
                    if (r.status == 409) loadDetail(pull = true)   // Someone else acted: show the current state.
                }
            }
            endorsing = false
        }
    }

    fun clearActionMessages() {
        actionMessage = null
        actionError = null
    }

    /** On sign-out: forget everything (the next user must not see this user's requests). */
    fun reset() {
        listJob?.cancel(); searchJob?.cancel(); detailJob?.cancel()
        items = emptyList(); query = ""; status = null; total = 0
        loading = false; refreshing = false; loadingMore = false; listError = null
        page = 0; totalPages = 1; loaded = false; stale = false
        detailId = null; detail = null; detailLoading = false; detailRefreshing = false; detailError = null
        actionMessage = null; actionError = null; downloadingId = null; endorsing = false
        DocumentFiles.clear(getApplication<Application>())
    }

    private companion object {
        const val PER_PAGE = 20
    }
}
