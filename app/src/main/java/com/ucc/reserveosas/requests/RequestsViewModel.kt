package com.ucc.reserveosas.requests

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ucc.reserveosas.Outcome
import com.ucc.reserveosas.apiCall
import com.ucc.reserveosas.model.EndorseBody
import com.ucc.reserveosas.model.DecideBody
import com.ucc.reserveosas.model.IdBody
import com.ucc.reserveosas.model.MessageResult
import com.ucc.reserveosas.model.OfficeCancelBody
import com.ucc.reserveosas.model.ReasonBody
import com.ucc.reserveosas.model.RequestIdBody
import com.ucc.reserveosas.model.VerifyDocumentBody
import com.ucc.reserveosas.model.RequestDetail
import com.ucc.reserveosas.model.RequestDocument
import com.ucc.reserveosas.model.RequestSummary
import com.ucc.reserveosas.model.OpenRequests
import com.ucc.reserveosas.model.RequestStats
import com.ucc.reserveosas.newrequest.PdfPicker
import com.ucc.reserveosas.newrequest.PickedPdf
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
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

    // Phase 2c: the website's list filters and stat tiles.
    /** The stat tile picked ("upcoming", "pending", "signing", "approved"); null = all. Replaces [status]. */
    var group by mutableStateOf<String?>(null)
        private set
    var dateFrom by mutableStateOf<String?>(null)
        private set
    var dateTo by mutableStateOf<String?>(null)
        private set
    /** Super Admin only. */
    var campus by mutableStateOf<Int?>(null)
        private set
    var stats by mutableStateOf<RequestStats?>(null)
        private set
    val hasFilters: Boolean get() = query.isNotBlank() || status != null || dateFrom != null || dateTo != null || campus != null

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
            when (val r = apiCall { requests(status, query.trim().ifEmpty { null }, 1, PER_PAGE, group, dateFrom, dateTo, campus) }) {
                is Outcome.Ok -> {
                    items = r.data.items.orEmpty()
                    stats = r.data.stats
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
            when (val r = apiCall { requests(status, query.trim().ifEmpty { null }, page + 1, PER_PAGE, group, dateFrom, dateTo, campus) }) {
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
        group = null   // A status replaces the tile, as on the website.
        reload()
    }

    /** A stat tile: filters by group (null = all). The website's tiles replace the Status choice. */
    fun filterByGroup(value: String?) {
        group = value
        if (value != null) status = null
        reload()
    }

    fun filterByDates(from: String?, to: String?) {
        dateFrom = from
        dateTo = to
        reload()
    }

    fun filterByCampus(value: String?) {
        campus = value?.toIntOrNull()
        reload()
    }

    /** The website's Reset button. */
    fun resetFilters() {
        query = ""; status = null; group = null; dateFrom = null; dateTo = null; campus = null
        reload()
    }

    // ---------- My Requests "Open requests" tab (Phase 2c) ----------
    var open by mutableStateOf<OpenRequests?>(null)
        private set
    var openLoading by mutableStateOf(false)
        private set
    var openError by mutableStateOf<String?>(null)
        private set
    /** Result of a Cancel / Withdraw on the list. */
    var listMessage by mutableStateOf<String?>(null)
        private set
    var listActionError by mutableStateOf<String?>(null)
        private set
    /** The row being cancelled or withdrawn ("cancel:<id>" / "withdraw:<id>"), for its spinner. */
    var listBusy by mutableStateOf<String?>(null)
        private set

    fun loadOpen() {
        if (openLoading) return
        openLoading = true
        viewModelScope.launch {
            when (val r = apiCall { openRequests() }) {
                is Outcome.Ok -> { open = r.data; openError = null }
                is Outcome.Fail -> openError = r.message
            }
            openLoading = false
        }
    }

    fun clearListMessages() {
        listMessage = null
        listActionError = null
    }

    /** Cancel from the list (the website's Cancel button on My Requests). */
    fun cancelFromList(requestId: Int) {
        if (listBusy != null) return
        listBusy = "cancel:$requestId"
        clearListMessages()
        viewModelScope.launch {
            when (val r = apiCall { cancelRequest(IdBody(requestId)) }) {
                is Outcome.Ok -> listMessage = "The request was cancelled." +
                    if (r.data.closed_pending_reschedule == true) " Its pending reschedule request was closed too." else ""
                is Outcome.Fail -> listActionError = r.message
            }
            listBusy = null
            stale = true
            if (detailId == requestId) detail = null   // Its details changed: load them again when opened.
            loadOpen()
        }
    }

    /** Withdraw a pending reschedule request from the list; the activity keeps its schedule. */
    fun withdrawFromList(requestId: Int, rescheduleId: Int) {
        if (listBusy != null) return
        listBusy = "withdraw:$rescheduleId"
        clearListMessages()
        viewModelScope.launch {
            when (val r = apiCall { withdrawReschedule(IdBody(rescheduleId)) }) {
                is Outcome.Ok -> listMessage = "Your reschedule request was withdrawn. The activity keeps its current schedule."
                is Outcome.Fail -> listActionError = r.message
            }
            listBusy = null
            stale = true
            if (detailId == requestId) detail = null
            loadOpen()
        }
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
    /** [force] reloads even if this request is already loaded (e.g. after resubmitting it). */
    fun openDetail(id: Int, message: String? = null, force: Boolean = false) {
        if (!force && detailId == id && (detail != null || detailLoading)) return
        if (detailId != id) {
            detail = null
            signedPdf?.file?.delete()
            signedPdf = null
            signedAgree = false
        }
        detailId = id
        actionMessage = message
        actionError = null
        loadDetail(pull = detail != null)
    }

    fun reloadDetail() = loadDetail(pull = true)

    /**
     * Opens a request by its reference code (from a notification). Calls [onFound] with its id once
     * loaded, so the details screen shows it without loading it again; [onError] if it can't be opened.
     */
    fun openDetailByRef(ref: String, onFound: (Int) -> Unit, onError: (String) -> Unit) {
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            when (val r = apiCall { requestByRef(ref) }) {
                is Outcome.Ok -> {
                    if (detailId != r.data.id) {
                        signedPdf?.file?.delete()
                        signedPdf = null
                        signedAgree = false
                    }
                    detailId = r.data.id
                    detail = r.data
                    detailError = null
                    actionMessage = null
                    actionError = null
                    onFound(r.data.id)
                }
                is Outcome.Fail -> onError(r.message)
            }
        }
    }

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

    // ---------- Requester actions (screen 4) ----------
    /** Which action is running: "cancel", "form", "signed" or "withdraw" (to show its spinner). */
    var actionBusy by mutableStateOf<String?>(null)
        private set
    /** The scan of the wet-signed form chosen for upload, and the Terms checkbox for it. */
    var signedPdf by mutableStateOf<PickedPdf?>(null)
        private set
    var signedAgree by mutableStateOf(false)
    /** Largest PDF accepted (MB); the server checks again with its own setting. */
    var maxUploadMb = 10

    private fun runAction(name: String, block: suspend () -> Unit) {
        if (actionBusy != null) return
        actionBusy = name
        actionMessage = null
        actionError = null
        viewModelScope.launch {
            try {
                block()
            } finally {
                actionBusy = null
            }
        }
    }

    /** After an action: show [message], reload the details and (later) the list. */
    private fun actionDone(message: String) {
        actionMessage = message
        stale = true
        loadDetail(pull = true)
    }

    private fun actionFailed(r: Outcome.Fail) {
        actionError = r.message
        if (r.status == 409) loadDetail(pull = true)   // The status changed meanwhile: show the current one.
    }

    /** The requester cancels their own request (POST requests/cancel). */
    fun cancelRequest() {
        val id = detailId ?: return
        runAction("cancel") {
            when (val r = apiCall { cancelRequest(IdBody(id)) }) {
                is Outcome.Ok -> actionDone(
                    "The request was cancelled." +
                        if (r.data.closed_pending_reschedule == true) " Its pending reschedule request was closed too." else ""
                )
                is Outcome.Fail -> actionFailed(r)
            }
        }
    }

    /** Downloads the printable request form (to print and wet-sign); [onReady] opens it. */
    fun downloadRequestForm(onReady: (java.io.File) -> Unit) {
        val id = detailId ?: return
        runAction("form") {
            when (val r = DocumentFiles.downloadRequestForm(getApplication<Application>(), id)) {
                is DocumentFiles.Result.Saved -> onReady(r.file)
                is DocumentFiles.Result.Failed -> actionError = r.message
            }
        }
    }

    fun pickSignedForm(uri: Uri) {
        actionError = null
        viewModelScope.launch {
            when (val r = PdfPicker.copy(getApplication<Application>(), uri, "signed_form", "Signed request form", maxUploadMb)) {
                is PdfPicker.Result.Ok -> signedPdf = r.pdf
                is PdfPicker.Result.Failed -> actionError = r.message
            }
        }
    }

    fun removeSignedForm() {
        signedPdf?.file?.delete()
        signedPdf = null
    }

    /** POST requests/signed-form: the scan of the wet-signed form (replaces an earlier one until OSAS accepts it). */
    fun uploadSignedForm() {
        val id = detailId ?: return
        val pdf = signedPdf
        if (pdf == null) {
            actionError = "Please choose the scanned PDF of the signed request form."
            return
        }
        if (!signedAgree) {
            actionError = "Please read and agree to the Terms of Agreement before uploading."
            return
        }
        runAction("signed") {
            val text = "text/plain".toMediaType()
            val fields = mapOf(
                "request_id" to id.toString().toRequestBody(text),
                "agree_terms" to "1".toRequestBody(text),
            )
            val file = MultipartBody.Part.createFormData("signed_form", pdf.name, pdf.file.asRequestBody("application/pdf".toMediaType()))
            when (val r = apiCall { uploadSignedForm(fields, listOf(file)) }) {
                is Outcome.Ok -> {
                    removeSignedForm()
                    signedAgree = false
                    actionDone(r.data.message ?: "The signed form was uploaded. OSAS will check it.")
                }
                is Outcome.Fail -> actionFailed(r)
            }
        }
    }

    /** Withdraws this request's pending reschedule (POST reschedules/withdraw). */
    fun withdrawReschedule(rescheduleId: Int) {
        runAction("withdraw") {
            when (val r = apiCall { withdrawReschedule(IdBody(rescheduleId)) }) {
                is Outcome.Ok -> actionDone("Your reschedule request was withdrawn. The activity keeps its current schedule.")
                is Outcome.Fail -> {
                    actionError = r.message
                    loadDetail(pull = true)
                }
            }
        }
    }

    // ---------- OSAS review actions (screen 7); buttons follow `permissions` ----------

    /** Runs one review call and shows the website's message; the details reload either way. */
    private fun review(name: String, fallback: String, call: suspend () -> Outcome<MessageResult>) = runAction(name) {
        when (val r = call()) {
            is Outcome.Ok -> actionDone(r.data.message ?: fallback)
            is Outcome.Fail -> {
                actionError = r.message
                loadDetail(pull = true)
            }
        }
    }

    /** Ticks (or unticks) one attached PDF as valid. Only while submitted, only the latest file of an item. */
    fun verifyDocument(documentId: Int, verified: Boolean) =
        review("verify:$documentId", if (verified) "Marked as verified." else "Marked as not verified.") {
            apiCall { verifyDocument(VerifyDocumentBody(documentId, verified)) }
        }

    /** Pre-approves (every required PDF must be verified; the server re-checks date and venue). */
    fun preApprove() {
        val id = detailId ?: return
        review("decide", "The request was pre-approved.") { apiCall { decide(DecideBody(id, "pre_approved")) } }
    }

    fun decline(reason: String, details: String) {
        val id = detailId ?: return
        review("decide", "The request was declined.") {
            apiCall { decide(DecideBody(id, "declined", reason, details.trim().ifEmpty { null })) }
        }
    }

    /** Accepts the uploaded wet-signed scan: the activity is approved and its QR code issued. */
    fun acceptScan() {
        val id = detailId ?: return
        review("sign", "The signed form was accepted. The activity is approved.") { apiCall { acceptScan(RequestIdBody(id)) } }
    }

    /** Returns the scan as not acceptable; the requester gets a few more days for a new one. */
    fun returnScan(reason: String, details: String) {
        val id = detailId ?: return
        review("return", "The scan was returned to the requester.") {
            apiCall { returnScan(ReasonBody(id, reason, details.trim().ifEmpty { null })) }
        }
    }

    /** Withdraws a pre-approval (frees the venue). */
    fun revoke(reason: String, details: String) {
        val id = detailId ?: return
        review("revoke", "The pre-approval was revoked.") {
            apiCall { revoke(ReasonBody(id, reason, details.trim().ifEmpty { null })) }
        }
    }

    /** OSAS cancels an activity that hasn't ended. */
    fun officeCancel(category: String, reason: String) {
        val id = detailId ?: return
        review("office-cancel", "The activity was cancelled.") {
            apiCall { officeCancel(OfficeCancelBody(id, category, reason.trim())) }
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
        group = null; dateFrom = null; dateTo = null; campus = null; stats = null
        open = null; openLoading = false; openError = null; listMessage = null; listActionError = null; listBusy = null
        loading = false; refreshing = false; loadingMore = false; listError = null
        page = 0; totalPages = 1; loaded = false; stale = false
        detailId = null; detail = null; detailLoading = false; detailRefreshing = false; detailError = null
        actionMessage = null; actionError = null; downloadingId = null; endorsing = false
        actionBusy = null; signedPdf = null; signedAgree = false
        DocumentFiles.clear(getApplication<Application>())
    }

    private companion object {
        const val PER_PAGE = 20
    }
}
