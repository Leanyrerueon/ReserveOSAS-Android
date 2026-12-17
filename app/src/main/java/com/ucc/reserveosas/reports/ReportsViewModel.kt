package com.ucc.reserveosas.reports

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ucc.reserveosas.Outcome
import com.ucc.reserveosas.apiCall
import com.ucc.reserveosas.model.MonthlyReport
import com.ucc.reserveosas.requests.DocumentFiles
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.time.YearMonth

/**
 * Screen 8a: the website's monthly report (GET reports) and its CSV export. Staff always get their
 * own campus; the Super Admin can pick a campus or all campuses.
 */
class ReportsViewModel(app: Application) : AndroidViewModel(app) {
    var month by mutableStateOf(YearMonth.now())
        private set
    /** Super Admin's campus filter; null = all campuses (ignored by the server for staff). */
    var campusId by mutableStateOf<Int?>(null)
        private set
    var report by mutableStateOf<MonthlyReport?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var exporting by mutableStateOf<String?>(null)
        private set
    /** Status group shown in the activity list; null = every status. */
    var statusFilter by mutableStateOf<String?>(null)
    private var job: Job? = null
    private var loadedKey: String? = null

    private val key: String get() = "$month/${campusId ?: "all"}"

    /** Loads the report when the screen opens (kept on rotation). */
    fun open() {
        if (loadedKey != key || report == null) load()
    }

    fun load() {
        job?.cancel()
        val wanted = key
        job = viewModelScope.launch {
            loading = true
            error = null
            when (val r = apiCall { report(month.toString(), campusId?.toString() ?: "all") }) {
                is Outcome.Ok -> {
                    report = r.data
                    loadedKey = wanted
                }
                is Outcome.Fail -> error = r.message
            }
            loading = false
        }
    }

    fun previousMonth() = changeMonth(month.minusMonths(1))
    fun nextMonth() = changeMonth(month.plusMonths(1))

    private fun changeMonth(m: YearMonth) {
        month = m
        statusFilter = null
        load()
    }

    fun selectCampus(id: Int?) {
        if (id == campusId) return
        campusId = id
        load()
    }

    /**
     * Downloads the CSV ([status]: "approved_all" = approved incl. rescheduled, as the website's
     * default, or "all") and hands the file to [onReady] to share.
     */
    fun export(status: String, onReady: (File) -> Unit) {
        if (exporting != null) return
        exporting = status
        error = null
        viewModelScope.launch {
            val r = DocumentFiles.downloadReportCsv(getApplication<Application>(), month.toString(), campusId?.toString() ?: "all", status)
            when (r) {
                is DocumentFiles.Result.Saved -> onReady(r.file)
                is DocumentFiles.Result.Failed -> error = r.message
            }
            exporting = null
        }
    }

    fun showError(message: String) {
        error = message
    }

    fun clearError() {
        error = null
    }

    /** On sign-out: forget everything. */
    fun reset() {
        job?.cancel()
        month = YearMonth.now(); campusId = null; report = null; loading = false; error = null
        exporting = null; statusFilter = null; loadedKey = null
    }
}
