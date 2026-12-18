package com.ucc.reserveosas.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ucc.reserveosas.calendar.CalendarSource
import com.ucc.reserveosas.model.CalendarHoliday
import com.ucc.reserveosas.ui.components.AppIcons
import com.ucc.reserveosas.ui.theme.webColors
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Phase 2d: the website's calendar date picker (calendar.js in "dots" mode with blockHolidays):
 * booked days get small coloured dots, holidays are tinted with their name, regular holidays and
 * OSAS closed dates can't be picked, nor days outside [earliest, latest] (the lead time and the
 * furthest month). Used inline on New Request and in a dialog for end dates and reschedules.
 */

/** .day-dot colours: approved green, rescheduled amber, pre-approved (tentative) light blue. */
internal fun dotColor(status: String, tentative: Boolean?, green: Color): Color = when {
    tentative == true || status == "pre_approved" -> Color(0xFF38BDF8)
    status == "rescheduled" -> Color(0xFFB45309)
    else -> green
}

/** .is-holiday--<type>: tint, border, and the tag's background and text (light, dark). */
private data class HolidayLook(val bg: Color, val border: Color, val tagBg: Color, val tagText: Color)

@Composable
private fun holidayLook(type: String?): HolidayLook {
    val dark = MaterialTheme.webColors.isDark
    return when (type) {
        "special" -> if (dark) HolidayLook(Color(0x1FF5B841), Color(0x59F5B841), Color(0x40F5B841), Color(0xFFF8D38A))
            else HolidayLook(Color(0xFFFFF6E5), Color(0xFFF3D9A4), Color(0xFFFDE7BB), Color(0xFF8A5A0B))
        "closed" -> if (dark) HolidayLook(Color(0x1FEF7A6A), Color(0x59EF7A6A), Color(0x40EF7A6A), Color(0xFFFFB3AA))
            else HolidayLook(Color(0xFFF6EEEE), Color(0xFFE3CACA), Color(0xFFEAD6D6), Color(0xFF7A2E2E))
        else -> if (dark) HolidayLook(Color(0x1FEF7A6A), Color(0x59EF7A6A), Color(0x40EF7A6A), Color(0xFFFFB3AA))
            else HolidayLook(Color(0xFFFDEEEE), Color(0xFFF2C4C4), Color(0xFFFBD5D1), Color(0xFFA1251A))
    }
}

private fun parse(value: String?): LocalDate? = runCatching { LocalDate.parse(value?.take(10)) }.getOrNull()

/**
 * The month grid. [selected] is "YYYY-MM-DD" or empty. [campusId] null = the user's own campus
 * (the server decides for students and staff). [onMessage] shows why a day can't be picked.
 */
@Composable
fun AvailabilityCalendar(
    selected: String,
    earliest: LocalDate,
    latest: LocalDate,
    campusId: Int?,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val web = MaterialTheme.webColors
    val selectedDate = parse(selected)
    var month by remember { mutableStateOf(YearMonth.from(selectedDate ?: maxOf(earliest, LocalDate.now()))) }
    var data by remember(campusId) { mutableStateOf<Map<YearMonth, CalendarSource.Month>>(emptyMap()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(month, campusId) {
        if (data[month] != null) return@LaunchedEffect
        loading = true
        when (val r = CalendarSource.load(month, campusId)) {
            is CalendarSource.Result.Ok -> { data = data + (month to r.month); error = null }
            is CalendarSource.Result.Failed -> error = r.message
        }
        loading = false
    }
    val m = data[month]
    val today = LocalDate.now()

    Column(modifier) {
        // Month header: ‹ December 2026 ›
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = { month = month.minusMonths(1); info = null }, enabled = month > YearMonth.from(today)) {
                Icon(AppIcons.Back, "Previous month", tint = MaterialTheme.colorScheme.onSurface)
            }
            Text(
                month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)),
                fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            if (loading) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            IconButton(onClick = { month = month.plusMonths(1); info = null }, enabled = month < YearMonth.from(latest)) {
                Icon(AppIcons.ChevronRight, "Next month", tint = MaterialTheme.colorScheme.onSurface)
            }
        }
        // Weekday names
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach {
                Text(it, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = web.muted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        // 6 weeks of days; days of other months stay empty.
        val first = month.atDay(1)
        val offset = first.dayOfWeek.value % 7   // Sunday first
        val cells = (0 until 42).map { i -> first.plusDays((i - offset).toLong()) }
        cells.chunked(7).forEach { week ->
            if (week.all { YearMonth.from(it) != month }) return@forEach
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                week.forEach { day ->
                    Box(Modifier.weight(1f).padding(vertical = 1.5.dp)) {
                        if (YearMonth.from(day) == month) {
                            val key = day.toString()
                            val holiday = m?.holidays?.get(key)
                            val outOfRange = day < earliest || day > latest
                            val closed = holiday?.blocking == true
                            DayCell(
                                day = day,
                                holiday = holiday,
                                dots = m?.events?.get(key).orEmpty().take(3).map { dotColor(it.status, it.is_tentative, web.activeGreen) },
                                selected = day == selectedDate,
                                today = day == today,
                                greyed = outOfRange,
                                closed = closed,
                            ) {
                                when {
                                    !enabled -> Unit
                                    closed -> info = "${holiday?.name ?: "Holiday"} · ${holiday?.label ?: ""} · can't be booked"
                                    outOfRange && day < earliest -> info = "Pick a date from ${earliest.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))} on."
                                    outOfRange -> info = "Pick a date up to ${latest.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))}."
                                    else -> {
                                        info = holiday?.let { "${it.name} · ${it.label}: activities are allowed, but check that the venue and people are available." }
                                        onPick(day)
                                    }
                                }
                            }
                        } else {
                            Box(Modifier.fillMaxWidth().aspectRatio(0.82f))
                        }
                    }
                }
            }
        }
        // .calendar-holiday-legend: only the kinds shown this month.
        HolidayLegend(m?.holidays?.entries?.filter { YearMonth.from(LocalDate.parse(it.key)) == month }?.map { it.value.type ?: "regular" }?.toSet().orEmpty())
        (info ?: error)?.let {
            Text(it, fontSize = 12.5.sp, color = if (info != null) MaterialTheme.colorScheme.onSurface else web.danger, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/** .calendar-day: number (with a dot for today), holiday tag, booking dots; selected = green outline. */
@Composable
internal fun DayCell(
    day: LocalDate,
    holiday: CalendarHoliday?,
    dots: List<Color>,
    selected: Boolean,
    today: Boolean,
    greyed: Boolean,
    closed: Boolean,
    onClick: () -> Unit,
) {
    val web = MaterialTheme.webColors
    val look = holiday?.let { holidayLook(it.type) }
    val bg = when {
        selected -> web.activeLight
        look != null -> look.bg
        greyed -> web.border
        else -> web.card
    }
    val border = when {
        selected -> web.activeGreen
        look != null -> look.border
        else -> web.border
    }
    val hatch = look?.tagText?.copy(alpha = 0.10f) ?: Color.Transparent
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.82f)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .then(if (closed) Modifier.drawBehind {
                // .is-closed-day: diagonal hatching on top of the tint.
                val step = 6.dp.toPx()
                var x = -size.height
                while (x < size.width) {
                    drawLine(hatch, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 3.dp.toPx())
                    x += step * 2
                }
            } else Modifier)
            .border(BorderStroke(if (selected) 2.dp else 1.dp, border), RoundedCornerShape(8.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 3.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                day.dayOfMonth.toString(),
                fontSize = 13.sp,
                fontWeight = if (selected || today) FontWeight.Bold else FontWeight.SemiBold,
                color = if (greyed && look == null) web.muted else MaterialTheme.colorScheme.onSurface,
            )
            if (today) Box(Modifier.padding(start = 3.dp).size(4.dp).clip(CircleShape).background(web.activeGreen))
        }
        if (holiday != null && look != null) {
            Text(
                (if (holiday.type == "closed") "✕ " else "★ ") + (holiday.name ?: ""),
                fontSize = 8.sp, lineHeight = 9.sp, fontWeight = FontWeight.Bold,
                color = look.tagText, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 1.dp).clip(RoundedCornerShape(3.dp)).background(look.tagBg).padding(horizontal = 2.dp),
            )
        }
        Box(Modifier.weight(1f))
        if (dots.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.align(Alignment.End).graphicsLayer { alpha = if (greyed) 0.55f else 1f }) {
                dots.forEach { Box(Modifier.size(6.dp).clip(CircleShape).background(it)) }
            }
        }
    }
}

/** .calendar-holiday-legend: the holiday kinds in view (nothing when there are none). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HolidayLegend(kinds: Set<String>, note: Boolean = false) {
    if (kinds.isEmpty()) return
    val web = MaterialTheme.webColors
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
        listOf(
            "regular" to "Regular holiday", "special" to "Special non-working day",
            "closed" to "OSAS closed", "regional" to "Regional (not observed in Manila)",
        ).filter { it.first in kinds }.forEach { (t, label) ->
            val look = holidayLook(t)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(look.bg).border(1.dp, look.border, RoundedCornerShape(3.dp)))
                Text(label, fontSize = 12.sp, color = web.muted)
            }
        }
        if (note && ("regular" in kinds || "closed" in kinds)) {
            Text("Regular holidays and OSAS closed dates can't be picked.", fontSize = 12.sp, color = web.muted)
        }
    }
}

/** .activity-form-calendar-legend: what the dots mean. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AvailabilityLegend(modifier: Modifier = Modifier) {
    val web = MaterialTheme.webColors
    // Wraps to a new line instead of squeezing the last item.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier) {
        listOf(web.activeGreen to "Approved", Color(0xFFB45309) to "Rescheduled", Color(0xFF38BDF8) to "Pre-approved (tentative)").forEach { (c, label) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(c))
                Text(label, fontSize = 11.5.sp, color = web.muted)
            }
        }
    }
}

/**
 * A date field that opens the calendar picker (holidays and bookings shown), for end dates and
 * reschedules: like the website's end-date picker. [value] is "YYYY-MM-DD" or empty.
 */
@Composable
fun CalendarDateField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    earliest: LocalDate,
    latest: LocalDate,
    campusId: Int?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    supportingText: String? = null,
    clearable: Boolean = false,
) {
    var open by remember { mutableStateOf(false) }
    val shown = parse(value)?.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)) ?: ""
    Box(modifier) {
        OutlinedTextField(
            value = shown,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            placeholder = { Text("Pick a date") },
            supportingText = supportingText?.let { { Text(it) } },
            trailingIcon = {
                if (clearable && value.isNotEmpty() && enabled) TextButton(onClick = { onChange("") }) { Text("Clear") }
                else Icon(AppIcons.Calendar, null, modifier = Modifier.size(20.dp))
            },
            modifier = Modifier.fillMaxWidth(),
        )
        // The whole field opens the picker (but not the Clear button).
        if (enabled) {
            Box(
                Modifier
                    .matchParentSize()
                    .padding(end = if (clearable && value.isNotEmpty()) 72.dp else 0.dp, bottom = if (supportingText != null) 22.dp else 0.dp)
                    .clickable { open = true },
            )
        }
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(label) },
            text = {
                AvailabilityCalendar(
                    selected = value,
                    earliest = earliest,
                    latest = latest,
                    campusId = campusId,
                    onPick = { onChange(it.toString()); open = false },
                )
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
        )
    }
}
