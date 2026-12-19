package com.ucc.reserveosas.review

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ucc.reserveosas.Outcome
import com.ucc.reserveosas.apiCall
import com.ucc.reserveosas.model.BulkCancelBody
import com.ucc.reserveosas.model.BulkItem
import com.ucc.reserveosas.model.BulkSkipped
import com.ucc.reserveosas.model.DecideBody
import com.ucc.reserveosas.model.ReasonBody
import com.ucc.reserveosas.model.RequestIdBody
import com.ucc.reserveosas.model.PendingReschedule
import com.ucc.reserveosas.model.QueueCounts
import com.ucc.reserveosas.model.QueueItem
import com.ucc.reserveosas.model.RescheduleDecisionBody
import com.ucc.reserveosas.model.ReviewOptions
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Screen 7: the website's Manage Requests for OSAS: To review (submitted), For signing
 * (pre-approved) and Reschedules, plus the reason lists every review action uses. Staff see their
 * own campus; the Super Admin can filter by campus. Actions on one request live in RequestsViewModel.
 */
class ReviewViewModel : ViewModel() {

    // ---------- Reason lists (GET review/options), loaded once per sign-in ----------
    var options by mutableStateOf<ReviewOptions?>(null)
        private set
    private var optionsLoading = false

    fun loadOptions() {
        if (optionsLoading || options != null) return
        optionsLoading = true
        viewModelScope.launch {
            val r = apiCall { reviewOptions() }
            if (r is Outcome.Ok) options = r.data
            optionsLoading = false
        }
    }

    val otherReason: String get() = options?.other_reason ?: "Others"
    val detailsMax: Int get() = options?.details_max ?: 500

    // ---------- Queue ----------
    /** "review", "signing" or "reschedules". */
    var tab by mutableStateOf("review")
        private set
    /** Super Admin's campus filter; null = every campus. */
    var campusId by mutableStateOf<Int?>(null)
        private set
    var items by mutableStateOf<List<QueueItem>>(emptyList())
        private set
    var reschedules by mutableStateOf<List<PendingReschedule>>(emptyList())
        private set
    var counts by mutableStateOf<QueueCounts?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var refreshing by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    /** The reschedule being decided, to show its spinner. */
    var decidingId by mutableStateOf<Int?>(null)
        private set
    private var job: Job? = null

    private var openedFrom: String? = null

    /**
     * Opens the queue on [tabName] from Home, and reloads it (the queue changes as others act).
     * Coming back from a request keeps the tab the user switched to.
     */
    fun open(tabName: String) {
        loadOptions()
        if (openedFrom != tabName) {
            openedFrom = tabName
            tab = tabName
        }
        reload()
    }

    fun selectTab(name: String) {
        if (name == tab) return
        tab = name
        message = null
        reload()
    }

    fun selectCampus(id: Int?) {
        if (id == campusId) return
        campusId = id
        reload()
    }

    fun reload(pull: Boolean = false) {
        job?.cancel()
        job = viewModelScope.launch {
            if (pull) refreshing = true else loading = true
            error = null
            val campus = campusId
            if (tab == "reschedules") {
                when (val r = apiCall { reviewReschedules(campus) }) {
                    is Outcome.Ok -> reschedules = r.data.items.orEmpty()
                    is Outcome.Fail -> error = r.message
                }
                // The tab counts come with the queue call.
                val c = apiCall { reviewQueue("review", campus) }
                if (c is Outcome.Ok) counts = c.data.counts
            } else {
                when (val r = apiCall { reviewQueue(tab, campus) }) {
                    is Outcome.Ok -> {
                        items = r.data.items.orEmpty()
                        counts = r.data.counts
                    }
                    is Outcome.Fail -> error = r.message
                }
            }
            loading = false
            refreshing = false
        }
    }

    /** Just the tab counts, for the Home badges (called when Home shows). */
    fun refreshCounts() {
        openedFrom = null   // Back at Home: the next queue opens on the tab chosen there.
        if (loading) return
        viewModelScope.launch {
            val r = apiCall { reviewQueue("review", campusId) }
            if (r is Outcome.Ok) counts = r.data.counts
        }
    }

    /** Approves or rejects a reschedule request (POST review/reschedules/decide). */
    fun decideReschedule(id: Int, approve: Boolean, rejectReason: String? = null, rejectDetails: String? = null) {
        if (decidingId != null) return
        decidingId = id
        error = null
        message = null
        viewModelScope.launch {
            val body = RescheduleDecisionBody(
                reschedule_id = id,
                decision = if (approve) "approved" else "rejected",
                reject_reason = rejectReason,
                reject_details = rejectDetails?.trim()?.ifEmpty { null },
            )
            when (val r = apiCall { decideReschedule(body) }) {
                is Outcome.Ok -> {
                    message = r.data.message ?: if (approve) "Reschedule approved." else "Reschedule rejected."
                    reschedules = reschedules.filterNot { it.id == id }
                }
                is Outcome.Fail -> error = r.message
            }
            decidingId = null
            reload()
        }
    }

    fun clearMessages() {
        error = null
        message = null
    }

    // ---------- The website's row buttons (Phase 2f) ----------
    /** The request a row button is working on, for its spinner. */
    var actingId by mutableStateOf<Int?>(null)
        private set

    fun preApprove(id: Int) = act(id, "The request was pre-approved.") { apiCall { decide(DecideBody(id, "pre_approved")) } }

    fun reject(id: Int, reason: String, details: String) = act(id, "The request was declined.") {
        apiCall { decide(DecideBody(id, "declined", reason, details.trim().ifEmpty { null })) }
    }

    fun markSigned(id: Int) = act(id, "The signed form was accepted. The activity is approved.") { apiCall { acceptScan(RequestIdBody(id)) } }

    fun returnScan(id: Int, reason: String, details: String) = act(id, "The scan was returned to the requester.") {
        apiCall { returnScan(ReasonBody(id, reason, details.trim().ifEmpty { null })) }
    }

    fun revoke(id: Int, reason: String, details: String) = act(id, "The pre-approval was revoked.") {
        apiCall { revoke(ReasonBody(id, reason, details.trim().ifEmpty { null })) }
    }

    private fun act(id: Int, done: String, call: suspend () -> Outcome<com.ucc.reserveosas.model.MessageResult>) {
        if (actingId != null) return
        actingId = id
        error = null
        message = null
        viewModelScope.launch {
            when (val r = call()) {
                is Outcome.Ok -> {
                    message = r.data.message ?: done
                    items = items.filterNot { it.id == id }
                }
                is Outcome.Fail -> error = r.message
            }
            actingId = null
            reload()
        }
    }

    // ---------- Bulk cancel (screen 7b) ----------
    var bulkFrom by mutableStateOf(LocalDate.now().toString())
        private set
    var bulkTo by mutableStateOf(LocalDate.now().toString())
        private set
    var bulkItems by mutableStateOf<List<BulkItem>>(emptyList())
        private set
    /** The activities ticked for cancelling (all of them after each preview). */
    var bulkSelected by mutableStateOf<Set<Int>>(emptySet())
        private set
    var bulkTruncated by mutableStateOf(false)
        private set
    var bulkLoading by mutableStateOf(false)
        private set
    var bulkCancelling by mutableStateOf(false)
        private set
    var bulkError by mutableStateOf<String?>(null)
        private set
    var bulkMessage by mutableStateOf<String?>(null)
        private set
    var bulkSkipped by mutableStateOf<List<BulkSkipped>>(emptyList())
        private set
    private var bulkLoaded = false

    fun openBulk() {
        loadOptions()
        if (!bulkLoaded) loadBulk()
    }

    fun setBulkRange(from: String, to: String) {
        bulkFrom = from
        bulkTo = if (to < from) from else to
        loadBulk()
    }

    /** GET review/bulk-cancel: what in the range can still be cancelled. */
    fun loadBulk() {
        if (bulkLoading) return
        bulkLoading = true
        bulkError = null
        viewModelScope.launch {
            when (val r = apiCall { bulkPreview(bulkFrom, bulkTo, campusId) }) {
                is Outcome.Ok -> {
                    bulkItems = r.data.items.orEmpty()
                    bulkSelected = bulkItems.map { it.id }.toSet()
                    bulkTruncated = r.data.truncated == true
                    bulkLoaded = true
                }
                is Outcome.Fail -> bulkError = r.message
            }
            bulkLoading = false
        }
    }

    fun toggleBulk(id: Int) {
        bulkSelected = if (id in bulkSelected) bulkSelected - id else bulkSelected + id
    }

    fun selectAllBulk(all: Boolean) {
        bulkSelected = if (all) bulkItems.map { it.id }.toSet() else emptySet()
    }

    /** POST review/bulk-cancel: cancels the ticked activities; changed ones come back as skipped. */
    fun bulkCancel(category: String, reason: String) {
        if (bulkCancelling || bulkSelected.isEmpty()) return
        bulkCancelling = true
        bulkError = null
        bulkMessage = null
        bulkSkipped = emptyList()
        viewModelScope.launch {
            val body = BulkCancelBody(bulkSelected.toList(), category, reason.trim(), bulkFrom, bulkTo, campusId)
            when (val r = apiCall { bulkCancel(body) }) {
                is Outcome.Ok -> {
                    bulkMessage = r.data.message ?: "The selected activities were cancelled."
                    bulkSkipped = r.data.skipped.orEmpty()
                }
                is Outcome.Fail -> bulkError = r.message
            }
            bulkCancelling = false
            bulkLoaded = false
            loadBulk()
        }
    }

    fun clearBulkMessages() {
        bulkError = null
        bulkMessage = null
        bulkSkipped = emptyList()
    }

    /** On sign-out: forget everything. */
    fun reset() {
        job?.cancel()
        options = null; tab = "review"; campusId = null; openedFrom = null
        items = emptyList(); reschedules = emptyList(); counts = null
        loading = false; refreshing = false; error = null; message = null; decidingId = null
        bulkFrom = LocalDate.now().toString(); bulkTo = bulkFrom; bulkItems = emptyList(); bulkSelected = emptySet()
        bulkTruncated = false; bulkLoading = false; bulkCancelling = false; bulkError = null; bulkMessage = null
        bulkSkipped = emptyList(); bulkLoaded = false
    }
}
