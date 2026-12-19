@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.ucc.reserveosas.ui.reports

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ucc.reserveosas.model.CampusOption
import com.ucc.reserveosas.model.MonthlyReport
import com.ucc.reserveosas.model.ReportActivity
import com.ucc.reserveosas.model.ReportCounts
import com.ucc.reserveosas.reports.ReportsViewModel
import com.ucc.reserveosas.requests.DocumentFiles
import com.ucc.reserveosas.ui.components.AppIcons
import com.ucc.reserveosas.ui.components.Card
import com.ucc.reserveosas.ui.components.DropdownField
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.OutlinedButton
import com.ucc.reserveosas.ui.components.ScreenHeader
import com.ucc.reserveosas.ui.requests.PageTabs
import com.ucc.reserveosas.ui.requests.RequestFormat
import com.ucc.reserveosas.ui.theme.webColors
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The website's status groups (ReportController::STATUS_GROUPS), plus its two combined filters. */
private val STATUS_GROUPS = mapOf(
    "approved" to listOf("approved"),
    "cancelled" to listOf("cancelled"),
    "pending" to listOf("submitted", "under_review", "pending"),
    "pre_approved" to listOf("pre_approved"),
    "rescheduled" to listOf("rescheduled"),
    "declined" to listOf("declined"),
    "incomplete" to listOf("incomplete"),
    "expired" to listOf("expired"),
    "approved_all" to listOf("approved", "rescheduled"),
    "decided" to listOf("approved", "rescheduled", "declined"),
)

/** The website's Status dropdown, in its order. */
private val LIST_STATUSES = listOf(
    "approved" to "Approved", "cancelled" to "Cancelled", "pending" to "Pending", "pre_approved" to "Pre-approved",
    "rescheduled" to "Rescheduled", "declined" to "Declined", "incomplete" to "Returned", "expired" to "Expired",
    "approved_all" to "Approved + Rescheduled", "decided" to "Approved, Rescheduled or Declined",
)

private val STATUS_LABEL = mapOf(
    "submitted" to "Submitted", "under_review" to "Under review", "pending" to "Pending", "pre_approved" to "Pre-approved",
    "approved" to "Approved", "rescheduled" to "Rescheduled", "incomplete" to "Returned (incomplete)",
    "declined" to "Declined", "cancelled" to "Cancelled", "expired" to "Expired",
)

private fun categoryLabel(c: String?) = if (c == "curricular") "Curricular" else "Non-Academic"

/** reports.css: --cur and --non (lighter in dark mode). */
@Composable private fun curColor() = if (MaterialTheme.webColors.isDark) Color(0xFF3AA874) else Color(0xFF1F7A4F)
@Composable private fun nonColor() = if (MaterialTheme.webColors.isDark) Color(0xFFC2872A) else Color(0xFFB7791F)

/**
 * Phase 2f-2: the website's Reports page (views/reports/index.php) on a phone. Monthly Summary
 * (with the Super Admin's "Audit Logs" tab, [onOpenAuditLog]), the month and campus fields,
 * Export CSV, then the report: headline cards, most requested activity types (Combo / Line / Bar),
 * Curricular vs Non-Academic, Activities for the month, Requests by status. Every number filters
 * the activity list and scrolls to it, as on the website.
 */
@Composable
fun ReportsScreen(
    vm: ReportsViewModel,
    campuses: List<CampusOption>,
    onBack: () -> Unit,
    onOpenRequest: (Int) -> Unit,
    onOpenAuditLog: (() -> Unit)? = null,
) {
    LaunchedEffect(Unit) { vm.open() }
    val context = LocalContext.current
    val r = vm.report
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    // Where the scroll box and the "Activities for…" block sit on screen, to scroll to the list after a tap.
    var boxY by remember { mutableFloatStateOf(0f) }
    var activitiesY by remember { mutableFloatStateOf(0f) }
    val drill: (String?, String?, String?) -> Unit = { status, category, type ->
        vm.drill(status, category, type)
        val target = (scroll.value + activitiesY - boxY).toInt().coerceAtLeast(0)
        scope.launch { scroll.animateScrollTo(target) }
    }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader("Reports", onBack, subtitle = "Monthly summary of activity requests, split into Curricular and Non-Academic.")
        if (onOpenAuditLog != null) {
            PageTabs(
                tabs = listOf("Monthly Summary" to null, "Audit Logs" to null),
                selected = 0,
                onSelect = { if (it == 1) onOpenAuditLog() },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        PullToRefreshBox(isRefreshing = vm.loading && r != null, onRefresh = vm::load, modifier = Modifier.fillMaxSize()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize().onGloballyPositioned { boxY = it.positionInRoot().y }.verticalScroll(scroll)) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 32.dp),
                ) {
                    Toolbar(vm, campuses) {
                        vm.export(vm.statusFilter?.takeIf { it != "all" } ?: "approved_all") { file ->
                            DocumentFiles.share(context, file, "text/csv", "ReserveOSAS report ${r?.month_label ?: ""}")?.let(vm::showError)
                        }
                    }
                    vm.error?.let { MessageBox(it, isError = true, onDismiss = vm::clearError) }
                    when {
                        r == null && vm.loading -> Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        r == null -> OutlinedButton(onClick = vm::load, modifier = Modifier.fillMaxWidth()) { Text("Try again") }
                        else -> Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
                                ReportHead(r)
                                HeadlineCards(vm, r, drill)
                                TopTypes(vm, r, drill)
                                Split(vm, r, drill)
                                Box(Modifier.onGloballyPositioned { activitiesY = it.positionInRoot().y }) {
                                    Activities(vm, r, campuses.isNotEmpty() && vm.campusId == null, onOpenRequest)
                                }
                                StatusTable(vm, r, drill)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** .report-toolbar: Month (with ‹ ›), Campus (Super Admin), Export CSV. Print stays on the website. */
@Composable
private fun Toolbar(vm: ReportsViewModel, campuses: List<CampusOption>, onExport: () -> Unit) {
    val web = MaterialTheme.webColors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Month", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = web.muted)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(web.card)
                .border(1.dp, web.border, RoundedCornerShape(10.dp)),
        ) {
            IconButton(onClick = vm::previousMonth, enabled = !vm.loading) {
                Icon(AppIcons.Back, contentDescription = "Previous month", modifier = Modifier.size(20.dp))
            }
            Text(
                vm.month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)),
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
            )
            IconButton(onClick = vm::nextMonth, enabled = !vm.loading) {
                Icon(AppIcons.ChevronRight, contentDescription = "Next month", modifier = Modifier.size(20.dp))
            }
        }
        if (campuses.isNotEmpty()) {
            DropdownField(
                label = "Campus",
                selectedText = campuses.firstOrNull { it.id == vm.campusId }?.name ?: "All campuses",
                items = listOf<Int?>(null) + campuses.map { it.id },
                itemText = { id -> campuses.firstOrNull { it.id == id }?.name ?: "All campuses" },
                onSelect = vm::selectCampus,
                enabled = !vm.loading,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        OutlinedButton(onClick = onExport, enabled = vm.exporting == null && vm.report != null, modifier = Modifier.fillMaxWidth()) {
            Text(if (vm.exporting != null) "Preparing…" else "Export CSV")
        }
    }
}

/** .report-head: the letterhead. */
@Composable
private fun ReportHead(r: MonthlyReport) {
    val web = MaterialTheme.webColors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Office of Student Affairs and Services · University of Caloocan City", fontSize = 12.sp, color = web.muted)
        Text("Monthly Activity Report: ${r.month_label ?: ""}", fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text(r.campus_name ?: "All campuses", fontSize = 13.sp, color = web.muted)
    }
}

/** .report-cards: four headline numbers, two per row on a phone (as at the website's 900px break). */
@Composable
private fun HeadlineCards(vm: ReportsViewModel, r: MonthlyReport, drill: (String?, String?, String?) -> Unit) {
    val approved = (r.summary?.get("approved")?.all ?: 0) + (r.summary?.get("rescheduled")?.all ?: 0)
    val cards = listOf(
        Triple((r.totals?.all ?: 0).toString(), "Total requests", "all"),
        Triple(approved.toString(), "Approved (incl. rescheduled)", "approved_all"),
        Triple((r.summary?.get("pending")?.all ?: 0).toString(), "Still pending review", "pending"),
        Triple(r.approval_rate?.all?.let { "$it%" } ?: "—", "Approval rate", "decided"),
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        cards.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
                row.forEach { (num, label, status) ->
                    val current = vm.statusFilter == status && vm.categoryFilter == null && vm.typeFilter == null
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .border(1.dp, if (current) curColor() else Color.Transparent, RoundedCornerShape(10.dp))
                            .clickable { drill(status, null, null) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text(num, fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 31.sp)
                        Text(label, fontSize = 12.sp, color = MaterialTheme.webColors.muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockTitle(text: String) {
    Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun Note(text: String) {
    Text(text, fontSize = 13.sp, color = MaterialTheme.webColors.muted)
}

/** Most requested activity types: Combo (bars and a total line), Line, or Bar, like the website's chart. */
@Composable
private fun TopTypes(vm: ReportsViewModel, r: MonthlyReport, drill: (String?, String?, String?) -> Unit) {
    val types = r.topTypes
    if (types.isEmpty()) return
    val web = MaterialTheme.webColors
    var mode by rememberSaveable { mutableStateOf("combo") }
    var picked by rememberSaveable(r.month, r.campus_id) { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BlockTitle("Most requested activity types")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("combo" to "Combo", "line" to "Line", "bar" to "Bar").forEach { (key, label) ->
                val on = mode == key
                Text(
                    label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    color = if (on) Color.White else web.muted,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp))
                        .background(if (on) web.activeGreen else Color.Transparent)
                        .border(1.dp, if (on) web.activeGreen else web.border, RoundedCornerShape(8.dp))
                        .clickable { mode = key }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
        }
        Note("Requests this month by activity type${if (types.size >= 8) " (top 8)" else ""}. Tap a type to see its numbers.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Key(curColor(), "Curricular")
            Key(nonColor(), "Non-Academic")
            if (mode == "combo") Key(web.activeText, "Total", line = true)
        }
        TypeChart(types, mode, picked) { picked = if (picked == it) null else it }
        picked?.let { name ->
            val c = types.firstOrNull { it.first == name }?.second ?: return@let
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.background).padding(12.dp),
            ) {
                Text(name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("${c.curricular} curricular · ${c.non_academic} non-academic · ${c.curricular + c.non_academic} total", fontSize = 13.sp)
                Text(
                    "List its requests", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = web.activeText,
                    modifier = Modifier.clickable { drill(null, null, name) },
                )
            }
        }
    }
}

@Composable
private fun Key(color: Color, label: String, line: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(width = 12.dp, height = if (line) 3.dp else 12.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Text(label, fontSize = 12.5.sp, color = MaterialTheme.webColors.muted)
    }
}

/** The chart, drawn like the website's SVG: y grid with labels, one band per type, shortened x labels. */
@Composable
private fun TypeChart(types: List<Pair<String, ReportCounts>>, mode: String, picked: String?, onPick: (String) -> Unit) {
    val web = MaterialTheme.webColors
    val cur = curColor()
    val non = nonColor()
    val totalColor = web.activeText
    val measurer = rememberTextMeasurer()
    val axisStyle = TextStyle(fontSize = 10.sp, color = web.muted)
    val peak = types.maxOf { it.second.curricular + it.second.non_academic }.coerceAtLeast(1)
    val step = if (peak <= 6) 1 else (peak + 4) / 5
    val yMax = ((peak + step - 1) / step) * step
    val padL = 28.dp
    val padB = 30.dp
    Canvas(
        Modifier.fillMaxWidth().height(230.dp).pointerInput(types) {
            detectTapGestures { pos ->
                val left = padL.toPx()
                val band = (size.width - left) / types.size
                val i = ((pos.x - left) / band).toInt()
                if (pos.x >= left && i in types.indices) onPick(types[i].first)
            }
        },
    ) {
        val left = padL.toPx()
        val top = 8.dp.toPx()
        val base = size.height - padB.toPx()
        val plotH = base - top
        val band = (size.width - left) / types.size
        fun yAt(n: Int) = base - n.toFloat() / yMax * plotH
        fun xAt(i: Int) = left + (i + 0.5f) * band

        // Picked band, then grid lines and y labels.
        types.indexOfFirst { it.first == picked }.takeIf { it >= 0 }?.let { i ->
            drawRect(web.border, topLeft = Offset(left + i * band, top), size = Size(band, plotH))
        }
        var v = 0
        while (v <= yMax) {
            drawLine(web.border, Offset(left, yAt(v)), Offset(size.width, yAt(v)), strokeWidth = 1f)
            val t = measurer.measure(v.toString(), axisStyle)
            drawText(t, topLeft = Offset(left - 6.dp.toPx() - t.size.width, yAt(v) - t.size.height / 2f))
            v += step
        }
        // x labels, cut to the band's width.
        types.forEachIndexed { i, (name, _) ->
            val t = measurer.measure(
                name, axisStyle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                constraints = Constraints(maxWidth = (band - 4.dp.toPx()).toInt().coerceAtLeast(1)),
            )
            drawText(t, topLeft = Offset(xAt(i) - t.size.width / 2f, base + 8.dp.toPx()))
        }
        // Bars: Curricular on the left, Non-Academic on the right, rounded tops.
        if (mode != "line") {
            val barW = minOf(18.dp.toPx(), band * 0.25f - 1.dp.toPx())
            types.forEachIndexed { i, (_, c) ->
                listOf(c.curricular to (xAt(i) - 1.dp.toPx() - barW) to cur, c.non_academic to (xAt(i) + 1.dp.toPx()) to non)
                    .forEach { (pair, color) ->
                        val (n, x) = pair
                        if (n > 0) {
                            val h = base - yAt(n)
                            val r = minOf(4.dp.toPx(), barW / 2, h / 2)
                            drawRoundRect(color, topLeft = Offset(x, yAt(n)), size = Size(barW, h), cornerRadius = CornerRadius(r, r))
                            drawRect(color, topLeft = Offset(x, base - r), size = Size(barW, r))   // Square base.
                        }
                    }
            }
        }
        fun line(color: Color, value: (ReportCounts) -> Int) {
            val path = Path()
            types.forEachIndexed { i, (_, c) -> if (i == 0) path.moveTo(xAt(i), yAt(value(c))) else path.lineTo(xAt(i), yAt(value(c))) }
            drawPath(path, color, style = Stroke(width = 2.dp.toPx()))
            types.forEachIndexed { i, (_, c) -> drawCircle(color, 3.5.dp.toPx(), Offset(xAt(i), yAt(value(c)))) }
        }
        if (mode == "line") {
            line(cur) { it.curricular }
            line(non) { it.non_academic }
        }
        if (mode == "combo") line(totalColor) { it.curricular + it.non_academic }
    }
}

/** Curricular vs Non-Academic: the split bar and the two category rows. */
@Composable
private fun Split(vm: ReportsViewModel, r: MonthlyReport, drill: (String?, String?, String?) -> Unit) {
    val web = MaterialTheme.webColors
    val total = r.totals?.all ?: 0
    val curShare = if (total > 0) Math.round((r.totals?.curricular ?: 0) * 100f / total) else 0
    val nonShare = if (total > 0) 100 - curShare else 0
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BlockTitle("Curricular vs Non-Academic")
        if (total > 0) {
            Row(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(web.border)) {
                if (curShare > 0) Box(Modifier.weight(curShare.toFloat()).fillMaxHeight().background(curColor()).clickable { drill(null, "curricular", null) })
                if (nonShare > 0) Box(Modifier.weight(nonShare.toFloat()).fillMaxHeight().background(nonColor()).clickable { drill(null, "non_academic", null) })
            }
        }
        listOf(
            Triple("curricular", curShare, r.totals?.curricular ?: 0) to r.approval_rate?.curricular,
            Triple("non_academic", nonShare, r.totals?.non_academic ?: 0) to r.approval_rate?.non_academic,
        ).forEach { (t, rate) ->
            val (cat, share, n) = t
            val current = vm.categoryFilter == cat && vm.statusFilter == null && vm.typeFilter == null
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(if (current) MaterialTheme.colorScheme.background else Color.Transparent)
                    .clickable { drill(null, cat, null) }.padding(8.dp),
            ) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(if (cat == "curricular") curColor() else nonColor()))
                Column {
                    Text(categoryLabel(cat), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("$n requests · $share% · approval rate ${rate?.let { "$it%" } ?: "—"}", fontSize = 13.sp, color = web.muted)
                }
            }
        }
    }
}

/** Activities for the month: the note, the three dropdowns, Clear filter, and each request as a card. */
@Composable
private fun Activities(vm: ReportsViewModel, r: MonthlyReport, showCampus: Boolean, onOpenRequest: (Int) -> Unit) {
    val web = MaterialTheme.webColors
    val all = r.activities.orEmpty()
    val groups = vm.statusFilter?.takeIf { it != "all" }?.let { STATUS_GROUPS[it] }
    val shown = all.filter { a ->
        (groups == null || a.status in groups) &&
            (vm.categoryFilter == null || a.category == vm.categoryFilter) &&
            (vm.typeFilter == null || a.activity_type == vm.typeFilter)
    }
    val label = listOfNotNull(
        vm.statusFilter?.takeIf { it != "all" }?.let { s -> LIST_STATUSES.firstOrNull { it.first == s }?.second ?: r.summary?.get(s)?.label ?: s },
        vm.categoryFilter?.let(::categoryLabel),
        vm.typeFilter?.let { "Type: $it" },
    ).joinToString(" · ").ifEmpty { "All requests" }
    val month = r.month_label ?: ""
    val types = all.mapNotNull { it.activity_type }.distinct().sortedBy { it.lowercase() }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BlockTitle("Activities for $month")
        Note(
            if (vm.filterActive) "Showing $label · ${shown.size} request${if (shown.size == 1) "" else "s"}, by date."
            else "All ${shown.size} request${if (shown.size == 1) "" else "s"} this month, by date. Tap any number in the report to filter it.",
        )
        DropdownField(
            label = "Status",
            selectedText = LIST_STATUSES.firstOrNull { it.first == vm.statusFilter }?.second ?: "All statuses",
            items = listOf<String?>(null) + LIST_STATUSES.map { it.first },
            itemText = { k -> LIST_STATUSES.firstOrNull { it.first == k }?.second ?: "All statuses" },
            onSelect = { vm.statusFilter = it },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DropdownField(
                label = "Category",
                selectedText = vm.categoryFilter?.let(::categoryLabel) ?: "All categories",
                items = listOf(null, "curricular", "non_academic"),
                itemText = { it?.let(::categoryLabel) ?: "All categories" },
                onSelect = { vm.categoryFilter = it },
                modifier = Modifier.weight(1f),
            )
            DropdownField(
                label = "Activity type",
                selectedText = vm.typeFilter ?: "All types",
                items = listOf<String?>(null) + types,
                itemText = { it ?: "All types" },
                onSelect = { vm.typeFilter = it },
                modifier = Modifier.weight(1f),
            )
        }
        if (vm.filterActive) {
            Text(
                "× Clear filter", fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, web.border, RoundedCornerShape(50))
                    .clickable { vm.clearFilters() }.padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
        if (shown.isEmpty()) {
            Note(if (vm.filterActive) "No requests match this selection." else "No requests for $month.")
        }
        shown.forEach { a -> ActivityCard(a, showCampus, onClick = { onOpenRequest(a.request_id) }) }
    }
}

/** One row of the website's activities table, as a card. */
@Composable
private fun ActivityCard(a: ReportActivity, showCampus: Boolean, onClick: () -> Unit) {
    val web = MaterialTheme.webColors
    val cat = if (a.category == "curricular") curColor() else nonColor()
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).border(1.dp, web.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                listOf(RequestFormat.dateRange(a.activity_date, a.end_date), RequestFormat.timeRange(a.start_time, a.end_time))
                    .filter { it.isNotEmpty() }.joinToString(" · "),
                fontSize = 12.5.sp, color = web.muted, modifier = Modifier.weight(1f),
            )
            StatusPill(a.status)
        }
        Text(a.activity_title ?: "", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = web.activeText)
        Text(listOfNotNull(a.reference_code, a.activity_type).joinToString(" · "), fontSize = 12.5.sp, color = web.muted)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                categoryLabel(a.category), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = cat,
                modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, cat, RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 1.dp),
            )
            Text(a.organization_name?.takeIf { it.isNotBlank() } ?: "—", fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            listOfNotNull(a.venue, if (a.is_off_campus == true) "Off-campus" else null, if (showCampus) a.campus_name else null).joinToString(" · "),
            fontSize = 12.5.sp, color = web.muted,
        )
    }
}

/** .report-status colours. */
@Composable
private fun StatusPill(status: String) {
    val dark = MaterialTheme.webColors.isDark
    val (bg, fg) = when (status) {
        "approved", "rescheduled" -> Color(0x262F6F52) to if (dark) Color(0xFF6FDC9F) else Color(0xFF2F6F52)
        "submitted", "under_review", "pending" -> Color(0x29C98A1B) to if (dark) Color(0xFFF1C56A) else Color(0xFF9A6812)
        "incomplete" -> Color(0x29D66E28) to if (dark) Color(0xFFF5A06A) else Color(0xFFB4531A)
        "declined" -> Color(0x24C0392B) to if (dark) Color(0xFFF28B82) else Color(0xFFB03A2E)
        else -> Color(0x266B7A72) to MaterialTheme.colorScheme.onSurface
    }
    Text(
        STATUS_LABEL[status] ?: status.replaceFirstChar { it.uppercase() },
        fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = fg,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 9.dp, vertical = 2.dp),
    )
}

/** Requests by status: first three rows, the rest behind "Show N more statuses". Numbers filter the list. */
@Composable
private fun StatusTable(vm: ReportsViewModel, r: MonthlyReport, drill: (String?, String?, String?) -> Unit) {
    val web = MaterialTheme.webColors
    val rows = r.summary.orEmpty().entries.toList()
    val more = rows.drop(3).map { it.key }
    var open by rememberSaveable { mutableStateOf(false) }
    val expanded = open || vm.statusFilter in more
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BlockTitle("Requests by status")
        StatusRow("Status", null, null, null, header = true)
        HorizontalDivider(color = web.border)
        (if (expanded) rows else rows.take(3)).forEach { (key, row) ->
            StatusRow(
                row.label ?: key,
                row.curricular to { drill(key, "curricular", null) },
                row.non_academic to { drill(key, "non_academic", null) },
                row.all to { drill(key, null, null) },
                onLabel = if (row.all > 0) ({ drill(key, null, null) }) else null,
            )
        }
        HorizontalDivider(color = web.border)
        r.totals?.let { t ->
            StatusRow(
                "Total",
                t.curricular to { drill(null, "curricular", null) },
                t.non_academic to { drill(null, "non_academic", null) },
                (t.all ?: 0) to { drill("all", null, null) },
                header = true,
            )
        }
        if (more.isNotEmpty()) {
            Text(
                if (expanded) "Show less" else "Show ${more.size} more statuses",
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).border(1.dp, web.border, RoundedCornerShape(8.dp))
                    .clickable { open = !expanded }.padding(vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun StatusRow(
    label: String,
    cur: Pair<Int, () -> Unit>?,
    non: Pair<Int, () -> Unit>?,
    all: Pair<Int, () -> Unit>?,
    header: Boolean = false,
    onLabel: (() -> Unit)? = null,
) {
    val web = MaterialTheme.webColors
    val weight = if (header) FontWeight.Bold else FontWeight.Normal
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(
            label, fontWeight = weight, fontSize = 13.5.sp,
            textDecoration = if (onLabel != null) androidx.compose.ui.text.style.TextDecoration.Underline else null,
            modifier = Modifier.weight(1f).then(if (onLabel != null) Modifier.clickable(onClick = onLabel) else Modifier),
        )
        if (cur == null) {
            listOf("Curricular", "Non-Acad.", "Total").forEach {
                Text(it, fontWeight = FontWeight.Bold, fontSize = 12.sp, textAlign = TextAlign.End, modifier = Modifier.width(72.dp))
            }
        } else {
            listOfNotNull(cur, non, all).forEach { (n, onClick) ->
                Box(Modifier.width(72.dp), contentAlignment = Alignment.CenterEnd) {
                    if (n == 0) Text("0", color = web.muted, fontSize = 13.5.sp)
                    else Text(
                        n.toString(), fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = curColor(),
                        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}
