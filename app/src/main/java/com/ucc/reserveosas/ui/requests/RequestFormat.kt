package com.ucc.reserveosas.ui.requests

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Display helpers, the app's copy of the website's ActivityPresenter. */
object RequestFormat {
    private val dateOut = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
    private val timeOut = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    private val stampIn = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    /** The website's status list, in the order the filter shows them. */
    val statuses = listOf(
        "submitted" to "Submitted",
        "pre_approved" to "Pre-approved",
        "approved" to "Approved",
        "rescheduled" to "Rescheduled",
        "declined" to "Declined",
        "cancelled" to "Cancelled",
        "expired" to "Expired",
        "under_review" to "Under Review",
        "pending" to "Pending",
        "incomplete" to "Incomplete",
    )

    /** Shown wherever a pre-approved request appears (ActivityPresenter::SIGNATURE_NOTE). */
    const val SIGNATURE_NOTE = "Pre-approved online. Print the request form and bring it to the OSAS office for wet signatures. " +
        "The activity is approved, and its QR code issued, once OSAS receives the signed form."

    fun date(value: String?): String {
        if (value.isNullOrBlank()) return ""
        return runCatching { LocalDate.parse(value.take(10)).format(dateOut) }.getOrDefault(value)
    }

    /** "Friday, December 18, 2026" (and " – Sunday, December 20, 2026" for several days): the details hero. */
    fun longDateRange(start: String?, end: String?): String {
        val s = longDate(start)
        return if (end.isNullOrBlank() || end.take(10) == start?.take(10)) s else "$s – ${longDate(end)}"
    }

    fun longDate(value: String?): String {
        if (value.isNullOrBlank()) return ""
        return runCatching { LocalDate.parse(value.take(10)).format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.US)) }.getOrDefault(value)
    }

    /** "Dec 18": for "Signed form due Dec 18" and similar. */
    fun shortDate(value: String?): String {
        if (value.isNullOrBlank()) return ""
        return runCatching { LocalDate.parse(value.take(10)).format(DateTimeFormatter.ofPattern("MMM d", Locale.US)) }.getOrDefault(value)
    }

    fun dateRange(start: String?, end: String?): String =
        if (end.isNullOrBlank() || end == start) date(start) else "${date(start)} – ${date(end)}"

    fun time(value: String?): String {
        if (value.isNullOrBlank()) return ""
        return runCatching { LocalTime.parse(value.take(5)).format(timeOut) }.getOrDefault(value)
    }

    fun timeRange(start: String?, end: String?): String =
        listOf(time(start), time(end)).filter { it.isNotEmpty() }.joinToString(" – ")

    /** "2026-11-18 14:05:00" → "Nov 18, 2026, 2:05 PM". */
    fun timestamp(value: String?): String {
        if (value.isNullOrBlank()) return ""
        return runCatching {
            val t = LocalDateTime.parse(value.take(19), stampIn)
            "${t.format(dateOut)}, ${t.format(timeOut)}"
        }.getOrDefault(value)
    }

    fun fileSize(kb: Int?): String = when {
        kb == null -> ""
        kb >= 1024 -> String.format(Locale.US, "%.1f MB", kb / 1024.0)
        else -> "$kb KB"
    }

    fun statusLabel(status: String, label: String?): String =
        label ?: statuses.firstOrNull { it.first == status }?.second
            ?: status.replace('_', ' ').replaceFirstChar { it.uppercase() }

    /** ActivityPresenter::logActionLabel. */
    fun historyLabel(action: String?): String = when (action) {
        "endorsed" -> "Endorsed"
        "reviewed" -> "Reviewed"
        "pre_approved" -> "Pre-approved"
        "approved" -> "Approved (signed form received)"
        "rejected" -> "Declined"
        "revoked" -> "Pre-approval revoked"
        "returned_for_revision" -> "Returned for revision"
        "cancelled" -> "Cancelled"
        "resubmitted" -> "Resubmitted"
        "rescheduled" -> "Rescheduled"
        "expired" -> "Expired"
        null -> ""
        else -> action.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }

    fun historyTone(action: String?): Tone = when (action) {
        "approved" -> Tone.Success
        "rejected", "revoked", "cancelled", "returned_for_revision", "expired" -> Tone.Danger
        else -> Tone.Info
    }

    /** ActivityPresenter::badgeClass. */
    fun statusTone(status: String): Tone = when (status) {
        "approved", "rescheduled" -> Tone.Success
        "pre_approved" -> Tone.Info
        "declined", "cancelled", "expired", "incomplete" -> Tone.Danger
        else -> Tone.Pending
    }

    fun rescheduleTone(status: String?): Tone = when (status) {
        "approved" -> Tone.Success
        "rejected" -> Tone.Danger
        else -> Tone.Pending
    }
}

/** The website's badge colours (components.css .badge-*): pale tint with a darker text of the same hue. */
enum class Tone(val background: Color, val text: Color) {
    Success(Color(0xFFD7EAD9), Color(0xFF2F6F52)),   // .badge-approved
    Pending(Color(0xFFFDF0D5), Color(0xFFA56A1C)),   // .badge-pending
    Info(Color(0xFFE0ECFF), Color(0xFF1D4ED8)),      // .badge-preapproved
    Danger(Color(0xFFFBDEDB), Color(0xFFE2604F)),    // .badge-rejected
}

/** .badge: a pill, 11px semibold, 3px by 10px padding. */
@Composable
fun Badge(text: String, tone: Tone, modifier: Modifier = Modifier) {
    Surface(color = tone.background, contentColor = tone.text, shape = RoundedCornerShape(50), modifier = modifier) {
        Text(text, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp))
    }
}

@Composable
fun StatusBadge(status: String, label: String?, modifier: Modifier = Modifier) {
    Badge(RequestFormat.statusLabel(status, label), RequestFormat.statusTone(status), modifier)
}
