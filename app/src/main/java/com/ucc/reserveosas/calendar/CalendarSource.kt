package com.ucc.reserveosas.calendar

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.ucc.reserveosas.Api
import com.ucc.reserveosas.model.CalendarEvent
import com.ucc.reserveosas.model.CalendarHoliday
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.time.YearMonth

/**
 * Phase 2d: one month of GET calendar/events (activities and holidays by date) for the date
 * pickers, kept for a few minutes so moving between months doesn't load them again.
 */
object CalendarSource {
    data class Month(
        val events: Map<String, List<CalendarEvent>>,
        val holidays: Map<String, CalendarHoliday>,
    )

    sealed interface Result {
        data class Ok(val month: Month) : Result
        data class Failed(val message: String) : Result
    }

    private const val KEEP_MS = 5 * 60 * 1000L
    private val gson = Gson()
    private val cache = mutableMapOf<String, Pair<Long, Month>>()

    /** [campusId] null = the server's default (students and staff always get their own campus). */
    suspend fun load(month: YearMonth, campusId: Int?): Result {
        val key = "$month/$campusId"
        cache[key]?.let { (at, m) -> if (System.currentTimeMillis() - at < KEEP_MS) return Result.Ok(m) }
        return try {
            val res = Api.service.calendarEvents(month.year, month.monthValue, campusId?.toString() ?: "all")
            val body = res.body()
            when {
                res.code() == 401 -> {
                    if (Api.token != null) Api.onSessionEnded?.invoke("Please sign in again.")
                    Result.Failed("Please sign in again.")
                }
                !res.isSuccessful || body == null || body.get("success")?.asBoolean == false ->
                    Result.Failed("Could not load the calendar (error ${res.code()}).")
                else -> {
                    val m = Month(
                        events = byDate(body.get("events")) { gson.fromJson(it, Array<CalendarEvent>::class.java).toList() },
                        holidays = byDate(body.get("holidays")) { gson.fromJson(it, CalendarHoliday::class.java) },
                    )
                    cache[key] = System.currentTimeMillis() to m
                    Result.Ok(m)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Result.Failed("Could not reach the server.")
        } catch (e: Exception) {
            Result.Failed("The server sent an unexpected answer.")
        }
    }

    /** After a request is filed or rescheduled the bookings change. */
    fun clear() = cache.clear()

    /** Reads a `{ "YYYY-MM-DD": … }` map that PHP sends as `[]` when it is empty. */
    private fun <T> byDate(element: JsonElement?, read: (JsonElement) -> T): Map<String, T> {
        val o = element?.takeIf { it.isJsonObject }?.asJsonObject ?: return emptyMap()
        return o.entrySet().associate { (date, v) -> date to read(v) }
    }
}
