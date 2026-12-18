package com.ucc.reserveosas.newrequest

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonObject
import com.ucc.reserveosas.Outcome
import com.ucc.reserveosas.apiCall
import com.ucc.reserveosas.model.ActivityTypeOption
import com.ucc.reserveosas.model.AdviserOption
import com.ucc.reserveosas.model.DraftDocument
import com.ucc.reserveosas.model.DraftSummary
import com.ucc.reserveosas.model.FormOptions
import com.ucc.reserveosas.model.IdBody
import com.ucc.reserveosas.model.RequiredDocument
import com.ucc.reserveosas.model.SubmitResult
import com.ucc.reserveosas.model.VenueOption
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.LocalDate
import java.time.LocalTime

/**
 * Screen 3: the New Request form (same fields and checks as the website's), its PDFs, and drafts.
 * The server checks everything again (lead time, holidays, venue clashes) and its message is shown as is.
 */
class NewRequestViewModel(app: Application) : AndroidViewModel(app) {

    // ---------- Form options (GET form-options), loaded once per sign-in ----------
    var options by mutableStateOf<FormOptions?>(null)
        private set
    var optionsError by mutableStateOf<String?>(null)
        private set
    private var optionsLoading = false

    fun loadOptions(force: Boolean = false) {
        if (optionsLoading || (options != null && !force)) return
        optionsLoading = true
        optionsError = null
        viewModelScope.launch {
            when (val r = apiCall { formOptions() }) {
                is Outcome.Ok -> {
                    options = r.data
                    if (!officeMode) r.data.locked_campus_id?.let { campusId = it }
                }
                is Outcome.Fail -> optionsError = r.message
            }
            optionsLoading = false
        }
    }

    // ---------- The form ----------
    var title by mutableStateOf("")
    var campusId by mutableStateOf<Int?>(null)
        private set
    var organizer by mutableStateOf("")
    var adviserName by mutableStateOf("")
    var adviserUserId by mutableStateOf<Int?>(null)
    var venue by mutableStateOf("")
    var funds by mutableStateOf("")
    var description by mutableStateOf("")
    /** A type name from the list, [OTHER_TYPE], or "" (none chosen yet). */
    var activityType by mutableStateOf("")
    var otherType by mutableStateOf("")
    /** YYYY-MM-DD, or "". */
    var date by mutableStateOf("")
    var endDate by mutableStateOf("")
    /** HH:MM (24-hour), in 15-minute steps. */
    var startTime by mutableStateOf("08:00")
    var endTime by mutableStateOf("10:00")
    var participants by mutableStateOf("")
    var offCampus by mutableStateOf(false)
        private set
    var agreeTerms by mutableStateOf(false)

    /** PDFs chosen on this phone, by document key. */
    val picked = mutableStateMapOf<String, PickedPdf>()
    /** PDFs already saved in the open draft, by document key (they count as attached). */
    val draftDocs = mutableStateMapOf<String, DraftDocument>()

    var draftId by mutableStateOf<Int?>(null)
        private set
    /** Set when editing a declined request to resubmit it (POST requests/resubmit). */
    var resubmitId by mutableStateOf<Int?>(null)
        private set
    var resubmitReference by mutableStateOf<String?>(null)
        private set
    /**
     * OSAS files for an organizer (screen 7b, POST review/office-requests): no lead time, no drafts,
     * no adviser account; saved as pre-approved. [officeCampusId] locks staff to their own campus.
     */
    var officeMode by mutableStateOf(false)
        private set
    private var officeCampusId: Int? = null
    var formLoading by mutableStateOf(false)
        private set
    var submitting by mutableStateOf(false)
        private set
    var savingDraft by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var notice by mutableStateOf<String?>(null)
        private set
    /** Set when the request was filed: the screen moves to its details. */
    var submitted by mutableStateOf<SubmitResult?>(null)
        private set

    val busy: Boolean get() = submitting || savingDraft || formLoading

    /** Which form is open ("new" or "draft:5"), so rotation doesn't reload it. */
    private var openedKey: String? = null

    /** Opens an empty form, or the saved draft [id]. Unsent work on a new form is kept until submitted. */
    fun open(id: Int?) {
        val key = if (id == null) "new" else "draft:$id"
        loadOptions()
        if (openedKey == key) return
        openedKey = key
        clearForm()
        if (id != null) loadDraft(id)
    }

    /** Opens an empty form for OSAS to file a request for an organizer; [lockedCampusId] for staff, null for the Super Admin. */
    fun openOffice(lockedCampusId: Int?) {
        loadOptions()
        if (openedKey == "office") return
        openedKey = "office"
        clearForm()
        officeMode = true
        officeCampusId = lockedCampusId
        campusId = lockedCampusId
    }

    /** True when the campus can't be changed (requesters other than advisers, and OSAS staff filing). */
    val campusLocked: Boolean get() = if (officeMode) officeCampusId != null else options?.locked_campus_id != null

    /** Opens the declined request [id] in the form, to fix and resubmit it. */
    fun openResubmit(id: Int) {
        val key = "resubmit:$id"
        loadOptions()
        if (openedKey == key) return
        openedKey = key
        clearForm()
        resubmitId = id
        formLoading = true
        viewModelScope.launch {
            when (val r = apiCall { request(id) }) {
                is Outcome.Ok -> {
                    val form = r.data.editForm
                    if (form == null) {
                        error = "This request can no longer be edited (it is not declined any more)."
                    } else {
                        resubmitReference = r.data.reference_code
                        fillFields(form)
                        // The PDFs already attached count; choosing a new one replaces that item.
                        r.data.documents.orEmpty().forEach { d ->
                            val type = d.type ?: return@forEach
                            if (type != "signed_form") draftDocs[type] = DraftDocument(type, d.label, d.file_name, d.size_kb)
                        }
                    }
                }
                is Outcome.Fail -> { error = r.message; openedKey = null }
            }
            formLoading = false
        }
    }

    private fun clearForm() {
        title = ""; organizer = ""; adviserName = ""; adviserUserId = null; venue = ""; funds = ""
        description = ""; activityType = ""; otherType = ""; date = ""; endDate = ""
        startTime = "08:00"; endTime = "10:00"; participants = ""; offCampus = false; agreeTerms = false
        campusId = options?.locked_campus_id
        picked.clear(); draftDocs.clear(); draftId = null; resubmitId = null; resubmitReference = null
        officeMode = false; officeCampusId = null
        error = null; notice = null; submitted = null
        PdfPicker.clear(getApplication<Application>())
    }

    private fun loadDraft(id: Int) {
        formLoading = true
        viewModelScope.launch {
            when (val r = apiCall { draft(id) }) {
                is Outcome.Ok -> fillFromDraft(r.data)
                is Outcome.Fail -> { error = r.message; openedKey = null }
            }
            formLoading = false
        }
    }

    private fun fillFromDraft(d: DraftSummary) {
        draftId = d.id
        fillFields(d.formObject ?: JsonObject())
        draftDocs.clear()
        d.documents.orEmpty().forEach { draftDocs[it.type] = it }
    }

    /** Fills the form from saved fields named as in POST requests (a draft's `form`, a request's `edit_form`). */
    private fun fillFields(f: JsonObject) {
        fun s(k: String): String = f.get(k)?.takeIf { !it.isJsonNull }?.let { runCatching { it.asString }.getOrNull() } ?: ""
        title = s("activity_title")
        organizer = s("organizer_name")
        adviserName = s("adviser_name")
        adviserUserId = s("adviser_user_id").toIntOrNull()?.takeIf { it > 0 }
        venue = s("venue")
        funds = s("source_of_funds")
        description = s("activity_description")
        activityType = s("activity_type")
        otherType = s("activity_type_other")
        date = s("activity_date")
        endDate = s("end_date")
        s("start_time").takeIf { it.length >= 5 }?.let { startTime = it.take(5) }
        s("end_time").takeIf { it.length >= 5 }?.let { endTime = it.take(5) }
        participants = s("expected_participants").takeIf { it != "0" } ?: ""
        offCampus = s("is_off_campus") == "1"
        campusId = options?.locked_campus_id ?: s("campus_id").toIntOrNull()?.takeIf { it > 0 }
    }

    // ---------- Derived values for the screen ----------
    val activityTypes: List<ActivityTypeOption> get() = options?.activity_types.orEmpty()

    val venues: List<VenueOption> get() = campusId?.let { options?.venues_by_campus?.get(it.toString()) }.orEmpty()

    /** Adviser accounts of the chosen campus (the server only accepts those). */
    val advisers: List<AdviserOption>
        get() = if (officeMode) emptyList() else options?.advisers.orEmpty().filter { it.campus_id == campusId }

    /** The PDF slots for the current on/off-campus choice. */
    val requiredDocuments: List<RequiredDocument>
        get() = (if (offCampus) options?.required_documents?.off_campus else options?.required_documents?.on_campus).orEmpty()

    val maxMb: Int get() = options?.rules?.document_max_size_mb ?: 10

    val isOtherType: Boolean get() = activityType == OTHER_TYPE

    /** End date: required for multi-day types, optional for "Other", hidden otherwise. */
    val endDateRequired: Boolean get() = activityTypes.firstOrNull { it.name == activityType }?.needs_end_date == true
    val showEndDate: Boolean get() = endDateRequired || isOtherType

    val leadDays: Int
        get() = if (offCampus) options?.rules?.lead_time_off_campus_days ?: 30 else options?.rules?.lead_time_on_campus_days ?: 14

    /** The dates the picker allows: from the lead time to the furthest month ahead. */
    val earliestDate: LocalDate get() = if (officeMode) LocalDate.now() else LocalDate.now().plusDays(leadDays.toLong())
    val latestDate: LocalDate get() = LocalDate.now().plusMonths((options?.rules?.max_advance_months ?: 12).toLong())

    fun selectCampus(id: Int) {
        if (campusLocked) return
        campusId = id
        if (adviserUserId != null && advisers.none { it.id == adviserUserId }) adviserUserId = null
    }

    fun setOffCampusChoice(value: Boolean) {
        offCampus = value
        notice = when {
            !value -> null
            officeMode -> "Off-campus activities need ${requiredDocuments.size} attachments."
            else -> "Off-campus activities need $leadDays days' notice and ${requiredDocuments.size} attachments."
        }
    }

    fun selectType(name: String) {
        activityType = name
        if (!showEndDate) endDate = ""
    }

    // ---------- PDFs ----------
    fun pickPdf(doc: RequiredDocument, uri: Uri) {
        error = null
        viewModelScope.launch {
            when (val r = PdfPicker.copy(getApplication<Application>(), uri, doc.key, doc.label ?: doc.key, maxMb)) {
                is PdfPicker.Result.Ok -> picked[doc.key] = r.pdf
                is PdfPicker.Result.Failed -> error = r.message
            }
        }
    }

    fun removePicked(key: String) {
        picked.remove(key)?.file?.delete()
    }

    // ---------- Submit ----------
    /** Checks the form like the website does before sending; returns the first problem. */
    private fun check(): String? {
        val o = options ?: return "The form is still loading."
        val missing = requiredDocuments.filter { it.key !in picked && it.key !in draftDocs }.map { it.label ?: it.key }
        val start = runCatching { LocalTime.parse(startTime) }.getOrNull()
        val end = runCatching { LocalTime.parse(endTime) }.getOrNull()
        return when {
            title.isBlank() || title.trim().length > 200 -> "Activity title is required (200 characters or fewer)."
            campusId == null || o.campuses.orEmpty().none { it.id == campusId } -> "Please select a valid campus."
            organizer.isBlank() -> "Organization / class is required (150 characters or fewer)."
            venue.isBlank() -> "Venue is required (150 characters or fewer)."
            activityType.isBlank() -> "Please choose an activity type from the list."
            isOtherType && otherType.isBlank() -> "Please specify the activity type (50 characters or fewer)."
            date.isBlank() -> "Please pick a valid date from the calendar."
            endDateRequired && endDate.isBlank() -> "Please provide an end date for this activity type."
            endDate.isNotBlank() && endDate < date -> "End date cannot be before the start date."
            start == null || end == null -> "Please enter a valid start and end time."
            !end.isAfter(start) -> "End time must be after start time."
            (participants.toIntOrNull() ?: 0) < 1 -> "Expected participants must be at least 1."
            missing.isNotEmpty() -> "Please attach a scanned PDF for: ${missing.joinToString(", ")}."
            !agreeTerms -> "Please read and agree to the Terms of Agreement."
            else -> null
        }
    }

    /**
     * Phase 2d: checks the form before the website's "Review your request" dialog opens.
     * Returns true when it's complete; otherwise shows the first problem.
     */
    fun checkForReview(): Boolean {
        val problem = check()
        error = problem
        return problem == null
    }

    /** Off-campus-only slots get the website's "Off-campus" tag. */
    fun isOffCampusDocument(key: String): Boolean = options?.required_documents?.on_campus.orEmpty().none { it.key == key }

    /** Files the request (or resubmits the declined one); [onDone] gets its id and a message to show. */
    fun submit(onDone: (requestId: Int, message: String) -> Unit) {
        if (busy) return
        val problem = check()
        if (problem != null) {
            error = problem
            return
        }
        submitting = true
        error = null
        viewModelScope.launch {
            val fields = formFields(forDraft = false)
            val resubmitting = resubmitId
            val done: Pair<Int, String>? = if (officeMode) {
                when (val r = apiCall { officeRequest(fields, fileParts()) }) {
                    is Outcome.Ok -> {
                        val id = r.data.request_id
                        if (id == null) { error = r.data.message ?: "The request was filed."; null }
                        else id to (r.data.message ?: "Request ${r.data.reference_code ?: ""} was filed as pre-approved.")
                    }
                    is Outcome.Fail -> { error = r.message; null }
                }
            } else if (resubmitting != null) {
                when (val r = apiCall { resubmitRequest(fields, fileParts()) }) {
                    is Outcome.Ok -> resubmitting to (r.data.message ?: "Your request was sent for review again.")
                    is Outcome.Fail -> { error = r.message; null }
                }
            } else {
                when (val r = apiCall { submitRequest(fields, fileParts()) }) {
                    is Outcome.Ok -> {
                        submitted = r.data
                        r.data.request_id to "Request ${r.data.reference_code ?: ""} was submitted. " +
                            "OSAS will review its documents; you'll get a notification."
                    }
                    is Outcome.Fail -> { error = r.message; null }
                }
            }
            if (done != null) {
                openedKey = null   // The next New Request starts empty.
                picked.clear()
                PdfPicker.clear(getApplication<Application>())
                onDone(done.first, done.second)
            }
            submitting = false
        }
    }

    /** Saves everything as a draft without checks (website: "Save as draft"). */
    fun saveDraft() {
        if (busy) return
        savingDraft = true
        error = null
        notice = null
        viewModelScope.launch {
            when (val r = apiCall { saveDraft(formFields(forDraft = true), fileParts()) }) {
                is Outcome.Ok -> {
                    // Later saves update this draft. openedKey stays as it was, so rotating the phone
                    // (which opens the same screen again) keeps the form as it is.
                    draftId = r.data.id
                    picked.clear()   // They now live in the draft.
                    PdfPicker.clear(getApplication<Application>())
                    draftDocs.clear()
                    r.data.documents.orEmpty().forEach { draftDocs[it.type] = it }
                    notice = listOfNotNull("Draft saved. Finish it later from Drafts, here or on the website.", r.data.file_warning)
                        .joinToString(" ")
                    draftsStale = true
                }
                is Outcome.Fail -> error = r.message
            }
            savingDraft = false
        }
    }

    private fun formFields(forDraft: Boolean): Map<String, RequestBody> {
        val values = linkedMapOf(
            "activity_title" to title.trim(),
            "campus_id" to (campusId?.toString() ?: ""),
            "organizer_name" to organizer.trim(),
            "adviser_name" to adviserName.trim(),
            "adviser_user_id" to (adviserUserId?.toString() ?: ""),
            "venue" to venue.trim(),
            "source_of_funds" to funds.trim(),
            "activity_description" to description.trim(),
            "activity_type" to activityType,
            "activity_type_other" to if (isOtherType) otherType.trim() else "",
            "activity_date" to date,
            "end_date" to if (showEndDate) endDate else "",
            "start_time" to startTime,
            "end_time" to endTime,
            "expected_participants" to participants.trim(),
        )
        if (offCampus) values["is_off_campus"] = "1"
        if (!forDraft) values["agree_terms"] = "1"
        draftId?.let { values["draft_id"] = it.toString() }
        resubmitId?.let { values["request_id"] = it.toString() }
        // A draft saves the whole form (empty fields too); a request sends only what is filled in.
        return values.filterValues { forDraft || it.isNotEmpty() }
            .mapValues { (_, v) -> v.toRequestBody(TEXT) }
    }

    private fun fileParts(): List<MultipartBody.Part> =
        requiredDocuments.mapNotNull { doc ->
            picked[doc.key]?.let { pdf ->
                MultipartBody.Part.createFormData("documents[${doc.key}]", pdf.name, pdf.file.asRequestBody(PDF))
            }
        }

    fun clearMessages() {
        error = null
        notice = null
    }

    // ---------- Drafts list (GET drafts) ----------
    var drafts by mutableStateOf<List<DraftSummary>>(emptyList())
        private set
    var draftsMax by mutableStateOf(20)
        private set
    var draftsLoading by mutableStateOf(false)
        private set
    var draftsError by mutableStateOf<String?>(null)
        private set
    var deletingDraftId by mutableStateOf<Int?>(null)
        private set
    private var draftsLoaded = false
    private var draftsStale = false

    fun openDrafts() {
        if (!draftsLoaded || draftsStale) loadDrafts()
    }

    fun loadDrafts() {
        if (draftsLoading) return
        draftsLoading = true
        draftsError = null
        draftsStale = false
        viewModelScope.launch {
            when (val r = apiCall { drafts() }) {
                is Outcome.Ok -> {
                    drafts = r.data.items.orEmpty()
                    draftsMax = r.data.max ?: 20
                    draftsLoaded = true
                }
                is Outcome.Fail -> draftsError = r.message
            }
            draftsLoading = false
        }
    }

    fun deleteDraft(id: Int) {
        if (deletingDraftId != null) return
        deletingDraftId = id
        draftsError = null
        viewModelScope.launch {
            when (val r = apiCall { deleteDraft(IdBody(id)) }) {
                is Outcome.Ok -> {
                    drafts = drafts.filterNot { it.id == id }
                    if (draftId == id) openedKey = null
                }
                is Outcome.Fail -> {
                    draftsError = r.message
                    if (r.status == 404) loadDrafts()
                }
            }
            deletingDraftId = null
        }
    }

    /** After a request is filed from a draft, the server deletes the draft. */
    fun markDraftsStale() {
        draftsStale = true
    }

    /** On sign-out: forget everything. */
    fun reset() {
        options = null; optionsError = null; openedKey = null
        clearForm()
        drafts = emptyList(); draftsLoaded = false; draftsStale = false; draftsError = null
    }

    companion object {
        const val OTHER_TYPE = "__other__"
        private val TEXT = "text/plain".toMediaType()
        private val PDF = "application/pdf".toMediaType()
    }
}
