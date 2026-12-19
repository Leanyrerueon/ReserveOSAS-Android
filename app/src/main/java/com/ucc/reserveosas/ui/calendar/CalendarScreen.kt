package com.ucc.reserveosas.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.ucc.reserveosas.ui.theme.webColors
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Phase 2e: the website's "Activity Schedule" page (views/calendar/index.php + _widget.php) on a
 * phone. [campuses] is the campus list for faculty advisers and the Super Admin (empty for everyone
 * else, who always see their own campus). [onOpenRequest] is set for OSAS, who can open any request
 * on their campus; requesters only see the details here.
 */
@Composable
fun CalendarScreen(vm: CalendarViewModel, campuses: List<CampusOption>, onBack: () -> Unit, onOpenRequest: ((Int) -> Unit)?) {
    LaunchedEffect(Unit) { vm.open() }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader(
            "Activity Schedule", onBack,
            subtitle = "Approved and rescheduled activities across campuses." + if (campuses.isNotEmpty()) " Use the campus filter to narrow it down." else "",
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            CalendarContent(
                vm, campuses, onOpenRequest,
                Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            )
        }
    }
}

/**
 * The calendar card and the selected day's activities, without the page around them: the Activity
 * Schedule screen and the requester Dashboard's "Availability Calendar" both show it. Call vm.open() first.
 */
@Composable
fun CalendarContent(vm: CalendarViewModel, campuses: List<CampusOption>, onOpenRequest: ((Int) -> Unit)?, modifier: Modifier = Modifier) {
    val web = MaterialTheme.webColors
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = modifier) {
        // .school-calendar-card
        Surface(color = web.card, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, web.border), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                // .school-calendar-header: ← Today → and the month.
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(vm.month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Row(
                        Modifier.height(IntrinsicSize.Min).clip(RoundedCornerShape(8.dp)).border(1.dp, web.border, RoundedCornerShape(8.dp)),
                    ) {
                        NavButton("←", vm::previousMonth)
                        Box(Modifier.width(1.dp).fillMaxHeight().background(web.border))
                        NavButton("Today", vm::today, bold = true)
                        Box(Modifier.width(1.dp).fillMaxHeight().background(web.border))
                        NavButton("→", vm::nextMonth)
                    }
                }
                vm.error?.let { MessageBox(it, isError = true) }
                MonthGrid(vm)
                HolidayLegend(
                    vm.holidays.filterKeys { runCatching { YearMonth.from(LocalDate.parse(it)) == vm.month }.getOrDefault(false) }
                        .values.map { it.type ?: "regular" }.toSet(),
                    note = true,
                )
                AvailabilityLegend()
            }
        }
        DayEvents(vm, onOpenRequest)
    }
}

@Composable
private fun NavButton(text: String, onClick: () -> Unit, bold: Boolean = false) {
    Text(
        text,
        fontSize = 14.sp,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/** Sunday-first month grid; days of the months on each side are faded. */
@Composable
private fun MonthGrid(vm: CalendarViewModel) {
    val web = MaterialTheme.webColors
    val first = vm.month.atDay(1)
    val start = first.minusDays((first.dayOfWeek.value % 7).toLong())   // Back to Sunday.
    val weeks = ((first.dayOfWeek.value % 7) + vm.month.lengthOfMonth() + 6) / 7
    val today = LocalDate.now()

    Box {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row {
                listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach {
                    Text(it, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, color = web.muted, modifier = Modifier.weight(1f))
                }
            }
            for (w in 0 until weeks) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (d in 0 until 7) {
                        val day = start.plusDays((w * 7 + d).toLong())
                        val key = day.toString()
                        val inMonth = day.month == vm.month.month
                        Box(Modifier.weight(1f).alpha(if (inMonth) 1f else 0.4f)) {
                            DayCell(
                                day = day,
                                holiday = vm.holidays[key],
                                dots = vm.events[key].orEmpty().take(3).map { dotColor(it.status, it.is_tentative, web.activeGreen) },
                                selected = day == vm.selected,
                                today = day == today,
                                greyed = false,
                                closed = vm.holidays[key]?.blocking == true,
                                onClick = { vm.selectDay(day) },
                            )
                        }
                    }
                }
            }
        }
        if (vm.loading) CircularProgressIndicator(Modifier.align(Alignment.Center).size(32.dp))
    }
}

/**
 * .school-calendar-day-events: the picked day, whether it's open, its holiday, then each activity
 * with a coloured bar on the left (approved green, rescheduled amber, pre-approved blue).
 */
@Composable
private fun DayEvents(vm: CalendarViewModel, onOpenRequest: ((Int) -> Unit)?) {
    val web = MaterialTheme.webColors
    val day = vm.selected
    val events = vm.events[day.toString()].orEmpty().sortedBy { it.start_time }
    val holiday = vm.holidays[day.toString()]
    Surface(color = web.card, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, web.border), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                when {
                    holiday?.blocking == true -> "Not available"
                    events.isEmpty() -> "Available"
                    else -> "${events.size} ${if (events.size == 1) "activity" else "activities"} scheduled"
                },
                fontSize = 18.sp, fontWeight = FontWeight.Bold,
                color = when {
                    holiday?.blocking == true -> web.danger
                    events.isEmpty() -> web.activeText
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
            Text(day.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.US)), fontSize = 13.sp, color = web.muted)
            holiday?.let { h ->
                MessageBox(
                    "${h.name ?: "Holiday"} · ${h.label ?: h.type ?: ""}" +
                        if (h.blocking) ". Requests can't be scheduled on this day." else ": activities are allowed, but check that the venue and people are available.",
                    isError = h.blocking,
                )
            }
            if (events.isEmpty() && holiday?.blocking != true) {
                Text("No activities on this day.", style = MaterialTheme.typography.bodyMedium, color = web.muted)
            }
            events.forEach { e -> EventItem(e, onOpenRequest) }
        }
    }
}

/** .day-event-item: accent bar, time, title, venue / campus / type, and the extra details. */
@Composable
private fun EventItem(e: CalendarEvent, onOpenRequest: ((Int) -> Unit)?) {
    val web = MaterialTheme.webColors
    val accent = dotColor(e.status, e.is_tentative, web.activeGreen)
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, web.border, RoundedCornerShape(10.dp))
            .then(if (onOpenRequest != null) Modifier.clickable { onOpenRequest(e.id) } else Modifier),
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(accent))
        Column(Modifier.weight(1f).padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(RequestFormat.timeRange(e.start_time, e.end_time), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = web.muted, modifier = Modifier.weight(1f))
                StatusBadge(e.status, e.status_label)
            }
            Text(e.title ?: "", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(listOfNotNull(e.venue, e.campus_name, e.activity_type).joinToString(" · "), fontSize = 13.sp, color = web.muted)
            val extra = listOfNotNull(
                e.organization_name,
                e.submitted_by_name?.let { "by $it" },
                e.expected_participants?.let { "$it participants" },
                e.end_date?.takeIf { it.isNotBlank() }?.let { "until ${RequestFormat.date(it)}" },
            )
            if (extra.isNotEmpty()) Text(extra.joinToString(" · "), fontSize = 13.sp, color = web.muted)
            if (e.is_tentative == true) Badge("Tentative: waiting for the signed form", Tone.Info)
            if (onOpenRequest != null) Text("Open request ›", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = web.activeText)
        }
    }
}
