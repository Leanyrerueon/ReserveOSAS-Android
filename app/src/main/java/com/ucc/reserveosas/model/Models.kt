package com.ucc.reserveosas.model

// JSON shapes of the API (htdocs/docs/API.md in the website repository).
// Field names match the JSON keys exactly, so Gson needs no annotations.
// Anything the API may leave out is nullable, so a missing key never crashes the app.

/** Every answer: {"ok": true, "data": {...}} or {"ok": false, "error": {"code", "message"}}. */
data class ApiResult<T>(val ok: Boolean, val data: T?, val error: ApiError?)

data class ApiError(val code: String?, val message: String?, val retry_after: Int?)

/** The signed-in user: from auth/login (`user`) and from GET me (which adds the unread counts). */
data class User(
    val id: Int,
    val email: String,
    val full_name: String,
    val first_name: String?,
    val middle_name: String?,
    val last_name: String?,
    val role: String,
    val role_label: String?,
    val is_reviewer: Boolean,
    val campus_id: Int?,
    val campus_name: String?,
    val photo_url: String?,
    val must_change_password: Boolean,
    val unread_notifications: Int?,
    val unread_notices: Int?,
)

data class LoginBody(val email: String, val password: String, val device_name: String)

data class LoginData(
    val token: String,
    val token_type: String?,
    val expires_in_days: Int?,
    val must_change_password: Boolean,
    val user: User,
)

data class ChangePasswordBody(val current_password: String, val new_password: String)

/** auth/change-password answers with a NEW token (every other device is signed out). */
data class TokenData(val token: String, val token_type: String?, val expires_in_days: Int?)

data class SignedOut(val signed_out: Boolean?)

// ---- Requests (screen 2): GET requests, GET requests/show, POST requests/endorse ----

/** GET requests: one page of the list. */
data class RequestPage(
    val items: List<RequestSummary>?,
    val page: Int,
    val per_page: Int,
    val total: Int,
    val total_pages: Int,
)

/** One row of the list (also the first fields of RequestDetail). */
data class RequestSummary(
    val id: Int,
    val reference_code: String?,
    val title: String?,
    val type: String?,
    val status: String,
    val status_label: String?,
    val campus_name: String?,
    val venue: String?,
    val is_off_campus: Boolean?,
    val activity_date: String?,
    val end_date: String?,
    val start_time: String?,
    val end_time: String?,
    val expected_participants: Int?,
    val organization: String?,
    val submitted_by_name: String?,
    val submission_date: String?,
    val has_pending_reschedule: Boolean?,
)

/** GET requests/show: one request with everything the details page shows. */
data class RequestDetail(
    val id: Int,
    val reference_code: String?,
    val title: String?,
    val type: String?,
    val status: String,
    val status_label: String?,
    val campus_name: String?,
    val venue: String?,
    val is_off_campus: Boolean?,
    val activity_date: String?,
    val end_date: String?,
    val start_time: String?,
    val end_time: String?,
    val expected_participants: Int?,
    val organization: String?,
    val submitted_by_name: String?,
    val submission_date: String?,
    val has_pending_reschedule: Boolean?,
    val description: String?,
    val adviser_name: String?,
    val adviser_account: AdviserAccount?,
    val endorsement: Endorsement?,
    val source_of_funds: String?,
    val submitted_by_email: String?,
    val signature_due_date: String?,
    val pre_approved_at: String?,
    val signed_at: String?,
    val documents: List<RequestDocument>?,
    val history: List<HistoryEntry>?,
    val reschedules: List<RescheduleEntry>?,
    val qr: QrInfo?,
    val permissions: RequestPermissions?,
)

data class AdviserAccount(val id: Int, val full_name: String?)

data class Endorsement(val by: String?, val comments: String?, val at: String?)

data class RequestDocument(
    val id: Int,
    val type: String?,
    val label: String?,
    val file_name: String?,
    val size_kb: Int?,
    val verified: Boolean,
    val returned: Boolean,
    val return_reason: String?,
    val uploaded_at: String?,
    val download_url: String?,
)

/** One line of the review timeline. [action] keys: see RequestFormat.historyLabel. */
data class HistoryEntry(
    val action: String?,
    val by: String?,
    val by_role: String?,
    val comments: String?,
    val at: String?,
)

/** A reschedule request, as stored (times are HH:MM:SS; status pending, approved or rejected). */
data class RescheduleEntry(
    val reschedule_id: Int?,
    val new_date: String?,
    val new_end_date: String?,
    val new_start_time: String?,
    val new_end_time: String?,
    val reason: String?,
    val reason_details: String?,
    val status: String?,
    val decision_reason: String?,
    val decision_details: String?,
    val submission_date: String?,
)

data class QrInfo(
    val code: String?,
    val verify_url: String?,
    val image_url: String?,
    val expiration_date: String?,
    val active: Boolean,
)

/** What this user may do with the request: show a button only when its flag is true. */
data class RequestPermissions(
    val resubmit: Boolean,
    val cancel: Boolean,
    val endorse: Boolean,
    val upload_signed_form: Boolean,
    val reschedule: Boolean,
    val review_documents: Boolean,
    val pre_approve: Boolean,
    val decline: Boolean,
    val accept_scan: Boolean,
    val return_scan: Boolean,
    val revoke: Boolean,
    val office_cancel: Boolean,
)

data class EndorseBody(val id: Int, val comments: String?)

data class EndorseResult(val id: Int, val endorsed: Boolean?, val message: String?)
