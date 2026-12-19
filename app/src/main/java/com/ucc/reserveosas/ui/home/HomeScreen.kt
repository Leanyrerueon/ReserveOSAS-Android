package com.ucc.reserveosas.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ucc.reserveosas.calendar.CalendarViewModel
import com.ucc.reserveosas.dashboard.DashboardViewModel
import com.ucc.reserveosas.model.CampusOption
import com.ucc.reserveosas.model.Dashboard
import com.ucc.reserveosas.model.User
import com.ucc.reserveosas.nav.Destination
import com.ucc.reserveosas.ui.calendar.CalendarContent
import com.ucc.reserveosas.ui.components.AppIcons
import com.ucc.reserveosas.ui.components.Card
import com.ucc.reserveosas.ui.components.CardField
import com.ucc.reserveosas.ui.components.DropdownField
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.requests.RequestFormat
import com.ucc.reserveosas.ui.requests.StatusBadge
import com.ucc.reserveosas.ui.theme.webColors

/**
 * Home (Phase 2b): the website's Dashboard on a phone (views/dashboard/index.php + mobile.css).
 * Requesters: three counts and the availability calendar. OSAS: five counts, the latest requests
 * and the pending reschedule requests.
 */
@Composable
fun HomeScreen(
    user: User,
    offline: Boolean,
    message: String?,
    onDismissMessage: () -> Unit,
    onRetry: () -> Unit,
    vm: DashboardViewModel,
    calendar: CalendarViewModel,
    /** Faculty advisers can switch campuses on the calendar (empty for everyone else). */
    calendarCampuses: List<CampusOption>,
    onOpen: (Destination) -> Unit,
) {
    LaunchedEffect(Unit) {
        vm.load()
        if (!isOsas(user)) calendar.open()
    }
    val d = vm.data

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    ) {
        Column(
            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 32.dp),
        ) {
            PageHeader(
                title = "Dashboard",
                subtitle = if (isOsas(user)) "Welcome back, ${user.full_name}! Here's what's happening today."
                else "Welcome back, ${user.full_name}!",
                location = user.campus_name ?: if (isOsas(user)) "All Campuses" else null,
            )

            if (offline) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MessageBox("Can't reach the server. Showing your saved details.", isError = true, modifier = Modifier.weight(1f))
                }
                TextButton(onClick = onRetry) { Text("Retry") }
            }
            if (message != null) {
                Spacer(Modifier.height(12.dp))
                MessageBox(message, isError = false, onDismiss = onDismissMessage)
            }
            if (vm.error != null && d == null && !offline) {
                Spacer(Modifier.height(12.dp))
                MessageBox(vm.error!!, isError = true, onDismiss = vm::load)
            }

            Spacer(Modifier.height(16.dp))
            when {
                d == null && vm.loading -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                d != null && d.side == "osas" -> OsasDashboard(d, user, vm, onOpen)
                d != null -> RequesterStats(d, onOpen)
            }

            if (!isOsas(user)) {
                SectionTitle("Availability Calendar")
                CalendarContent(calendar, calendarCampuses, onOpenRequest = null)
            }
        }
    }
}

private fun isOsas(user: User) = user.role == "osas_staff" || user.role == "osas_admin"

/** .dash-header-bar on phones: 22px title, muted subtitle, the campus pill; a line underneath. */
@Composable
private fun PageHeader(title: String, subtitle: String?, location: String?) {
    val web = MaterialTheme.webColors
    Column(Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = web.muted, modifier = Modifier.padding(top = 4.dp))
        }
        if (location != null) {
            Surface(
                color = web.card,
                shape = RoundedCornerShape(50),
                border = androidx.compose.foundation.BorderStroke(1.dp, web.border),
                modifier = Modifier.padding(top = 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(AppIcons.Pin, null, tint = web.activeText, modifier = Modifier.size(14.dp))
                    Text(location, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = web.border)
    }
}

/** .stat-grid on phones: two tiles per row; an odd last tile spans the row. */
@Composable
private fun StatGrid(tiles: List<StatTile>, onOpen: (Destination) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tiles.chunked(2).forEach { row ->
            // Both cards as tall as the taller one (a label may wrap to two lines).
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
                row.forEach { StatCard(it, Modifier.weight(1f).fillMaxHeight(), onOpen) }
            }
        }
    }
}

private data class StatTile(val value: Int, val label: String, val icon: ImageVector, val opens: Destination?)

/** .stat-card: icon in a pale green square, the number in 28px bold, the label muted. */
@Composable
private fun StatCard(tile: StatTile, modifier: Modifier, onOpen: (Destination) -> Unit) {
    val web = MaterialTheme.webColors
    Card(modifier = modifier.then(if (tile.opens != null) Modifier.clickable { onOpen(tile.opens) } else Modifier)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(web.activeLight),
            ) {
                Icon(tile.icon, null, tint = web.activeText, modifier = Modifier.size(20.dp))
            }
            Text(tile.value.toString(), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurface)
            Text(tile.label, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = web.muted)
        }
    }
}

@Composable
private fun RequesterStats(d: Dashboard, onOpen: (Destination) -> Unit) {
    StatGrid(
        listOf(
            StatTile(d.stats.pending ?: 0, "My Pending Requests", AppIcons.History, Destination.Requests),
            StatTile(d.stats.upcoming ?: 0, "My Upcoming Activities", AppIcons.Calendar, Destination.Requests),
            StatTile(d.stats.signing ?: 0, "Bring Form for Signatures", AppIcons.Clipboard, Destination.Requests),
        ),
        onOpen,
    )
}

@Composable
private fun OsasDashboard(d: Dashboard, user: User, vm: DashboardViewModel, onOpen: (Destination) -> Unit) {
    val web = MaterialTheme.webColors
    val s = d.stats
    StatGrid(
        listOf(
            StatTile(s.pending ?: 0, "Pending Requests", AppIcons.History, Destination.ReviewQueue("review")),
            StatTile(s.signing ?: 0, "Awaiting Signatures", AppIcons.Clipboard, Destination.ReviewQueue("signing")),
            StatTile(s.approved_this_month ?: 0, "Approved This Month", AppIcons.Calendar, Destination.Calendar),
            StatTile(s.pending_reschedules ?: 0, "Pending Reschedules", AppIcons.History, Destination.ReviewQueue("reschedules")),
            // User Management is Super Admin only, so staff get a plain tile.
            StatTile(s.users ?: 0, "Registered Users", AppIcons.Users, if (user.role == "osas_admin") Destination.Users else null),
        ),
        onOpen,
    )

    SectionTitle("Recent Activity & Reschedule Requests")
    val campuses = d.campuses.orEmpty()
    if (campuses.isNotEmpty()) {
        DropdownField(
            label = "Campus",
            selectedText = campuses.firstOrNull { it.id == vm.recentCampus }?.name ?: "All campuses",
            items = listOf<Int?>(null) + campuses.map { it.id },
            itemText = { id -> campuses.firstOrNull { it.id == id }?.name ?: "All campuses" },
            onSelect = vm::selectCampus,
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        )
    }
    val showCampus = campuses.isNotEmpty() && vm.recentCampus == null
    val recent = d.recent.orEmpty()
    if (recent.isEmpty()) {
        EmptyCard(if (vm.recentCampus != null) "No activity requests for this campus yet." else "No activity requests yet.")
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        recent.forEach { r ->
            Card(Modifier.fillMaxWidth().clickable { onOpen(Destination.RequestDetail(r.id)) }) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Text(r.title ?: "", style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                    HorizontalDivider(color = web.border)
                    CardField("Organization") { Text(r.organization ?: "—") }
                    if (showCampus) CardField("Campus") { Text(r.campus ?: "—") }
                    CardField("Date") { Text(RequestFormat.date(r.activity_date)) }
                    CardField("Status", showDivider = false) { StatusBadge(r.status, r.status_label) }
                }
            }
        }
    }

    SectionTitle("Pending Reschedule Requests")
    val reschedules = d.recent_reschedules.orEmpty()
    if (reschedules.isEmpty()) {
        EmptyCard(if (vm.recentCampus != null) "No pending reschedule requests for this campus." else "No pending reschedule requests.")
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        reschedules.forEach { r ->
            Card(Modifier.fillMaxWidth().clickable { onOpen(Destination.ReviewQueue("reschedules")) }) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Text(r.title ?: "", style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                    HorizontalDivider(color = web.border)
                    CardField("Requested New Date") { Text(RequestFormat.date(r.new_date)) }
                    CardField("Reason", showDivider = false) { Text(r.reason ?: "") }
                }
            }
        }
    }
}

/** .section-title: 16px semibold, 32px above. */
@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 32.dp, bottom = 12.dp),
    )
}

/** .my-requests-empty: a muted line, centred, in a card. */
@Composable
private fun EmptyCard(text: String) {
    Card(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.webColors.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
        )
    }
}
