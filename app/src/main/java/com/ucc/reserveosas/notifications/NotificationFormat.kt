package com.ucc.reserveosas.notifications

import com.ucc.reserveosas.ui.requests.Tone
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** The website's NotificationPresenter: tone, date groups, "when" text, and the request a notification is about. */
object NotificationFormat {
    private val stampIn = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val timeOut = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    private val dateOut = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

    /** Colour from keywords in the title: bad news red, good news green, the rest blue. */
    fun tone(title: String?): Tone {
        val t = title.orEmpty().lowercase()
        return when {
            Regex("declin|reject|cancel|expired|fail|incomplete").containsMatchIn(t) -> Tone.Danger
            Regex("approv|success|complete|verified").containsMatchIn(t) -> Tone.Success
            else -> Tone.Info
        }
    }

    private fun parse(stamp: String?): LocalDateTime? =
        stamp?.let { runCatching { LocalDateTime.parse(it.take(19), stampIn) }.getOrNull() }

    /** "Today", "Yesterday", "Earlier this week" or "Older". */
    fun group(stamp: String?): String {
        val day = parse(stamp)?.toLocalDate() ?: return "Older"
        val diff = ChronoUnit.DAYS.between(day, LocalDate.now())
        return when {
            diff <= 0 -> "Today"
            diff == 1L -> "Yesterday"
            diff <= 6 -> "Earlier this week"
            else -> "Older"
        }
    }

    /** "10:24 AM", "Yesterday", "3 days ago" or "Sep 2, 2026". */
    fun whenText(stamp: String?): String {
        val t = parse(stamp) ?: return stamp.orEmpty()
        val diff = ChronoUnit.DAYS.between(t.toLocalDate(), LocalDate.now())
        return when {
            diff <= 0 -> t.format(timeOut)
            diff == 1L -> "Yesterday"
            diff <= 6 -> "$diff days ago"
            else -> t.format(dateOut)
        }
    }

    /** The request reference code (e.g. "2026-0001") a notification mentions, or null. */
    fun referenceCode(title: String?, message: String?): String? =
        Regex("""\b(\d{4}-\d{3,})\b""").find("${message.orEmpty()} ${title.orEmpty()}")?.groupValues?.get(1)
}
