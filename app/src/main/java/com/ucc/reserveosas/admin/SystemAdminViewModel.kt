package com.ucc.reserveosas.admin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ucc.reserveosas.Outcome
import com.ucc.reserveosas.apiCall
import com.ucc.reserveosas.model.AdminNoticeList
import com.ucc.reserveosas.model.AuditEntry
import com.ucc.reserveosas.model.HolidayList
import com.ucc.reserveosas.model.SettingList
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Screen 8d: the Super Admin's notices, holidays, system settings (with the data clean-up) and audit
 * log. Every change runs the admin page's own action (POST admin/{action}), so the website's checks,
 * audit entries and messages apply. Backups stay on the website (large downloads).
 */
class SystemAdminViewModel : ViewModel() {

    var message by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** The change being saved (e.g. "save", "delete:5", "sync"), for spinners and to block double taps. */
    var busy by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(false)
        private set

    fun clearMessages() {
        message = null
        error = null
    }

    /** Runs one admin change; on success shows its message, calls [onDone] and reloads with [reload]. */
    private fun change(name: String, action: String, body: Map<String, Any?>, onDone: () -> Unit = {}, reload: () -> Unit) {
        if (busy != null) return
        busy = name
        error = null
        message = null
        viewModelScope.launch {
            when (val r = apiCall { adminAction(action, body) }) {
                is Outcome.Ok -> {
                    message = r.data.message ?: "Saved."
                    onDone()
                    reload()
                }
                is Outcome.Fail -> error = r.message
            }
            busy = null
        }
    }

    // ---------- Notices ----------
    var notices by mutableStateOf<AdminNoticeList?>(null)
        private set

    fun loadNotices() {
        loading = true
        viewModelScope.launch {
            when (val r = apiCall { adminNotices() }) {
                is Outcome.Ok -> notices = r.data
                is Outcome.Fail -> error = r.message
            }
            loading = false
        }
    }

    /** Posts ([id] null) or updates a notice. [markUnread]: show it as new again to everyone. */
    fun saveNotice(id: Int?, fields: Map<String, Any?>, markUnread: Boolean, onDone: () -> Unit) {
        val body = if (id == null) fields else fields + mapOf("notice_id" to id, "mark_unread" to markUnread)
        change("save", if (id == null) "notices" else "notices/update", body, onDone, ::loadNotices)
    }

    fun deleteNotice(id: Int) = change("delete:$id", "notices/delete", mapOf("notice_id" to id), reload = ::loadNotices)

    // ---------- Holidays ----------
    var holidays by mutableStateOf<HolidayList?>(null)
        private set
    var holidayYear by mutableStateOf(LocalDate.now().year)
        private set

    /** The server allows last year to two years ahead. */
    val holidayYears: IntRange get() = (LocalDate.now().year - 1)..(LocalDate.now().year + 2)

    fun loadHolidays(year: Int = holidayYear) {
        holidayYear = year
        loading = true
        viewModelScope.launch {
            when (val r = apiCall { adminHolidays(year) }) {
                is Outcome.Ok -> {
                    holidays = r.data
                    holidayYear = r.data.year
                }
                is Outcome.Fail -> error = r.message
            }
            loading = false
        }
    }

    private fun reloadHolidays() = loadHolidays(holidayYear)

    /** Adds a closed date (or a range of dates) by hand. */
    fun addHoliday(date: String, endDate: String?, name: String, type: String, onDone: () -> Unit) = change(
        "add", "holidays/add",
        mapOf(
            "holiday_date" to date, "name" to name.trim(), "holiday_type" to type,
            "is_range" to (endDate != null), "holiday_end_date" to endDate,
        ),
        onDone, ::reloadHolidays,
    )

    /** Changes a date's type (for a feed holiday, the type is then kept on the next sync). */
    fun changeHolidayType(id: Int, type: String, onDone: () -> Unit) =
        change("type:$id", "holidays/type", mapOf("holiday_id" to id, "holiday_type" to type), onDone, ::reloadHolidays)

    /** Hides a feed holiday, or deletes a date OSAS added. */
    fun removeHoliday(id: Int) = change("remove:$id", "holidays/remove", mapOf("holiday_id" to id), reload = ::reloadHolidays)

    fun restoreHoliday(id: Int) = change("restore:$id", "holidays/restore", mapOf("holiday_id" to id), reload = ::reloadHolidays)

    fun saveHolidaySettings(enabled: Boolean, feedUrl: String, onDone: () -> Unit) = change(
        "save", "holidays/settings", mapOf("holidays_enabled" to enabled, "holidays_feed_url" to feedUrl.trim()), onDone, ::reloadHolidays,
    )

    /** Pulls the holiday feed now (otherwise it syncs by itself). */
    fun syncHolidays() = change("sync", "holidays/sync", mapOf("year" to holidayYear), reload = ::reloadHolidays)

    // ---------- Settings ----------
    var settings by mutableStateOf<SettingList?>(null)
        private set

    fun loadSettings() {
        loading = true
        viewModelScope.launch {
            when (val r = apiCall { adminSettings() }) {
                is Outcome.Ok -> settings = r.data
                is Outcome.Fail -> error = r.message
            }
            loading = false
        }
    }

    /** Saves one setting; the server keeps the others as they are. */
    fun saveSetting(key: String, value: String, onDone: () -> Unit) =
        change("save", "settings", mapOf("settings" to mapOf(key to value.trim())), onDone, ::loadSettings)

    /** The website's "Save Settings": every changed value in one go ([values]: key → new value). */
    fun saveSettings(values: Map<String, String>) {
        if (values.isEmpty()) return
        change("save", "settings", mapOf("settings" to values), reload = ::loadSettings)
    }

    /** Runs the data clean-up now (old drafts, notifications in the bin, logs… per the retention settings). */
    fun runCleanup() = change("cleanup", "retention/run", emptyMap(), reload = ::loadSettings)

    // ---------- Audit log ----------
    var auditItems by mutableStateOf<List<AuditEntry>>(emptyList())
        private set
    var auditActions by mutableStateOf<List<String>>(emptyList())
        private set
    var auditTotal by mutableStateOf(0)
        private set
    var auditQuery by mutableStateOf("")
        private set
    var auditAction by mutableStateOf<String?>(null)
        private set
    var auditFrom by mutableStateOf("")
        private set
    var auditTo by mutableStateOf("")
        private set
    var auditLoadingMore by mutableStateOf(false)
        private set
    /** The website's pager: [auditPage] of [auditTotalPages]. */
    var auditPage by mutableStateOf(0)
        private set
    var auditTotalPages by mutableStateOf(1)
        private set
    private var auditLoaded = false
    private var auditJob: Job? = null
    private var searchJob: Job? = null

    val auditHasMore: Boolean get() = auditPage < auditTotalPages

    fun openAudit() {
        if (!auditLoaded) reloadAudit()
    }

    /** Shows page [p] of the audit log (the website's ‹ Prev 1 2 3 Next ›). */
    fun auditGoTo(p: Int) {
        auditJob?.cancel()
        auditJob = viewModelScope.launch {
            loading = true
            when (val r = fetchAudit(p)) {
                is Outcome.Ok -> {
                    auditItems = r.data.items.orEmpty()
                    auditPage = r.data.page
                    auditTotalPages = r.data.total_pages
                    auditTotal = r.data.total
                }
                is Outcome.Fail -> error = r.message
            }
            loading = false
        }
    }

    val auditFiltersOn: Boolean get() = auditQuery.isNotBlank() || auditAction != null || auditFrom.isNotEmpty() || auditTo.isNotEmpty()

    fun resetAuditFilters() {
        auditQuery = ""; auditAction = null; auditFrom = ""; auditTo = ""
        reloadAudit()
    }

    fun reloadAudit() {
        auditJob?.cancel()
        searchJob?.cancel()
        auditJob = viewModelScope.launch {
            loading = true
            error = null
            when (val r = fetchAudit(1)) {
                is Outcome.Ok -> {
                    auditItems = r.data.items.orEmpty()
                    r.data.actions?.let { auditActions = it }
                    auditPage = r.data.page
                    auditTotalPages = r.data.total_pages
                    auditTotal = r.data.total
                    auditLoaded = true
                }
                is Outcome.Fail -> error = r.message
            }
            loading = false
        }
    }

    fun loadMoreAudit() {
        if (loading || auditLoadingMore || !auditHasMore) return
        auditLoadingMore = true
        auditJob = viewModelScope.launch {
            when (val r = fetchAudit(auditPage + 1)) {
                is Outcome.Ok -> {
                    val seen = auditItems.map { it.audit_id }.toSet()
                    auditItems = auditItems + r.data.items.orEmpty().filter { it.audit_id !in seen }
                    auditPage = r.data.page
                    auditTotalPages = r.data.total_pages
                }
                is Outcome.Fail -> error = r.message
            }
            auditLoadingMore = false
        }
    }

    private suspend fun fetchAudit(p: Int) = apiCall {
        auditLogs(auditQuery.trim().ifEmpty { null }, auditAction, auditFrom.ifEmpty { null }, auditTo.ifEmpty { null }, p)
    }

    // Named filterAudit…, not setAudit…: those names are taken by the vars' own JVM setters.
    fun filterAuditSearch(value: String) {
        auditQuery = value
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(400)
            reloadAudit()
        }
    }

    fun filterAuditAction(value: String?) { auditAction = value; reloadAudit() }

    fun filterAuditDates(from: String, to: String) {
        auditFrom = from
        auditTo = if (from.isNotEmpty() && to.isNotEmpty() && to < from) from else to
        reloadAudit()
    }

    /** On sign-out: forget everything. */
    fun reset() {
        auditJob?.cancel(); searchJob?.cancel()
        message = null; error = null; busy = null; loading = false
        notices = null; holidays = null; holidayYear = LocalDate.now().year; settings = null
        auditItems = emptyList(); auditActions = emptyList(); auditTotal = 0; auditQuery = ""; auditAction = null
        auditFrom = ""; auditTo = ""; auditLoadingMore = false; auditPage = 0; auditTotalPages = 1; auditLoaded = false
    }
}
