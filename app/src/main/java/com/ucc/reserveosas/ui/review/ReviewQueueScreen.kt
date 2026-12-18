@file:OptIn(ExperimentalMaterial3Api::class)

package com.ucc.reserveosas.ui.review

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import com.ucc.reserveosas.ui.components.Button
import com.ucc.reserveosas.ui.components.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import com.ucc.reserveosas.ui.components.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ucc.reserveosas.model.PendingReschedule
import com.ucc.reserveosas.model.QueueItem
import com.ucc.reserveosas.model.Schedule
import com.ucc.reserveosas.review.ReviewViewModel
import com.ucc.reserveosas.ui.components.DropdownField
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.ScreenHeader
import com.ucc.reserveosas.ui.requests.Badge
import com.ucc.reserveosas.ui.requests.RequestFormat
import com.ucc.reserveosas.ui.requests.Tone

/** Screen 7: Manage Requests for OSAS. [startTab] is "review", "signing" or "reschedules". */
@Composable
fun ReviewQueueScreen(vm: ReviewViewModel, startTab: String, onBack: () -> Unit, onOpenRequest: (Int) -> Unit) {
    LaunchedEffect(startTab) { vm.open(startTab) }
    val c = vm.counts
    val campuses = vm.options?.campuses.orEmpty()

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader("Manage requests", onBack)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        ) {
            item { Tab(vm, "review", "To review", c?.review) }
            item { Tab(vm, "signing", "For signing", c?.signing) }
            item { Tab(vm, "reschedules", "Reschedules", c?.reschedules) }
        }
        if (campuses.isNotEmpty()) {   // Super Admin only.
            DropdownField(
                label = "Campus",
                selectedText = campuses.firstOrNull { it.id == vm.campusId }?.name ?: "All campuses",
                items = listOf<Int?>(null) + campuses.map { it.id },
                itemText = { id -> campuses.firstOrNull { it.id == id }?.name ?: "All campuses" },
                onSelect = vm::selectCampus,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        vm.error?.let { MessageBox(it, isError = true, onDismiss = vm::clearMessages, modifier = Modifier.padding(horizontal = 16.dp)) }
        vm.message?.let { MessageBox(it, isError = false, onDismiss = vm::clearMessages, modifier = Modifier.padding(horizontal = 16.dp)) }

        PullToRefreshBox(isRefreshing = vm.refreshing, onRefresh = { vm.reload(pull = true) }, modifier = Modifier.fillMaxSize()) {
            val empty = if (vm.tab == "reschedules") vm.reschedules.isEmpty() else vm.items.isEmpty()
            when {
                vm.loading && empty -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                empty -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp)) {
                    Text(
                        when (vm.tab) {
                            "signing" -> "No pre-approved requests are waiting for their signed form."
                            "reschedules" -> "No reschedule requests are waiting."
                            else -> "Nothing to review. New requests will appear here."
                        },
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                vm.tab == "reschedules" -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(vm.reschedules, key = { it.id }) { r -> RescheduleCard(vm, r, onOpenRequest) }
                }
                else -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item {
                        Text(
                            if (vm.tab == "signing") "Soonest deadline first" else "Oldest first",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(vm.items, key = { it.id }) { q -> QueueCard(q, vm.tab) { onOpenRequest(q.id) } }
                }
            }
        }
    }
}

@Composable
private fun Tab(vm: ReviewViewModel, key: String, label: String, count: Int?) {
    FilterChip(
        selected = vm.tab == key,
        onClick = { vm.selectTab(key) },
        label = { Text(label + (count?.let { " ($it)" } ?: "")) },
    )
}

private fun schedule(date: String?, endDate: String?, start: String?, end: String?): String =
    listOf(RequestFormat.dateRange(date, endDate), RequestFormat.timeRange(start, end)).filter { it.isNotEmpty() }.joinToString(" · ")

private fun schedule(s: Schedule?): String = schedule(s?.date, s?.end_date, s?.start_time, s?.end_time)

@Composable
private fun QueueCard(q: QueueItem, tab: String, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(q.reference_code ?: "", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f))
                q.campus_name?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Text(q.title ?: "", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(schedule(q.activity_date, q.end_date, q.start_time, q.end_time), style = MaterialTheme.typography.bodyMedium)
            Small(listOfNotNull(q.venue, q.organization, q.submitted_by_name?.let { "by $it" }).joinToString(" · "))
            if (tab == "signing") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    q.signature_due_date?.let { Badge("Due ${RequestFormat.date(it)}", if (q.overdue == true) Tone.Danger else Tone.Pending) }
                    if (q.overdue == true) Badge("Overdue", Tone.Danger)
                    val s = q.signed_form
                    when {
                        s == null -> Badge("No scan yet", Tone.Info)
                        s.returned -> Badge("Scan returned", Tone.Danger)
                        else -> Badge("Scan uploaded ${RequestFormat.date(s.uploaded_at)}", Tone.Success)
                    }
                }
            } else {
                q.documents?.let { d ->
                    val all = d.required ?: 0
                    val ok = d.verified ?: 0
                    Badge("Documents verified: $ok of $all", if (all > 0 && ok >= all) Tone.Success else Tone.Pending)
                    if (!d.missing.isNullOrEmpty()) Small("Missing: ${d.missing.joinToString(", ")}")
                }
                Small("Submitted ${RequestFormat.timestamp(q.submission_date)}")
            }
        }
    }
}

@Composable
private fun RescheduleCard(vm: ReviewViewModel, r: PendingReschedule, onOpenRequest: (Int) -> Unit) {
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    val busy = vm.decidingId != null
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(r.reference_code ?: "", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(r.title ?: "", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Small(r.venue ?: "")
            Small("Now: ${schedule(r.current)}")
            Text("Requested: ${schedule(r.requested)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Small(listOfNotNull(r.reason, r.reason_details?.takeIf { it.isNotBlank() }).joinToString(": "))
            Small("Asked ${RequestFormat.timestamp(r.submission_date)}")
            if (vm.decidingId == r.id) {
                CircularProgressIndicator(Modifier.padding(top = 8.dp).size(24.dp), strokeWidth = 2.dp)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    Button(onClick = { dialog = "approve" }, enabled = !busy) { Text("Approve") }
                    OutlinedButton(onClick = { dialog = "reject" }, enabled = !busy && vm.options != null) { Text("Reject") }
                    TextButton(onClick = { onOpenRequest(r.request_id) }) { Text("View") }
                }
            }
        }
    }
    when (dialog) {
        "approve" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Approve the new schedule?") },
            text = { Text("The activity moves to the new schedule and goes back to pre-approved: the requester must upload a new signed form.") },
            confirmButton = { TextButton(onClick = { dialog = null; vm.decideReschedule(r.id, approve = true) }) { Text("Approve") } },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
        )
        "reject" -> ReasonDialog(
            title = "Reject the reschedule?",
            text = "The activity keeps its current schedule.",
            reasons = vm.options?.reschedule_reject_reasons.orEmpty(),
            otherReason = vm.otherReason,
            detailsMax = vm.detailsMax,
            confirmLabel = "Reject",
            onConfirm = { reason, details -> dialog = null; vm.decideReschedule(r.id, approve = false, reason, details) },
            onDismiss = { dialog = null },
        )
    }
}

@Composable
private fun Small(text: String) {
    if (text.isBlank()) return
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
