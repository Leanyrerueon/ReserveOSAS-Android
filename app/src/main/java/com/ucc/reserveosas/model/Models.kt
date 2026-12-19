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
    /** The website's stat tiles for the current filters (Phase 2c). */
    val stats: RequestStats?,
)

data class RequestStats(val total: Int?, val upcoming: Int?, val pending: Int?, val signing: Int?, val approved: Int?)

/** GET requests/open: the website's My Requests "Open requests" tab (Phase 2c). */
data class OpenRequests(
    val pending: List<OpenRow>?,
    val active: List<OpenRow>?,
    val open_count: Int?,
    val reschedulable: Int?,
)

data class OpenRow(
    val row_type: String,          // "request" or "reschedule"
    val reschedule_id: Int?,
    val id: Int,
    val reference_code: String?,
    val title: String?,
    val activity_date: String?,
    val end_date: String?,
    val new_date: String?,
    val status: String,
    val status_label: String?,
    val signature_due_date: String?,
    val has_pending_reschedule: Boolean?,
)

data class RequirementItem(val key: String, val label: String?)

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
    val signature_due_date: String? = null,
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
    // Phase 2c: the rest of the website's Details card and the attachment checklist.
    val created_at: String?,
    val review_date: String?,
    val pre_approved_by_name: String?,
    val signed_by_name: String?,
    val office_created: Boolean?,
    val cancel_category: String?,
    val requirements: List<RequirementItem>?,
    /**
     * The requester's declined request: its fields by their POST requests names (to resubmit); else JSON null.
     * Typed JsonElement, not JsonObject: Gson turns a JSON null into JsonNull, which a JsonObject field
     * can't hold (the whole answer would fail to parse). Use [editForm].
     */
    val edit_form: com.google.gson.JsonElement?,
    val permissions: RequestPermissions?,
) {
    val editForm: com.google.gson.JsonObject? get() = edit_form?.takeIf { it.isJsonObject }?.asJsonObject
}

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

// ---- New request and drafts (screen 3): GET form-options, POST requests, drafts ----

/** GET form-options: everything the New Request form needs. */
data class FormOptions(
    val campuses: List<CampusOption>?,
    val locked_campus_id: Int?,
    val activity_types: List<ActivityTypeOption>?,
    val other_type_allowed: Boolean?,
    /** Campus id (as text) → that campus's venues. */
    val venues_by_campus: Map<String, List<VenueOption>>?,
    val advisers: List<AdviserOption>?,
    val required_documents: RequiredDocuments?,
    val rules: FormRules?,
)

data class CampusOption(val id: Int, val name: String?, val code: String?)

data class ActivityTypeOption(val name: String, val category: String?, val needs_end_date: Boolean)

data class VenueOption(val name: String, val capacity: Int?)

data class AdviserOption(val id: Int, val full_name: String?, val campus_id: Int?)

data class RequiredDocuments(val on_campus: List<RequiredDocument>?, val off_campus: List<RequiredDocument>?)

/** One PDF slot; [key] goes in `documents[<key>]`. */
data class RequiredDocument(val key: String, val label: String?, val field: String?)

data class FormRules(
    val lead_time_on_campus_days: Int?,
    val lead_time_off_campus_days: Int?,
    val max_advance_months: Int?,
    val document_max_size_mb: Int?,
    val time_step_minutes: Int?,
    val terms_version: String?,
    val terms_title: String?,
    val terms: List<String>?,
)

/** POST requests: 201. */
data class SubmitResult(val request_id: Int, val reference_code: String?, val draft_deleted: Boolean?)

/** GET drafts. */
data class DraftList(val items: List<DraftSummary>?, val max: Int?)

/** GET drafts (items), GET drafts/show and POST drafts (with [form]). */
data class DraftSummary(
    val id: Int,
    val title: String?,
    val updated_at: String?,
    val documents: List<DraftDocument>?,
    /** The saved fields by their POST requests names; values may be text or numbers. Use [formObject]. */
    val form: com.google.gson.JsonElement?,
    /** POST drafts only: a chosen PDF that was not kept (too big, not a PDF), or null. */
    val file_warning: String?,
) {
    val formObject: com.google.gson.JsonObject? get() = form?.takeIf { it.isJsonObject }?.asJsonObject
}

data class DraftDocument(val type: String, val label: String?, val name: String?, val size_kb: Int?)

data class IdBody(val id: Int)

data class Deleted(val id: Int?, val deleted: Boolean?)

// ---- Requester actions (screen 4): cancel, signed form, resubmit, reschedules ----

data class CancelResult(val id: Int?, val status: String?, val closed_pending_reschedule: Boolean?)

/** POST requests/signed-form and POST requests/resubmit: a [message] to show. */
data class ActionResult(
    val request_id: Int?,
    val document_id: Int?,
    val status: String?,
    val message: String?,
    /** POST review/office-requests only. */
    val reference_code: String? = null,
)

/** GET reschedules. */
data class RescheduleOverview(
    val eligible: List<EligibleActivity>?,
    val pending: List<PendingReschedule>?,
    val reasons: List<String>?,
    val other_reason: String?,
    val details_max: Int?,
    val max_reschedules: Int?,
)

/** An approved activity that can be moved now. If [is_multi_day], a new end date is required. */
data class EligibleActivity(
    val request_id: Int,
    val reference_code: String?,
    val title: String?,
    val venue: String?,
    val is_off_campus: Boolean?,
    val activity_date: String?,
    val end_date: String?,
    val start_time: String?,
    val end_time: String?,
    val is_multi_day: Boolean,
)

data class PendingReschedule(
    val id: Int,
    val request_id: Int,
    val reference_code: String?,
    val title: String?,
    val venue: String?,
    val current: Schedule?,
    val requested: Schedule?,
    val reason: String?,
    val reason_details: String?,
    val submission_date: String?,
)

data class Schedule(val date: String?, val end_date: String?, val start_time: String?, val end_time: String?)

/** POST reschedules. Null values are left out of the JSON. */
data class RescheduleBody(
    val request_id: Int,
    val new_date: String,
    val new_end_date: String?,
    val new_start_time: String,
    val new_end_time: String,
    val reason: String,
    val reason_details: String?,
)

data class RescheduleResult(val id: Int?, val request_id: Int?, val status: String?)

// ---- Notifications and notices (screen 5) ----

/** GET notifications. */
data class NotificationPage(
    val items: List<NotificationItem>?,
    val unread: Int?,
    val page: Int,
    val per_page: Int,
    val total: Int,
    val total_pages: Int,
)

data class NotificationItem(
    val id: Int,
    val title: String?,
    val message: String?,
    val is_read: Boolean,
    val created_at: String?,
)

/** GET notifications/bin: deleted notifications, kept for [bin_days]. */
data class NotificationBinPage(
    val items: List<BinItem>?,
    val bin_days: Int?,
    val page: Int,
    val per_page: Int,
    val total: Int,
    val total_pages: Int,
)

data class BinItem(
    val id: Int,
    val title: String?,
    val message: String?,
    val created_at: String?,
    val deleted_at: String?,
    val days_left: Int?,
)

/** {id} for one notification, {all: true} for all of them. Null values are left out of the JSON. */
data class NotificationTarget(val id: Int? = null, val all: Boolean? = null)

/** The counts every notification action returns. */
data class NotificationCounts(val unread: Int?, val in_bin: Int?, val bin_days: Int?)

data class NoticeList(val items: List<NoticeItem>?)

data class NoticeItem(
    val id: Int,
    val title: String?,
    val body: String?,
    val type: String?,
    val type_label: String?,
    val version_label: String?,
    val is_pinned: Boolean,
    val is_new: Boolean,
    val posted_by: String?,
    val created_at: String?,
)

// ---- QR check (screen 6): GET qr/verify, no sign-in needed ----

/** [status] is "Authorized", "Not Authorized" or "Expired"; [reason] explains the last two. */
data class QrResult(
    val status: String,
    val reason: String?,
    val reference_code: String?,
    val title: String?,
    val organization: String?,
    val campus_name: String?,
    val venue: String?,
    val activity_date: String?,
    val end_date: String?,
    val start_time: String?,
    val end_time: String?,
    val expiration_date: String?,
)

// ---- OSAS review (screen 7): queue, options, review actions, reschedule decisions ----

/** GET review/queue: one Manage Requests tab ("review" or "signing") and the counts for all tabs. */
data class ReviewQueue(val tab: String?, val items: List<QueueItem>?, val counts: QueueCounts?)

data class QueueCounts(val review: Int?, val signing: Int?, val reschedules: Int?)

/** A request in the queue: the list fields plus [documents] (review tab) or the signing fields (signing tab). */
data class QueueItem(
    val id: Int,
    val reference_code: String?,
    val title: String?,
    val type: String?,
    val status: String,
    val status_label: String?,
    val campus_name: String?,
    val venue: String?,
    val activity_date: String?,
    val end_date: String?,
    val start_time: String?,
    val end_time: String?,
    val organization: String?,
    val submitted_by_name: String?,
    val submission_date: String?,
    val documents: DocumentProgress?,
    val signature_due_date: String?,
    val overdue: Boolean?,
    val pre_approved_by: String?,
    val signed_form: SignedFormInfo?,
)

/** How far the document check is: counts, and the labels still missing or not yet verified. */
data class DocumentProgress(
    val required: Int?,
    val attached: Int?,
    val verified: Int?,
    val missing: List<String>?,
    val unverified: List<String>?,
)

data class SignedFormInfo(val document_id: Int?, val uploaded_at: String?, val returned: Boolean, val download_url: String?)

/** GET review/options: the fixed reason lists. "Others" ([other_reason]) needs details. */
data class ReviewOptions(
    val decline_reasons: List<String>?,
    val scan_return_reasons: List<String>?,
    val reschedule_reject_reasons: List<String>?,
    val cancel_categories: List<KeyLabel>?,
    val other_reason: String?,
    val details_max: Int?,
    val scan_return_grace_days: Int?,
    val campuses: List<CampusOption>?,
)

data class KeyLabel(val key: String, val label: String?)

/** GET review/reschedules (same shape as a requester's pending reschedules). */
data class ReviewReschedules(val items: List<PendingReschedule>?)

/** Every review action answers with the website's message. */
data class MessageResult(val message: String?)

// Bodies of the review actions (null values are left out of the JSON).
data class VerifyDocumentBody(val document_id: Int, val verified: Boolean)
data class DecideBody(val request_id: Int, val decision: String, val reason: String? = null, val reason_details: String? = null)
data class RequestIdBody(val request_id: Int)
data class ReasonBody(val request_id: Int, val reason: String, val reason_details: String?)
data class OfficeCancelBody(val request_id: Int, val cancel_category: String, val cancel_reason: String)
data class RescheduleDecisionBody(
    val reschedule_id: Int,
    val decision: String,
    val reject_reason: String? = null,
    val reject_details: String? = null,
)

// ---- OSAS bulk cancel (screen 7b): GET/POST review/bulk-cancel ----

/** The activities in [from]..[to] that can still be cancelled (at most 200; [truncated] if more). */
data class BulkPreview(val from: String?, val to: String?, val truncated: Boolean?, val items: List<BulkItem>?)

data class BulkItem(
    val id: Int,
    val reference_code: String?,
    val title: String?,
    val activity_date: String?,
    val end_date: String?,
    val status: String,
    val status_label: String?,
    val submitted_by_name: String?,
)

data class BulkCancelBody(
    val ids: List<Int>,
    val cancel_category: String,
    val cancel_reason: String,
    val from: String,
    val to: String,
    val campus_id: Int? = null,
)

/** [skipped]: activities that changed since the preview and were not cancelled. */
data class BulkCancelResult(val message: String?, val skipped: List<BulkSkipped>?)

data class BulkSkipped(val reference_code: String?, val title: String?, val reason: String?)

// ---- Reports (screen 8a): GET reports, GET reports/export ----

/** GET reports: the website's monthly report. */
data class MonthlyReport(
    val month: String?,
    val month_label: String?,
    val campus_id: Int?,
    val campus_name: String?,
    /** Status group key (approved, cancelled, pending…) → its counts, in the website's order. */
    val summary: Map<String, ReportRow>?,
    val totals: ReportCounts?,
    val approval_rate: ApprovalRate?,
    /**
     * Activity type → counts, busiest first (up to 8). JsonElement: PHP sends `[]` instead of `{}`
     * when the month is empty, which a Map field can't read. Use [topTypes].
     */
    val top_types: com.google.gson.JsonElement?,
    val activities: List<ReportActivity>?,
) {
    val topTypes: List<Pair<String, ReportCounts>>
        get() {
            val obj = top_types?.takeIf { it.isJsonObject }?.asJsonObject ?: return emptyList()
            return obj.entrySet().map { (name, v) ->
                val o = v.takeIf { it.isJsonObject }?.asJsonObject
                name to ReportCounts(
                    curricular = o?.get("curricular")?.asInt ?: 0,
                    non_academic = o?.get("non_academic")?.asInt ?: 0,
                    all = null,
                )
            }
        }
}

data class ReportRow(val label: String?, val curricular: Int, val non_academic: Int, val all: Int)

data class ReportCounts(val curricular: Int, val non_academic: Int, val all: Int?)

/** Percent of decided requests that were approved; null when nothing was decided. */
data class ApprovalRate(val curricular: Int?, val non_academic: Int?, val all: Int?)

/** One request of the month (database column names). [category] is curricular or non_academic. */
data class ReportActivity(
    val request_id: Int,
    val reference_code: String?,
    val activity_title: String?,
    val activity_type: String?,
    val activity_date: String?,
    val end_date: String?,
    val start_time: String?,
    val end_time: String?,
    val venue: String?,
    val is_off_campus: Boolean?,
    val status: String,
    val organization_name: String?,
    val campus_name: String?,
    val category: String?,
)

// ---- Super Admin: users (screen 8b) ----

/** GET admin/users: one page (25) of accounts, and the role list. */
data class AdminUserPage(
    val items: List<AdminUser>?,
    val page: Int,
    val per_page: Int,
    val total: Int,
    val total_pages: Int,
    val roles: List<KeyLabel>?,
)

data class AdminUser(
    val id: Int,
    val email: String,
    val full_name: String?,
    val first_name: String?,
    val middle_name: String?,
    val last_name: String?,
    val role: String,
    val role_label: String?,
    val campus_id: Int?,
    val campus_name: String?,
    val is_active: Boolean,
    val email_verified: Boolean?,
    val must_change_password: Boolean,
    val created_at: String?,
)

/** Create ([user_id] null) or update an account. campus_id null = no campus. */
data class UserBody(
    val user_id: Int?,
    val first_name: String,
    val middle_name: String,
    val last_name: String,
    val email: String,
    val role: String,
    val campus_id: Int?,
)

data class UserIdBody(val user_id: Int)

/** Every admin change answers with a message; creating a user or resetting a password adds the temporary password. */
data class AdminResult(val message: String?, val temporary_password: String?)

// ---- Super Admin: campuses, organizations, venues, activity types (screen 8c) ----
// Rows use the database column names. Usage maps are JsonElement: PHP sends `[]` instead of `{}` when empty.

data class AdminCampus(val campus_id: Int, val campus_name: String?, val campus_code: String?, val status: String?) {
    val active: Boolean get() = status != "inactive"
}

data class CampusList(val items: List<AdminCampus>?)

data class AdminOrganization(
    val organization_id: Int,
    val organization_name: String?,
    val organization_type: String?,
    val adviser_id: Int?,
    val adviser_name: String?,
    val status: String?,
) {
    val active: Boolean get() = status != "inactive"
}

data class OrganizationList(val items: List<AdminOrganization>?, val types: List<String>?, val advisers: List<AdviserOption>?)

data class AdminVenue(
    val venue_id: Int,
    val campus_id: Int,
    val campus_name: String?,
    val name: String,
    val capacity: Int?,
    val sort_order: Int?,
    val is_active: Boolean,
)

/** [ready] false = the venues table isn't in the database yet. [usage]: "campusId|lowercase name" → requests. */
data class VenueList(val ready: Boolean?, val items: List<AdminVenue>?, val usage: com.google.gson.JsonElement?)

data class AdminActivityType(
    val type_id: Int,
    val type_name: String,
    val category: String?,
    val needs_end_date: Boolean,
    val sort_order: Int?,
    val is_active: Boolean,
)

/** [usage]: type name → requests. [categories]: key → label. */
data class ActivityTypeList(
    val items: List<AdminActivityType>?,
    val usage: com.google.gson.JsonElement?,
    val categories: com.google.gson.JsonElement?,
)

/** Reads a `{ "name": number }` map that PHP may send as `[]` when it is empty. */
fun com.google.gson.JsonElement?.countMap(): Map<String, Int> {
    val o = this?.takeIf { it.isJsonObject }?.asJsonObject ?: return emptyMap()
    return o.entrySet().associate { (k, v) -> k to (runCatching { v.asInt }.getOrDefault(0)) }
}

/** Reads a `{ "key": "label" }` map that PHP may send as `[]` when it is empty. */
fun com.google.gson.JsonElement?.labelMap(): Map<String, String> {
    val o = this?.takeIf { it.isJsonObject }?.asJsonObject ?: return emptyMap()
    return o.entrySet().associate { (k, v) -> k to (runCatching { v.asString }.getOrDefault(k)) }
}

// ---- Super Admin: notices, holidays, settings, audit log (screen 8d) ----

data class AdminNotice(
    val notice_id: Int,
    val title: String?,
    val body: String?,
    val notice_type: String?,
    val audience: String?,
    val version_label: String?,
    val show_until: String?,
    val is_pinned: Boolean,
    val is_published: Boolean,
    val created_by_name: String?,
    val created_at: String?,
    val read_count: Int?,
)

/** [types] and [audiences]: key → label (JsonElement, see countMap/labelMap). */
data class AdminNoticeList(
    val items: List<AdminNotice>?,
    val types: com.google.gson.JsonElement?,
    val audiences: com.google.gson.JsonElement?,
)

data class AdminHoliday(
    val holiday_id: Int,
    val holiday_date: String?,
    val name: String?,
    val holiday_type: String?,
    /** "google" (from the feed) or "manual" (added by OSAS). */
    val source: String?,
    /** "0"/"1" as text (the API only turns is_… and needs_… columns into true/false). */
    val type_locked: String?,
    val is_hidden: Boolean,
    val created_by_name: String?,
) {
    val fromFeed: Boolean get() = source == "google"
}

data class HolidayList(
    val year: Int,
    val items: List<AdminHoliday>?,
    val types: com.google.gson.JsonElement?,
    val enabled: Boolean?,
    val feed_url: String?,
    val last_sync: String?,
    val last_error: String?,
)

/** Every setting is a whole number; the server checks its allowed range. */
data class AdminSetting(val setting_key: String, val setting_value: String?, val label: String?, val description: String?)

data class SettingList(val items: List<AdminSetting>?)

data class AuditEntry(
    val audit_id: Int,
    val user_id: Int?,
    val action: String?,
    val details: String?,
    val related_request_id: Int?,
    val ip_address: String?,
    val created_at: String?,
    val full_name: String?,
    val email: String?,
)

data class AuditPage(
    val items: List<AuditEntry>?,
    val actions: List<String>?,
    val page: Int,
    val per_page: Int,
    val total: Int,
    val total_pages: Int,
)

// ---- Calendar and profile (screen 9) ----

/**
 * One activity on GET calendar/events (the website's own format: `{success, events, holidays}`).
 * OSAS also get [expected_participants], [organization_name] and [submitted_by_name].
 */
data class CalendarEvent(
    val id: Int,
    val reference_code: String?,
    val title: String?,
    val activity_type: String?,
    val start_time: String?,
    val end_time: String?,
    val status: String,
    val status_label: String?,
    val is_tentative: Boolean?,
    val end_date: String?,
    val campus_id: Int?,
    val campus_name: String?,
    val venue: String?,
    val expected_participants: Int?,
    val organization_name: String?,
    val submitted_by_name: String?,
)

/** A holiday or closed date; [blocking] ones (regular holidays, OSAS closures) refuse requests. */
data class CalendarHoliday(val name: String?, val type: String?, val label: String?, val blocking: Boolean)

data class ProfileNameBody(val first_name: String, val middle_name: String, val last_name: String)

data class ProfileEmailBody(val email: String, val current_password: String)

// ---- Push notifications (screen 10) ----

/** POST devices/register: this phone's Firebase token, tied on the server to the current sign-in. */
data class DeviceBody(val token: String, val platform: String = "android", val device_name: String? = null)

data class DeviceTokenBody(val token: String)

data class DeviceResult(val registered: Boolean?, val removed: Boolean?)

// ---- Dashboard (Phase 2b): GET dashboard, the website's Dashboard page ----

data class Dashboard(
    val side: String,                       // "requester" or "osas"
    val stats: DashboardStats,
    val campuses: List<DashboardCampus>?,   // Super Admin only
    val recent_campus: Int?,
    val recent: List<DashboardRecent>?,
    val recent_reschedules: List<DashboardReschedule>?,
)

data class DashboardStats(
    // Requesters
    val upcoming: Int?,
    // Both (requesters: their own; OSAS: awaiting review / signature)
    val pending: Int?,
    val signing: Int?,
    // OSAS
    val approved_this_month: Int?,
    val pending_reschedules: Int?,
    val users: Int?,
)

data class DashboardCampus(val id: Int, val name: String?)

data class DashboardRecent(
    val id: Int,
    val title: String?,
    val organization: String?,
    val campus: String?,
    val activity_date: String?,
    val status: String,
    val status_label: String?,
)

data class DashboardReschedule(val id: Int, val request_id: Int, val title: String?, val new_date: String?, val reason: String?)

// ---- History (GET history): the website's History page ----

/** One page (15) of History. [side] "osas" has the status tabs ([counts]) and the decision details. */
data class HistoryPage(
    val side: String?,
    val show_campus: Boolean?,
    val status: String?,
    val q: String?,
    val counts: HistoryCounts?,
    val page: Int,
    val per_page: Int,
    val total: Int,
    val total_pages: Int,
    val items: List<HistoryItem>?,
)

data class HistoryCounts(val all: Int, val approved: Int, val rejected: Int, val rescheduled: Int)

/** A decided request. [new_date]… are set for a rescheduled one; [status] is approved, declined or rescheduled. */
data class HistoryItem(
    val id: Int,
    val reference_code: String?,
    val title: String?,
    val type: String?,
    val organization: String?,
    val campus: String?,
    val submitted_by: String?,
    val venue: String?,
    val activity_date: String?,
    val start_time: String?,
    val end_time: String?,
    val new_date: String?,
    val new_start_time: String?,
    val new_end_time: String?,
    val status: String,
    val status_label: String?,
    val decided_at: String?,
    val decided_by: String?,
    val remark: String?,
)
