@file:OptIn(ExperimentalMaterial3Api::class)

package com.ucc.reserveosas.ui.review

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ucc.reserveosas.model.PendingReschedule
import com.ucc.reserveosas.model.QueueItem
import com.ucc.reserveosas.model.Schedule
import com.ucc.reserveosas.review.ReviewViewModel
import com.ucc.reserveosas.ui.components.AppIcons
import com.ucc.reserveosas.ui.components.Button
import com.ucc.reserveosas.ui.components.Card
import com.ucc.reserveosas.ui.components.CardField
import com.ucc.reserveosas.ui.components.DangerButton
import com.ucc.reserveosas.ui.components.DateField
import com.ucc.reserveosas.ui.components.DropdownField
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.OutlinedButton
import com.ucc.reserveosas.ui.components.ScreenHeader
import com.ucc.reserveosas.ui.requests.Badge
import com.ucc.reserveosas.ui.requests.PageTabs
import com.ucc.reserveosas.ui.requests.RefChip
import com.ucc.reserveosas.ui.requests.RequestFormat
import com.ucc.reserveosas.ui.requests.Tone
import com.ucc.reserveosas.ui.theme.webColors
import java.time.LocalDate

/**
 * Phase 2f: the website's "Manage Requests" (views/approvals + views/reschedule) on a phone.
 * Two page tabs: Activity Requests (with the "For review" / "Awaiting signatures" steps) and
 * Reschedule Requests. Filters, then each row as a card with the website's buttons.
 * [startTab]: "review", "signing" or "reschedules".
 */
@Composable
fun ReviewQueueScreen(vm: ReviewViewModel, startTab: String, onBack: () -> Unit, onOpenRequest: (Int) -> Unit) {
    LaunchedEffect(startTab) { vm.open(startTab) }
    val c = vm.counts
    val campuses = vm.options?.campuses.orEmpty()
    val isReschedules = vm.tab == "reschedules"

    // The website's filters (_review-filters.php). The queue comes whole, so they filter here.
    var query by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf<String?>(null) }
    var from by rememberSaveable { mutableStateOf("") }
    var to by rememberSaveable { mutableStateOf("") }
    val filtered = vm.items.filter { q ->
        (query.isBlank() || listOfNotNull(q.reference_code, q.title, q.venue).any { it.contains(query.trim(), ignoreCase = true) }) &&
            (type == null || q.type == type) &&
            (from.isBlank() || (q.activity_date ?: "") >= from) &&
            (to.isBlank() || (q.activity_date ?: "") <= to)
    }
    val reschedules = vm.reschedules.filter { r ->
        (query.isBlank() || listOfNotNull(r.reference_code, r.title, r.venue).any { it.contains(query.trim(), ignoreCase = true) }) &&
            (type == null || r.reason == type) &&
            (from.isBlank() || (r.requested?.date ?: "") >= from) &&
            (to.isBlank() || (r.requested?.date ?: "") <= to)
    }
    val filtersOn = query.isNotBlank() || type != null || from.isNotBlank() || to.isNotBlank()

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader(
            "Manage Requests", onBack,
            subtitle = if (isReschedules) "Review and decide on reschedule requests for approved activities." else "Activity requests waiting for your review.",
        )
        PageTabs(
            tabs = listOf("Activity Requests" to (c?.review ?: 0), "Reschedule Requests" to (c?.reschedules ?: 0)),
            selected = if (isReschedules) 1 else 0,
            onSelect = { i -> type = null; vm.selectTab(if (i == 1) "reschedules" else "review") },
            scrollable = true,
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        PullToRefreshBox(isRefreshing = vm.refreshing, onRefresh = { vm.reload(pull = true) }, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 32.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                vm.error?.let { e -> item { MessageBox(e, isError = true, onDismiss = vm::clearMessages) } }
                vm.message?.let { m -> item { MessageBox(m, isError = false, onDismiss = vm::clearMessages) } }

                // .approval-subtabs: step 1 (online review) and step 2 (the wet-signed form).
                if (!isReschedules) item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubTab("For review", c?.review ?: 0, vm.tab == "review") { vm.selectTab("review") }
                        SubTab("Awaiting signatures", c?.signing ?: 0, vm.tab == "signing") { vm.selectTab("signing") }
                    }
                }

                item {
                    Filters(
                        query = query, onQuery = { query = it },
                        campuses = campuses.map { it.id to (it.name ?: "") }, campus = vm.campusId, onCampus = vm::selectCampus,
                        selectLabel = if (isReschedules) "Reason" else "Activity type",
                        options = (if (isReschedules) vm.reschedules.mapNotNull { it.reason } else vm.items.mapNotNull { it.type }).distinct().sorted(),
                        selected = type, onSelected = { type = it },
                        dateLabel = if (isReschedules) "New date" else "Activity date",
                        from = from, to = to, onFrom = { from = it }, onTo = { to = it },
                        onReset = if (filtersOn) ({ query = ""; type = null; from = ""; to = "" }) else null,
                    )
                }

                if (vm.tab == "signing") item {
                    Text(
                        buildAnnotatedString {
                            append("These requests passed the online review. The requester uploads a scan of the wet-signed form; open it, then ")
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Mark as signed") }
                            append(" to approve the activity and issue its QR code, or ")
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Return scan") }
                            append(" with a reason so they upload a better one. Mark as signed stays locked until a scan is uploaded.")
                        },
                        fontSize = 13.5.sp, color = MaterialTheme.webColors.muted,
                    )
                }

                val empty = if (isReschedules) reschedules.isEmpty() else filtered.isEmpty()
                when {
                    vm.loading && (if (isReschedules) vm.reschedules.isEmpty() else vm.items.isEmpty()) -> item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    }
                    empty -> item {
                        EmptyState(
                            when {
                                filtersOn -> "No requests match your filters."
                                vm.tab == "signing" -> "No pre-approved requests are waiting for signatures."
                                isReschedules -> "No reschedule requests are waiting for a decision."
                                else -> "No requests are waiting for review."
                            }
                        )
                    }
                    isReschedules -> items(reschedules, key = { it.id }) { r -> RescheduleCard(vm, r, onOpenRequest) }
                    else -> items(filtered, key = { it.id }) { q -> QueueCard(vm, q, onOpenRequest) }
                }
            }
        }
    }
}

/** .approval-subtab: a pill with its count; the picked one filled green. */
@Composable
private fun SubTab(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val web = MaterialTheme.webColors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) web.activeGreen else web.card)
            .border(1.dp, if (selected) web.activeGreen else web.border, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(label, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = if (selected) androidx.compose.ui.graphics.Color.White else web.muted)
        Text(
            count.toString(), fontSize = 12.sp, fontWeight = FontWeight.Bold,
            color = if (selected) web.activeGreen else web.muted,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(if (selected) androidx.compose.ui.graphics.Color.White else web.border).padding(horizontal = 7.dp),
        )
    }
}

/** .act-filters as on the website's review pages: search, campus (Super Admin), a list, a date range. */
@Composable
private fun Filters(
    query: String, onQuery: (String) -> Unit,
    campuses: List<Pair<Int, String>>, campus: Int?, onCampus: (Int?) -> Unit,
    selectLabel: String, options: List<String>, selected: String?, onSelected: (String?) -> Unit,
    dateLabel: String, from: String, to: String, onFrom: (String) -> Unit, onTo: (String) -> Unit,
    onReset: (() -> Unit)?,
) {
    val earliest = remember { LocalDate.of(2020, 1, 1) }
    val latest = remember { LocalDate.now().plusYears(3) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = query, onValueChange = onQuery,
            placeholder = { Text("Search reference, title, or venue") },
            leadingIcon = { Icon(AppIcons.Search, null, tint = MaterialTheme.webColors.muted, modifier = Modifier.size(20.dp)) },
            singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier.fillMaxWidth(),
        )
        if (campuses.isNotEmpty()) {
            DropdownField(
                label = "Campus",
                selectedText = campuses.firstOrNull { it.first == campus }?.second ?: "All campuses",
                items = listOf<Int?>(null) + campuses.map { it.first },
                itemText = { id -> campuses.firstOrNull { it.first == id }?.second ?: "All campuses" },
                onSelect = onCampus,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        DropdownField(
            label = selectLabel,
            selectedText = selected ?: "All",
            items = listOf<String?>(null) + options,
            itemText = { it ?: "All" },
            onSelect = onSelected,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DateField("$dateLabel from", from, onFrom, earliest, latest, Modifier.weight(1f), clearable = true)
            DateField("to", to, onTo, earliest, latest, Modifier.weight(1f), clearable = true)
        }
        if (onReset != null) TextButton(onClick = onReset, modifier = Modifier.align(Alignment.End)) { Text("Reset") }
    }
}

private fun schedule(date: String?, endDate: String?, start: String?, end: String?): String =
    listOf(RequestFormat.dateRange(date, endDate), RequestFormat.timeRange(start, end)).filter { it.isNotEmpty() }.joinToString(", ")

private fun schedule(s: Schedule?): String = schedule(s?.date, s?.end_date, s?.start_time, s?.end_time)

/**
 * One row of the website's review table, as a card (mobile.css): the activity, Ref. Code, Venue,
 * Date & Time, then For review: Participants, Submitted, Documents; Awaiting signatures:
 * Pre-approved, Upload due, Signed form. Then the row's buttons and "Details".
 */
@Composable
private fun QueueCard(vm: ReviewViewModel, q: QueueItem, onOpen: (Int) -> Unit) {
    val web = MaterialTheme.webColors
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    val busy = vm.actingId != null
    val signing = vm.tab == "signing"
    val docs = q.documents
    val docsOk = docs != null && (docs.required ?: 0) > 0 && (docs.verified ?: 0) >= (docs.required ?: 0)
    val scan = q.signed_form
    val scanReady = scan != null && !scan.returned

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            Text(
                q.title ?: "", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = web.activeText,
                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp).clickable { onOpen(q.id) },
            )
            listOfNotNull(q.organization, q.submitted_by_name?.let { "by $it" }).joinToString(" · ").takeIf { it.isNotBlank() }?.let {
                Text(it, fontSize = 12.5.sp, color = web.muted, modifier = Modifier.padding(bottom = 4.dp))
            }
            HorizontalDivider(color = web.border)
            CardField("Ref. Code") { RefChip(q.reference_code) }
            CardField("Venue") { Text(listOfNotNull(q.venue, q.campus_name).joinToString(" · ")) }
            CardField("Date & Time") { Text(schedule(q.activity_date, q.end_date, q.start_time, q.end_time)) }
            if (signing) {
                CardField("Pre-approved") { Text(q.pre_approved_by?.let { "by $it" } ?: "—") }
                CardField("Upload due") {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(RequestFormat.date(q.signature_due_date))
                        if (q.overdue == true) Badge("Overdue", Tone.Danger)
                    }
                }
                CardField("Signed form", showDivider = false) {
                    when {
                        scan == null -> Badge("Not uploaded", Tone.Pending)
                        scan.returned -> Badge("Returned", Tone.Danger)
                        else -> Badge("Uploaded", Tone.Success)
                    }
                }
            } else {
                CardField("Submitted") { Text(RequestFormat.timestamp(q.submission_date)) }
                CardField("Documents", showDivider = false) {
                    Badge("${docs?.verified ?: 0}/${docs?.required ?: 0} verified", if (docsOk) Tone.Success else Tone.Pending)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 8.dp, bottom = 10.dp),
            ) {
                if (vm.actingId == q.id) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                } else if (signing) {
                    Button(onClick = { dialog = "sign" }, enabled = !busy && scanReady) { Text("Mark as signed") }
                    OutlinedButton(onClick = { dialog = "return" }, enabled = !busy && scanReady && vm.options != null) { Text("Return scan") }
                } else {
                    // Documents not ready: the button explains what's missing instead of doing nothing (as on the website).
                    Button(onClick = { dialog = if (docsOk) "approve" else "docs" }, enabled = !busy) { Text("Pre-approve") }
                    DangerButton(onClick = { dialog = "reject" }, enabled = !busy && vm.options != null) { Text("Reject") }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                Text("Details", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = web.activeText, modifier = Modifier.clickable { onOpen(q.id) })
                if (signing) {
                    Text(
                        "Revoke", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = web.danger,
                        modifier = Modifier.clickable(enabled = !busy && vm.options != null) { dialog = "revoke" },
                    )
                }
            }
        }
    }

    val options = vm.options
    val close = { dialog = null }
    when (dialog) {
        "approve" -> AlertDialog(
            onDismissRequest = close,
            title = { Text("Pre-approve this request?") },
            text = { Text("The requester will be asked to have the printed form wet-signed and upload its scan. The venue is held, but no QR code is issued until OSAS accepts the signed form.") },
            confirmButton = { TextButton(onClick = { close(); vm.preApprove(q.id) }) { Text("Pre-approve") } },
            dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
        )
        "docs" -> AlertDialog(
            onDismissRequest = close,
            title = { Text("Documents not ready") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Activity: ${q.title ?: ""}", fontWeight = FontWeight.SemiBold)
                    Text("${docs?.verified ?: 0} of ${docs?.required ?: 0} required attachments are checked as valid.")
                    docs?.missing?.takeIf { it.isNotEmpty() }?.let {
                        Text("Not attached yet", fontWeight = FontWeight.Bold)
                        Text(it.joinToString("\n") { m -> "• $m" })
                    }
                    docs?.unverified?.takeIf { it.isNotEmpty() }?.let {
                        Text("Attached, not yet checked as valid", fontWeight = FontWeight.Bold)
                        Text(it.joinToString("\n") { m -> "• $m" })
                    }
                    Text("Open the request, check each PDF, then pre-approve it from there.", fontSize = 13.sp, color = web.muted)
                }
            },
            confirmButton = { TextButton(onClick = { close(); onOpen(q.id) }) { Text("View Details") } },
            dismissButton = { TextButton(onClick = close) { Text("Close") } },
        )
        "reject" -> if (options != null) ReasonDialog(
            "Reject request", "Activity: ${q.title ?: ""}. The requester can fix it and resubmit it with the same reference code.",
            options.decline_reasons.orEmpty(), vm.otherReason, vm.detailsMax, "Reject",
            onConfirm = { reason, details -> close(); vm.reject(q.id, reason, details) }, onDismiss = close,
        )
        "sign" -> AlertDialog(
            onDismissRequest = close,
            title = { Text("Mark as signed?") },
            text = { Text("Confirm that the uploaded scan is the complete request form with every wet signature. The activity becomes approved and its QR code is issued.") },
            confirmButton = { TextButton(onClick = { close(); vm.markSigned(q.id) }) { Text("Mark as signed") } },
            dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
        )
        "return" -> if (options != null) ReasonDialog(
            "Return the signed-form scan",
            "Activity: ${q.title ?: ""}. The request stays pre-approved; the requester gets ${options.scan_return_grace_days ?: 2} more days if the upload is due sooner.",
            options.scan_return_reasons.orEmpty(), vm.otherReason, vm.detailsMax, "Return scan",
            onConfirm = { reason, details -> close(); vm.returnScan(q.id, reason, details) }, onDismiss = close,
        )
        "revoke" -> if (options != null) ReasonDialog(
            "Revoke pre-approval", "Activity: ${q.title ?: ""}. The request is declined and the venue is freed.",
            options.decline_reasons.orEmpty(), vm.otherReason, vm.detailsMax, "Revoke",
            onConfirm = { reason, details -> close(); vm.revoke(q.id, reason, details) }, onDismiss = close,
        )
    }
}

/** A row of the website's Reschedule Requests table: Activity, Current Schedule, Requested New Schedule, Reason. */
@Composable
private fun RescheduleCard(vm: ReviewViewModel, r: PendingReschedule, onOpenRequest: (Int) -> Unit) {
    val web = MaterialTheme.webColors
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    val busy = vm.decidingId != null
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            Text(
                r.title ?: "", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = web.activeText,
                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp).clickable { onOpenRequest(r.request_id) },
            )
            HorizontalDivider(color = web.border)
            CardField("Ref. Code") { RefChip(r.reference_code) }
            CardField("Current Schedule") { Text(schedule(r.current)) }
            CardField("Requested New Schedule") { Text(schedule(r.requested), fontWeight = FontWeight.SemiBold) }
            CardField("Reason", showDivider = false) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(r.reason ?: "")
                    r.reason_details?.takeIf { it.isNotBlank() }?.let { Text(it, fontSize = 12.5.sp, color = web.muted) }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 8.dp, bottom = 10.dp),
            ) {
                if (vm.decidingId == r.id) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                } else {
                    Button(onClick = { dialog = "approve" }, enabled = !busy) { Text("Approve") }
                    DangerButton(onClick = { dialog = "reject" }, enabled = !busy && vm.options != null) { Text("Reject") }
                }
            }
            Text(
                "Details", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = web.activeText,
                modifier = Modifier.padding(bottom = 10.dp).clickable { onOpenRequest(r.request_id) },
            )
        }
    }
    when (dialog) {
        "approve" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Approve this reschedule?") },
            text = { Text("${r.reference_code ?: "The activity"} will move to ${schedule(r.requested)}. It goes back to pre-approved: the requester must upload a new signed form.") },
            confirmButton = { TextButton(onClick = { dialog = null; vm.decideReschedule(r.id, approve = true) }) { Text("Approve") } },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
        )
        "reject" -> ReasonDialog(
            title = "Reject this reschedule?",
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

/** .empty-state */
@Composable
private fun EmptyState(text: String) {
    Card(Modifier.fillMaxWidth()) {
        Text(
            text, fontSize = 14.sp, color = MaterialTheme.webColors.muted, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 28.dp),
        )
    }
}
