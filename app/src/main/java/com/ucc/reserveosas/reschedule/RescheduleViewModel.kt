package com.ucc.reserveosas.reschedule

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ucc.reserveosas.Outcome
import com.ucc.reserveosas.apiCall
import com.ucc.reserveosas.model.EligibleActivity
import com.ucc.reserveosas.model.IdBody
import com.ucc.reserveosas.model.RescheduleBody
import com.ucc.reserveosas.model.RescheduleOverview
import kotlinx.coroutines.launch
import java.time.LocalTime

/**
 * Screen 4: reschedules (GET reschedules): approved activities that can be moved, the requests
 * waiting for OSAS, asking for a new schedule and withdrawing. Rules are the website's; the server
 * checks again (holidays, venue clash, 7 days after the activity, one reschedule per activity).
 */
class RescheduleViewModel : ViewModel() {

    var overview by mutableStateOf<RescheduleOverview?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var listError by mutableStateOf<String?>(null)
        private set
    var listMessage by mutableStateOf<String?>(null)
        private set
    var withdrawingId by mutableStateOf<Int?>(null)
        private set

    fun load() {
        if (loading) return
        loading = true
        listError = null
        viewModelScope.launch {
            when (val r = apiCall { reschedules() }) {
                is Outcome.Ok -> {
                    overview = r.data
                    // The form was opened before the list arrived: start from the current times.
                    activity?.let { a ->
                        if (newDate.isBlank()) {
                            startTime = a.start_time?.take(5) ?: startTime
                            endTime = a.end_time?.take(5) ?: endTime
                        }
                    }
                }
                is Outcome.Fail -> listError = r.message
            }
            loading = false
        }
    }

    fun withdraw(id: Int, onDone: () -> Unit = {}) {
        if (withdrawingId != null) return
        withdrawingId = id
        listError = null
        listMessage = null
        viewModelScope.launch {
            when (val r = apiCall { withdrawReschedule(IdBody(id)) }) {
                is Outcome.Ok -> {
                    listMessage = "Your reschedule request was withdrawn. The activity keeps its current schedule."
                    onDone()
                }
                is Outcome.Fail -> listError = r.message
            }
            withdrawingId = null
            load()
        }
    }

    // ---------- The form ----------
    var requestId by mutableStateOf<Int?>(null)
        private set
    var newDate by mutableStateOf("")
    var newEndDate by mutableStateOf("")
    var startTime by mutableStateOf("08:00")
    var endTime by mutableStateOf("10:00")
    var reason by mutableStateOf("")
    var details by mutableStateOf("")
    var submitting by mutableStateOf(false)
        private set
    var formError by mutableStateOf<String?>(null)
        private set

    /** The activity being moved (from `eligible`), once the overview is loaded. */
    val activity: EligibleActivity? get() = overview?.eligible?.firstOrNull { it.request_id == requestId }

    val reasons: List<String> get() = overview?.reasons.orEmpty()
    val otherReason: String get() = overview?.other_reason ?: "Others"
    val detailsMax: Int get() = overview?.details_max ?: 500

    /** Opens the form for [id]; keeps what was typed when the same activity is opened again (rotation). */
    fun openForm(id: Int) {
        if (overview == null) load()
        if (requestId == id) return
        requestId = id
        newDate = ""; newEndDate = ""; reason = ""; details = ""; formError = null
        val a = overview?.eligible?.firstOrNull { it.request_id == id }
        startTime = a?.start_time?.take(5) ?: "08:00"
        endTime = a?.end_time?.take(5) ?: "10:00"
    }

    /** Phase 2d: checks the form before the website's "Review Your Reschedule" dialog opens. */
    fun checkForReview(): Boolean {
        formError = problem()
        return formError == null
    }

    private fun problem(): String? {
        val a = activity
        val start = runCatching { LocalTime.parse(startTime) }.getOrNull()
        val end = runCatching { LocalTime.parse(endTime) }.getOrNull()
        return when {
            a == null -> "This activity can't be rescheduled right now."
            newDate.isBlank() -> "Please pick a valid new date."
            a.is_multi_day && newEndDate.isBlank() -> "Please pick a valid new end date for this multi-day activity."
            a.is_multi_day && newEndDate < newDate -> "The new end date cannot be before the new start date."
            start == null || end == null -> "Please enter a valid start and end time."
            !end.isAfter(start) -> "End time must be after start time."
            reason.isBlank() -> "Please choose a reason for rescheduling from the list."
            reason == otherReason && details.isBlank() -> "Please describe the reason when choosing \"Others\"."
            else -> null
        }
    }

    fun submit(onDone: (requestId: Int) -> Unit) {
        val id = requestId ?: return
        if (submitting) return
        val a = activity
        formError = problem()
        if (formError != null || a == null) return
        submitting = true
        viewModelScope.launch {
            val body = RescheduleBody(
                request_id = id,
                new_date = newDate,
                new_end_date = if (a.is_multi_day) newEndDate else null,
                new_start_time = startTime,
                new_end_time = endTime,
                reason = reason,
                reason_details = details.trim().ifEmpty { null },
            )
            when (val r = apiCall { requestReschedule(body) }) {
                is Outcome.Ok -> {
                    requestId = null   // The next form starts empty.
                    load()
                    onDone(id)
                }
                is Outcome.Fail -> formError = r.message
            }
            submitting = false
        }
    }

    fun clearMessages() {
        listError = null
        listMessage = null
        formError = null
    }

    /** On sign-out: forget everything. */
    fun reset() {
        overview = null; listError = null; listMessage = null; withdrawingId = null
        requestId = null; formError = null; submitting = false
    }
}
