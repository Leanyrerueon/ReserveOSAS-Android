package com.ucc.reserveosas.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.ucc.reserveosas.ui.components.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ucc.reserveosas.calendar.CalendarViewModel
import com.ucc.reserveosas.model.CalendarEvent
import com.ucc.reserveosas.model.CampusOption
import com.ucc.reserveosas.ui.components.DropdownField
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.ScreenHeader
import com.ucc.reserveosas.ui.requests.Badge
import com.ucc.reserveosas.ui.requests.RequestFormat
import com.ucc.reserveosas.ui.requests.StatusBadge
import com.ucc.reserveosas.ui.requests.Tone
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// The website's calendar colours: approved green, rescheduled amber, pre-approved (tentative) blue.
private fun statusColor(status: String): Color = when (status) {
    "pre_approved" -> Tone.Info.text
    "rescheduled" -> Tone.Pending.text
    else -> Tone.Success.text
}

/**
 * Screen 9: the activity calendar. [campuses] is the campus list for faculty advisers and the Super
 * Admin (empty for everyone else, who always see their own campus). [onOpenRequest] is set for OSAS,
 * who can open any request on their campus; requesters only see the details here.
 */
@Composable
fun CalendarScreen(vm: CalendarViewModel, campuses: List<CampusOption>, onBack: () -> Unit, onOpenRequest: ((Int) -> Unit)?) {
    LaunchedEffect(Unit) { vm.open() }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader("Calendar", onBack)
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            CalendarContent(
                vm, campuses, onOpenRequest,
                Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 32.dp),
            )
        }
    }
}

/**
 * The month grid, legend and day details, without the page around them: the Calendar screen and
 * the requester Dashboard's "Availability Calendar" (Phase 2b) both show it. Call vm.open() first.
 */
@Composable
fun CalendarContent(vm: CalendarViewModel, campuses: List<CampusOption>, onOpenRequest: ((Int) -> Unit)?, modifier: Modifier = Modifier) {
    val m = vm.month
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = modifier,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = vm::previousMonth) { Text("‹") }
                    Text(
                        m.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = vm::nextMonth) { Text("›") }
                    TextButton(onClick = vm::today) { Text("Today") }
                }
                if (campuses.isNotEmpty()) {
                    DropdownField(
                        label = "Campus",
                        selectedText = campuses.firstOrNull { it.id == vm.campusId }?.name ?: "All campuses",
                        items = listOf<Int?>(null) + campuses.map { it.id },
                        itemText = { id -> campuses.firstOrNull { it.id == id }?.name ?: "All campuses" },
                        onSelect = vm::selectCampus,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                vm.error?.let { MessageBox(it, isError = true) }
                MonthGrid(vm)
                Legend()
                DayDetails(vm, onOpenRequest)
            }
}

/** Sunday-first month grid, with the days of the months on each side to fill the weeks. */
@Composable
private fun MonthGrid(vm: CalendarViewModel) {
    val first = vm.month.atDay(1)
    val start = first.minusDays((first.dayOfWeek.value % 7).toLong())   // Back to Sunday.
    val weeks = ((first.dayOfWeek.value % 7) + vm.month.lengthOfMonth() + 6) / 7
    val today = LocalDate.now()

    Box {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row {
                listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach {
                    Text(it, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                }
            }
            for (w in 0 until weeks) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (d in 0 until 7) {
                        val day = start.plusDays((w * 7 + d).toLong())
                        DayCell(
                            day = day,
                            inMonth = day.month == vm.month.month,
                            isToday = day == today,
                            isSelected = day == vm.selected,
                            events = vm.events[day.toString()].orEmpty(),
                            holiday = vm.holidays[day.toString()],
                            onClick = { vm.selectDay(day) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        if (vm.loading) CircularProgressIndicator(Modifier.align(Alignment.Center).size(32.dp))
    }
}

@Composable
private fun DayCell(
    day: LocalDate,
    inMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    events: List<CalendarEvent>,
    holiday: com.ucc.reserveosas.model.CalendarHoliday?,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val shape = RoundedCornerShape(8.dp)
    val bg = when {
        holiday?.blocking == true -> Tone.Danger.background
        holiday != null -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.surface
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .aspectRatio(0.85f)
            .background(bg, shape)
            .then(if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(top = 4.dp),
    ) {
        Text(
            day.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            color = when {
                !inMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                isToday -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
        if (events.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 2.dp)) {
                events.take(3).forEach { Box(Modifier.size(6.dp).background(statusColor(it.status), CircleShape)) }
            }
            if (events.size > 3) Text("+${events.size - 3}", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun Legend() {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        LegendItem(Tone.Success.text, "Approved")
        LegendItem(Tone.Pending.text, "Rescheduled")
        LegendItem(Tone.Info.text, "Pre-approved")
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(14.dp).background(Tone.Danger.background, RoundedCornerShape(3.dp)))
        Text("No requests (holiday or OSAS closed)", style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Text(" $label", style = MaterialTheme.typography.labelSmall)
    }
}

/** The selected day: its holiday, then its activities. */
@Composable
private fun DayDetails(vm: CalendarViewModel, onOpenRequest: ((Int) -> Unit)?) {
    val day = vm.selected
    val events = vm.events[day.toString()].orEmpty()
    val holiday = vm.holidays[day.toString()]
    Text(day.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.US)), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    holiday?.let { h ->
        MessageBox(
            "${h.name ?: "Holiday"}: ${h.label ?: h.type ?: ""}." + if (h.blocking) " Requests can't be scheduled on this day." else "",
            isError = h.blocking,
        )
    }
    if (events.isEmpty()) {
        Text("No activities.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    events.sortedBy { it.start_time }.forEach { e -> EventCard(e, onOpenRequest) }
}

@Composable
private fun EventCard(e: CalendarEvent, onOpenRequest: ((Int) -> Unit)?) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().let { if (onOpenRequest != null) it.clickable { onOpenRequest(e.id) } else it },
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(RequestFormat.timeRange(e.start_time, e.end_time), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                StatusBadge(e.status, e.status_label)
            }
            Text(e.title ?: "", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                listOfNotNull(e.venue, e.campus_name, e.activity_type).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val extra = listOfNotNull(
                e.organization_name,
                e.submitted_by_name?.let { "by $it" },
                e.expected_participants?.let { "$it participants" },
                e.end_date?.takeIf { it.isNotBlank() }?.let { "until ${RequestFormat.date(it)}" },
            )
            if (extra.isNotEmpty()) Text(extra.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (e.is_tentative == true) Badge("Tentative: waiting for the signed form", Tone.Info)
            if (onOpenRequest != null) Text("Open request ›", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}
