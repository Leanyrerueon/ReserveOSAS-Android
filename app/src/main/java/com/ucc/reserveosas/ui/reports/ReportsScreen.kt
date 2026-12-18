@file:OptIn(ExperimentalMaterial3Api::class)

package com.ucc.reserveosas.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.ucc.reserveosas.ui.components.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import com.ucc.reserveosas.ui.components.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ucc.reserveosas.model.CampusOption
import com.ucc.reserveosas.model.MonthlyReport
import com.ucc.reserveosas.model.ReportActivity
import com.ucc.reserveosas.reports.ReportsViewModel
import com.ucc.reserveosas.requests.DocumentFiles
import com.ucc.reserveosas.ui.components.DropdownField
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.ScreenHeader
import com.ucc.reserveosas.ui.requests.RequestFormat
import com.ucc.reserveosas.ui.requests.StatusBadge
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The website's status groups (ReportController::STATUS_GROUPS), to filter the activity list. */
private val STATUS_GROUPS = mapOf(
    "approved" to listOf("approved"),
    "cancelled" to listOf("cancelled"),
    "pending" to listOf("submitted", "under_review", "pending"),
    "pre_approved" to listOf("pre_approved"),
    "rescheduled" to listOf("rescheduled"),
    "declined" to listOf("declined"),
    "incomplete" to listOf("incomplete"),
    "expired" to listOf("expired"),
)

private val CURRICULAR = Color(0xFF16332A)     // The brand green.
private val NON_ACADEMIC = Color(0xFFC9A227)   // A warm gold, readable next to it.

/**
 * Screen 8a: monthly report for OSAS. [campuses] is the Super Admin's campus list (empty for staff,
 * who always see their own campus). Tapping an activity opens it ([onOpenRequest]).
 */
@Composable
fun ReportsScreen(vm: ReportsViewModel, campuses: List<CampusOption>, onBack: () -> Unit, onOpenRequest: (Int) -> Unit) {
    LaunchedEffect(Unit) { vm.open() }
    val context = LocalContext.current
    val r = vm.report

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader("Reports", onBack)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            TextButton(onClick = vm::previousMonth, enabled = !vm.loading) { Text("‹ Previous") }
            Text(
                vm.month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = vm::nextMonth, enabled = !vm.loading) { Text("Next ›") }
        }
        if (campuses.isNotEmpty()) {
            DropdownField(
                label = "Campus",
                selectedText = campuses.firstOrNull { it.id == vm.campusId }?.name ?: "All campuses",
                items = listOf<Int?>(null) + campuses.map { it.id },
                itemText = { id -> campuses.firstOrNull { it.id == id }?.name ?: "All campuses" },
                onSelect = vm::selectCampus,
                enabled = !vm.loading,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        vm.error?.let { MessageBox(it, isError = true, onDismiss = vm::clearError, modifier = Modifier.padding(horizontal = 16.dp)) }

        PullToRefreshBox(isRefreshing = vm.loading && r != null, onRefresh = vm::load, modifier = Modifier.fillMaxSize()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 32.dp, top = 4.dp),
                ) {
                    when {
                        r == null && vm.loading -> Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        r == null -> OutlinedButton(onClick = vm::load, modifier = Modifier.fillMaxWidth()) { Text("Try again") }
                        else -> {
                            Text(
                                "${r.campus_name ?: "All campuses"} · ${r.month_label ?: ""}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Headline(r)
                            SummaryTable(r)
                            TopTypes(r)
                            Activities(vm, r, onOpenRequest)
                            Section("Export (CSV)") {
                                Text(
                                    "The same file as the website's export, to open in Sheets or Excel, or send by email.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                val share = { status: String ->
                                    vm.export(status) { file ->
                                        DocumentFiles.share(context, file, "text/csv", "ReserveOSAS report ${r.month_label ?: ""}")
                                            ?.let(vm::showError)
                                    }
                                }
                                OutlinedButton(onClick = { share("approved_all") }, enabled = vm.exporting == null, modifier = Modifier.fillMaxWidth()) {
                                    Text(if (vm.exporting == "approved_all") "Preparing…" else "Approved activities (incl. rescheduled)")
                                }
                                OutlinedButton(onClick = { share("all") }, enabled = vm.exporting == null, modifier = Modifier.fillMaxWidth()) {
                                    Text(if (vm.exporting == "all") "Preparing…" else "Every request of the month")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Total requests and the approval rate (approved or rescheduled, of those decided). */
@Composable
private fun Headline(r: MonthlyReport) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatTile("Requests", (r.totals?.all ?: 0).toString(), Modifier.weight(1f))
        StatTile("Approved", ((r.summary?.get("approved")?.all ?: 0) + (r.summary?.get("rescheduled")?.all ?: 0)).toString(), Modifier.weight(1f))
        StatTile("Approval rate", r.approval_rate?.all?.let { "$it%" } ?: "—", Modifier.weight(1f))
    }
    r.approval_rate?.let { a ->
        if (a.curricular != null || a.non_academic != null) {
            Text(
                "Approval rate: curricular ${a.curricular?.let { "$it%" } ?: "—"} · non-academic ${a.non_academic?.let { "$it%" } ?: "—"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Counts per status group, split curricular / non-academic, with totals. */
@Composable
private fun SummaryTable(r: MonthlyReport) {
    Section("By status") {
        TableRow("Status", "Curr.", "Non-ac.", "All", header = true)
        HorizontalDivider()
        r.summary.orEmpty().forEach { (_, row) ->
            TableRow(row.label ?: "", row.curricular.toString(), row.non_academic.toString(), row.all.toString())
        }
        HorizontalDivider()
        r.totals?.let { TableRow("Total", it.curricular.toString(), it.non_academic.toString(), (it.all ?: 0).toString(), header = true) }
    }
}

@Composable
private fun TableRow(label: String, a: String, b: String, c: String, header: Boolean = false) {
    val weight = if (header) FontWeight.SemiBold else FontWeight.Normal
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, fontWeight = weight, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        listOf(a, b, c).forEach {
            Text(it, fontWeight = weight, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End, modifier = Modifier.width(64.dp))
        }
    }
}

/** The most requested activity types as stacked bars (curricular + non-academic). */
@Composable
private fun TopTypes(r: MonthlyReport) {
    val types = r.topTypes
    if (types.isEmpty()) return
    val max = types.maxOf { it.second.curricular + it.second.non_academic }.coerceAtLeast(1)
    Section("Most requested activity types") {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Legend(CURRICULAR, "Curricular")
            Legend(NON_ACADEMIC, "Non-academic")
        }
        types.forEach { (name, c) ->
            val total = c.curricular + c.non_academic
            Column(Modifier.padding(top = 6.dp)) {
                Row {
                    Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(total.toString(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
                Row(Modifier.fillMaxWidth().height(10.dp)) {
                    if (c.curricular > 0) Box(Modifier.weight(c.curricular.toFloat()).fillMaxHeight().background(CURRICULAR, RoundedCornerShape(2.dp)))
                    if (c.non_academic > 0) Box(Modifier.weight(c.non_academic.toFloat()).fillMaxHeight().background(NON_ACADEMIC, RoundedCornerShape(2.dp)))
                    if (max - total > 0) Box(Modifier.weight((max - total).toFloat()).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(12.dp).height(12.dp).background(color, RoundedCornerShape(2.dp)))
        Text(" $label", style = MaterialTheme.typography.labelMedium)
    }
}

/** Every request of the month, with a status filter like the website's cards. */
@Composable
private fun Activities(vm: ReportsViewModel, r: MonthlyReport, onOpenRequest: (Int) -> Unit) {
    val all = r.activities.orEmpty()
    val statuses = vm.statusFilter?.let { STATUS_GROUPS[it] }
    val shown = if (statuses == null) all else all.filter { it.status in statuses }
    Section("Activities (${shown.size})") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { FilterChip(selected = vm.statusFilter == null, onClick = { vm.statusFilter = null }, label = { Text("All") }) }
            items(r.summary.orEmpty().entries.filter { it.value.all > 0 }.toList()) { (key, row) ->
                FilterChip(
                    selected = vm.statusFilter == key,
                    onClick = { vm.statusFilter = key },
                    label = { Text("${row.label ?: key} (${row.all})") },
                )
            }
        }
        if (shown.isEmpty()) {
            Text("No requests.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        shown.forEachIndexed { i, a ->
            if (i > 0) HorizontalDivider()
            ActivityRow(a) { onOpenRequest(a.request_id) }
        }
    }
}

@Composable
private fun ActivityRow(a: ReportActivity, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(a.activity_title ?: "", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                listOfNotNull(
                    a.reference_code,
                    RequestFormat.dateRange(a.activity_date, a.end_date),
                    a.activity_type,
                    if (a.category == "curricular") "Curricular" else "Non-academic",
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            a.organization_name?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        StatusBadge(a.status, null)
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}
