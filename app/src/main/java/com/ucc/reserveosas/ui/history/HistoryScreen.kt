package com.ucc.reserveosas.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ucc.reserveosas.history.HistoryViewModel
import com.ucc.reserveosas.model.HistoryCounts
import com.ucc.reserveosas.model.HistoryItem
import com.ucc.reserveosas.ui.admin.AdminCard
import com.ucc.reserveosas.ui.admin.AdminLink
import com.ucc.reserveosas.ui.admin.AdminMeta
import com.ucc.reserveosas.ui.admin.AdminSearch
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.ScreenHeader
import com.ucc.reserveosas.ui.requests.RequestFormat
import com.ucc.reserveosas.ui.theme.webColors

/**
 * The website's History page (views/history) on a phone: the status tabs with counts (OSAS), the
 * search, "Showing a–b of n" with Previous / Page n of m / Next, and each table row as a card.
 * [isOsas] picks the subtitle and the extra columns before the first answer arrives.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(vm: HistoryViewModel, isOsas: Boolean, onBack: () -> Unit, onOpenRequest: (Int) -> Unit) {
    LaunchedEffect(Unit) { vm.open() }
    val d = vm.data
    val staff = d?.side?.let { it == "osas" } ?: isOsas

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader(
            "History", onBack,
            subtitle = if (staff) "Activity requests that have been approved, rejected, or rescheduled."
            else "Your activity requests that have been approved.",
        )
        PullToRefreshBox(isRefreshing = vm.loading && d != null, onRefresh = vm::refresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                // .history-toolbar: the tabs (staff only) and the search box.
                if (staff) item { StatusTabs(vm.status, d?.counts, enabled = !vm.loading, onPick = vm::pickStatus) }
                item {
                    AdminSearch(
                        vm.query, vm::searchFor,
                        if (staff) "Search title, reference, organization, submitter…" else "Search title, reference, organization…",
                        Modifier.fillMaxWidth(),
                    )
                }
                vm.error?.let { e -> item { MessageBox(e, isError = true, onDismiss = vm::clearError) } }

                val rows = d?.items.orEmpty()
                when {
                    d == null && vm.loading -> item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    }
                    d == null -> Unit
                    rows.isEmpty() -> item {
                        when {
                            vm.query.isNotBlank() -> Empty("No results for \u201c${vm.query.trim()}\u201d", "Try a different word, or clear the search.") { vm.searchFor("") }
                            staff -> Empty("Nothing here yet", "Requests will show up here once they're approved, rejected, or rescheduled.")
                            else -> Empty("No approved activities yet", "Once OSAS approves one of your requests, it will appear here.")
                        }
                    }
                    else -> d?.let { p ->
                        item { Pager(p.page, p.total_pages, p.total, p.per_page, rows.size, enabled = !vm.loading, onPage = vm::goToPage) }
                        items(rows, key = { it.id }) { r -> HistoryCard(r, staff, p.show_campus == true) { onOpenRequest(r.id) } }
                        if (p.total_pages > 1) item { Pager(p.page, p.total_pages, p.total, p.per_page, rows.size, enabled = !vm.loading, onPage = vm::goToPage) }
                    }
                }
            }
        }
    }
}

/** .history-tabs: All / Approved / Rejected / Rescheduled pills with their counts. */
@Composable
private fun StatusTabs(selected: String, counts: HistoryCounts?, enabled: Boolean, onPick: (String) -> Unit) {
    val web = MaterialTheme.webColors
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        listOf(
            "all" to ("All" to counts?.all), "approved" to ("Approved" to counts?.approved),
            "rejected" to ("Rejected" to counts?.rejected), "rescheduled" to ("Rescheduled" to counts?.rescheduled),
        ).forEach { (key, pair) ->
            val (label, n) = pair
            val on = key == selected
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) web.activeGreen else web.card)
                    .border(1.dp, if (on) web.activeGreen else web.border, RoundedCornerShape(50))
                    .clickable(enabled = enabled && !on) { onPick(key) }.padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(label, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else MaterialTheme.colorScheme.onSurface)
                Text(
                    (n ?: 0).toString(), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    color = if (on) Color.White else web.muted,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) Color(0x38FFFFFF) else web.border).padding(horizontal = 7.dp),
                )
            }
        }
    }
}

/** .history-footer: "Showing a–b of n" and Previous / Page n of m / Next. */
@Composable
private fun Pager(page: Int, pages: Int, total: Int, perPage: Int, shown: Int, enabled: Boolean, onPage: (Int) -> Unit) {
    val web = MaterialTheme.webColors
    val first = (page - 1) * perPage + 1
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Showing $first–${first + shown - 1} of $total", fontSize = 13.sp, color = web.muted)
        if (pages > 1) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PageBtn("Previous", enabled && page > 1) { onPage(page - 1) }
                Text("Page $page of $pages", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                PageBtn("Next", enabled && page < pages) { onPage(page + 1) }
            }
        }
    }
}

@Composable
private fun PageBtn(text: String, enabled: Boolean, onClick: () -> Unit) {
    val web = MaterialTheme.webColors
    Text(
        text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.alpha(if (enabled) 1f else 0.45f).clip(RoundedCornerShape(8.dp)).background(web.card)
            .border(1.dp, web.border, RoundedCornerShape(8.dp)).clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    )
}

/** .history-badge colours (approved green, rejected red, rescheduled amber; lighter in dark mode). */
@Composable
private fun StatusBadge(status: String, label: String) {
    val dark = MaterialTheme.webColors.isDark
    val (bg, fg) = when (status) {
        "approved" -> if (dark) Color(0xFF1D3A2C) to Color(0xFFA9E2BF) else Color(0xFFE3F3E7) to Color(0xFF1A6B3C)
        "declined" -> if (dark) Color(0xFF3A1F1F) to Color(0xFFF3A9A0) else Color(0xFFFDECEC) to Color(0xFF9B1C1C)
        else -> if (dark) Color(0xFF3A3120) to Color(0xFFF1D08A) else Color(0xFFFFF4DB) to Color(0xFF8A5A00)
    }
    Text(
        label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = fg,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 10.dp, vertical = 2.dp),
    )
}

/**
 * One row of the website's History table as a card: Activity (title, reference · type),
 * Organization, Submitted by (staff), Campus (Super Admin), Activity date (a reschedule shows the
 * new date and time with the original struck through), Venue, Status (staff), and Decision /
 * Approved on (with who and the remarks, for staff), then the Details link.
 */
@Composable
private fun HistoryCard(r: HistoryItem, staff: Boolean, showCampus: Boolean, onOpen: () -> Unit) {
    val web = MaterialTheme.webColors
    AdminCard(actions = { AdminLink("Details ›", onOpen) }) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(r.title.orEmpty(), fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = web.activeText, modifier = Modifier.clickable(onClick = onOpen))
                Text(listOfNotNull(r.reference_code, r.type?.takeIf { it.isNotBlank() }).joinToString(" · "), fontSize = 12.5.sp, color = web.muted)
            }
            if (staff) StatusBadge(r.status, r.status_label ?: r.status)
        }
        AdminMeta("Organization", r.organization ?: "—")
        if (staff) AdminMeta("Submitted by", r.submitted_by ?: "—")
        if (showCampus) AdminMeta("Campus", r.campus ?: "—")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Activity date", fontSize = 12.5.sp, color = web.muted, modifier = Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                val moved = r.new_date != null
                Text(RequestFormat.date(if (moved) r.new_date else r.activity_date).ifEmpty { "—" }, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                val time = if (moved) RequestFormat.timeRange(r.new_start_time, r.new_end_time) else RequestFormat.timeRange(r.start_time, r.end_time)
                if (time.isNotEmpty()) Text(time, fontSize = 12.sp, color = web.muted)
                if (moved) Text(RequestFormat.date(r.activity_date), fontSize = 12.sp, color = web.muted, textDecoration = TextDecoration.LineThrough)
            }
        }
        AdminMeta("Venue", r.venue ?: "—")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (staff) "Decision" else "Approved on", fontSize = 12.5.sp, color = web.muted, modifier = Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(RequestFormat.date(r.decided_at).ifEmpty { "—" }, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                if (staff) r.decided_by?.let { Text("by $it", fontSize = 12.sp, color = web.muted) }
            }
        }
        if (staff) r.remark?.takeIf { it.isNotBlank() }?.let {
            Text(it, fontSize = 12.5.sp, color = web.muted, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.background).padding(8.dp))
        }
    }
}

/** .history-empty: a bold line and a note; [onClear] adds "clear the search". */
@Composable
private fun Empty(title: String, text: String, onClear: (() -> Unit)? = null) {
    val web = MaterialTheme.webColors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(web.card)
            .border(1.dp, web.border, RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 28.dp),
    ) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(text, fontSize = 13.sp, color = web.muted, textAlign = TextAlign.Center)
        if (onClear != null) AdminLink("Clear the search", onClear)
    }
}
