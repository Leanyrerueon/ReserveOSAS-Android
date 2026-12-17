package com.ucc.reserveosas.calendar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.google.gson.JsonElement
import com.ucc.reserveosas.Api
import com.ucc.reserveosas.model.CalendarEvent
import com.ucc.reserveosas.model.CalendarHoliday
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth

/**
 * Screen 9: the website's activity calendar (GET calendar/events): approved, rescheduled and
 * pre-approved activities and the holidays, by day. Students, organizers, institutional accounts and
 * OSAS staff always see their own campus; faculty advisers and the Super Admin can pick one.
 */
class CalendarViewModel : ViewModel() {
    var month by mutableStateOf(YearMonth.now())
        private set
    /** Campus filter for advisers and the Super Admin; null = all campuses. */
    var campusId by mutableStateOf<Int?>(null)
        private set
    /** Activities by date (YYYY-MM-DD), for the month and a week on each side. */
    var events by mutableStateOf<Map<String, List<CalendarEvent>>>(emptyMap())
        private set
    var holidays by mutableStateOf<Map<String, CalendarHoliday>>(emptyMap())
        private set
    var selected by mutableStateOf(LocalDate.now())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var loadedKey: String? = null
    private var job: Job? = null
    private val gson = Gson()

    fun open() {
        if (loadedKey != "$month/$campusId") load()
    }

    fun previousMonth() = goTo(month.minusMonths(1))
    fun nextMonth() = goTo(month.plusMonths(1))
    fun today() {
        goTo(YearMonth.now())
        selected = LocalDate.now()
    }

    private fun goTo(m: YearMonth) {
        month = m
        if (YearMonth.from(selected) != m) selected = m.atDay(1)
        load()
    }

    fun selectDay(day: LocalDate) {
        selected = day
        if (YearMonth.from(day) != month) goTo(YearMonth.from(day))
    }

    fun selectCampus(id: Int?) {
        if (id == campusId) return
        campusId = id
        load()
    }

    fun load() {
        job?.cancel()
        val m = month
        val campus = campusId
        job = viewModelScope.launch {
            loading = true
            error = null
            try {
                val res = Api.service.calendarEvents(m.year, m.monthValue, campus?.toString() ?: "all")
                val body = res.body()
                when {
                    res.code() == 401 -> {
                        if (Api.token != null) Api.onSessionEnded?.invoke("Please sign in again.")
                        error = "Please sign in again."
                    }
                    !res.isSuccessful || body == null || body.get("success")?.asBoolean == false ->
                        error = body?.get("error")?.takeIf { it.isJsonPrimitive }?.asString
                            ?: "Could not load the calendar (error ${res.code()}). Please try again."
                    else -> {
                        events = byDate(body.get("events")) { gson.fromJson(it, Array<CalendarEvent>::class.java).toList() }
                        holidays = byDate(body.get("holidays")) { gson.fromJson(it, CalendarHoliday::class.java) }
                        loadedKey = "$m/$campus"
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                error = "Could not reach the server. Check your internet connection and try again."
            } catch (e: Exception) {
                error = "The server sent an unexpected answer. Please try again later."
            }
            loading = false
        }
    }

    /** Reads a `{ "YYYY-MM-DD": … }` map that PHP sends as `[]` when it is empty. */
    private fun <T> byDate(element: JsonElement?, read: (JsonElement) -> T): Map<String, T> {
        val o = element?.takeIf { it.isJsonObject }?.asJsonObject ?: return emptyMap()
        return o.entrySet().associate { (date, v) -> date to read(v) }
    }

    /** On sign-out: forget everything. */
    fun reset() {
        job?.cancel()
        month = YearMonth.now(); campusId = null; events = emptyMap(); holidays = emptyMap()
        selected = LocalDate.now(); loading = false; error = null; loadedKey = null
    }
}
