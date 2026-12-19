@file:OptIn(ExperimentalMaterial3Api::class)

package com.ucc.reserveosas.ui.requests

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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ucc.reserveosas.model.CampusOption
import com.ucc.reserveosas.model.OpenRow
import com.ucc.reserveosas.newrequest.NewRequestViewModel
import com.ucc.reserveosas.requests.RequestsViewModel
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
import com.ucc.reserveosas.ui.theme.webColors
import java.time.LocalDate

private val REQUESTER_ROLES = setOf("student_rep", "organizer", "institutional")

/**
 * Phase 2c: the website's request lists on a phone.
 * Requesters: "My Requests" with the "Open requests" and "All requests" tabs (views/requests/index.php).
 * Advisers and OSAS: the searchable Activities list (views/activities/_list.php).
 */
@Composable
fun RequestListScreen(
    vm: RequestsViewModel,
    newRequest: NewRequestViewModel,
    role: String,
    /** Super Admin: the campus filter (empty for everyone else). */
    campuses: List<CampusOption>,
    onBack: () -> Unit,
    onOpen: (Int) -> Unit,
    onOpenDraft: (Int) -> Unit,
    onNewRequest: () -> Unit,
    onReschedule: () -> Unit,
) {
    val isRequester = role in REQUESTER_ROLES
    var tab by rememberSaveable { mutableStateOf(0) }   // 0 = Open requests, 1 = All requests
    LaunchedEffect(isRequester, tab) {
        if (isRequester && tab == 0) {
            vm.loadOpen()
            newRequest.openDrafts()
        } else {
            vm.openList()
        }
    }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader(
            title = when {
                isRequester -> "My Requests"
                role == "faculty_adviser" -> "Activities"
                else -> "All Activities"
            },
            subtitle = if (isRequester) "Your activity requests: open ones you can manage, and your full request history." else null,
            onBack = onBack,
        )
        if (isRequester) {
            PageTabs(
                tabs = listOf("Open requests" to vm.open?.open_count, "All requests" to null),
                selected = tab,
                onSelect = { tab = it },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        if (isRequester && tab == 0) {
            OpenRequestsTab(vm, newRequest, onOpen, onOpenDraft, onReschedule)
        } else {
            AllRequestsTab(vm, isRequester, role, campuses, onOpen, onNewRequest)
        }
    }
}

// ---------------------------------------------------------------- Open requests

@Composable
private fun OpenRequestsTab(
    vm: RequestsViewModel,
    newRequest: NewRequestViewModel,
    onOpen: (Int) -> Unit,
    onOpenDraft: (Int) -> Unit,
    onReschedule: () -> Unit,
) {
    var confirm by remember { mutableStateOf<ConfirmAction?>(null) }
    val o = vm.open
    PullToRefreshBox(
        isRefreshing = vm.openLoading && o != null,
        onRefresh = { vm.loadOpen(); newRequest.openDrafts() },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            vm.listMessage?.let { m -> item { MessageBox(m, isError = false, onDismiss = vm::clearListMessages) } }
            vm.listActionError?.let { m -> item { MessageBox(m, isError = true, onDismiss = vm::clearListMessages) } }
            if (o == null) {
                item {
                    when {
                        vm.openError != null -> CenteredMessage(vm.openError!!, "Try again", vm::loadOpen)
                        else -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    }
                }
                return@LazyColumn
            }

            // Drafts ("Save as draft" on the New Request form).
            if (newRequest.drafts.isNotEmpty()) {
                item { SectionPill("Drafts", pending = true) }
                items(newRequest.drafts, key = { "draft-${it.id}" }) { d ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                            Text(
                                d.title?.takeIf { it.isNotBlank() } ?: "(untitled draft)",
                                fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                color = MaterialTheme.webColors.activeText,
                                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp).clickable { onOpenDraft(d.id) },
                            )
                            HorizontalDivider(color = MaterialTheme.webColors.border)
                            CardField("Last saved") { Text(RequestFormat.timestamp(d.updated_at)) }
                            val n = d.documents.orEmpty().size
                            CardField("Attachments", showDivider = false) { Text("$n PDF${if (n == 1) "" else "s"}") }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)) {
                                OutlinedButton(onClick = { onOpenDraft(d.id) }) { Text("Continue") }
                                DangerButton(onClick = { confirm = ConfirmAction.DeleteDraft(d.id, d.title ?: "") }, enabled = newRequest.deletingDraftId == null) {
                                    Text(if (newRequest.deletingDraftId == d.id) "Deleting…" else "Delete")
                                }
                            }
                        }
                    }
                }
            }

            item { SectionPill("Pending Requests", pending = true, modifier = Modifier.padding(top = 8.dp)) }
            val pending = o.pending.orEmpty()
            if (pending.isEmpty()) item { EmptyRow("You have no pending requests.") }
            items(pending, key = { "p-${it.row_type}-${it.reschedule_id ?: it.id}" }) { r ->
                OpenRowCard(r, vm.listBusy, onOpen) {
                    confirm = if (r.row_type == "reschedule") ConfirmAction.Withdraw(r.id, r.reschedule_id ?: 0)
                    else ConfirmAction.Cancel(r.id, activity = false, closesReschedule = false)
                }
            }

            item { SectionPill("Active Requests", pending = false, modifier = Modifier.padding(top = 16.dp)) }
            val active = o.active.orEmpty()
            if (active.isEmpty()) item { EmptyRow("You have no active (pre-approved or approved) requests.") }
            items(active, key = { "a-${it.id}" }) { r ->
                OpenRowCard(r, vm.listBusy, onOpen) {
                    confirm = ConfirmAction.Cancel(r.id, activity = true, closesReschedule = r.has_pending_reschedule == true)
                }
            }

            item {
                Text(
                    "Request a Reschedule",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 24.dp, bottom = 0.dp),
                )
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if ((o.reschedulable ?: 0) == 0) {
                            Text(
                                "You don't have any activities eligible for rescheduling right now. Only approved activities " +
                                    "(signed form accepted by OSAS) can be rescheduled, once each.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.webColors.muted,
                            )
                        } else {
                            Text(
                                "${o.reschedulable} approved ${if (o.reschedulable == 1) "activity" else "activities"} can be moved to a new date.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Button(onClick = onReschedule, modifier = Modifier.fillMaxWidth()) { Text("Pick a new date") }
                        }
                    }
                }
            }
        }
    }

    confirm?.let { c ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(c.title) },
            text = { Text(c.text) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    when (c) {
                        is ConfirmAction.Cancel -> vm.cancelFromList(c.requestId)
                        is ConfirmAction.Withdraw -> vm.withdrawFromList(c.requestId, c.rescheduleId)
                        is ConfirmAction.DeleteDraft -> newRequest.deleteDraft(c.draftId)
                    }
                }) { Text(c.ok, color = MaterialTheme.webColors.danger) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Keep it") } },
        )
    }
}

/** The website's confirmation texts for the My Requests buttons. */
private sealed class ConfirmAction(val title: String, val text: String, val ok: String) {
    class Cancel(val requestId: Int, activity: Boolean, closesReschedule: Boolean) : ConfirmAction(
        if (activity) "Cancel this activity?" else "Cancel this request?",
        "This cannot be undone." + if (closesReschedule) " Its pending reschedule request is closed too." else "",
        if (activity) "Cancel activity" else "Cancel request",
    )
    class Withdraw(val requestId: Int, val rescheduleId: Int) : ConfirmAction(
        "Withdraw this reschedule request?",
        "Only the reschedule request is withdrawn. The activity stays approved on its current date and time.",
        "Withdraw",
    )
    class DeleteDraft(val draftId: Int, title: String) : ConfirmAction(
        "Delete draft?",
        "Delete the draft \"$title\" and its attached files? This can't be undone.",
        "Delete",
    )
}

/** A row of the Pending / Active tables, as a card (mobile.css turns the tables into cards). */
@Composable
private fun OpenRowCard(r: OpenRow, busy: String?, onOpen: (Int) -> Unit, onCancel: () -> Unit) {
    val web = MaterialTheme.webColors
    val isReschedule = r.row_type == "reschedule"
    val myBusy = busy == (if (isReschedule) "withdraw:${r.reschedule_id}" else "cancel:${r.id}")
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            Text(
                r.title ?: "",
                fontSize = 15.sp, fontWeight = FontWeight.Bold,
                color = web.activeText,
                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp).clickable { onOpen(r.id) },
            )
            HorizontalDivider(color = web.border)
            CardField("Reference") { RefChip(r.reference_code) }
            CardField("Date") { Text(RequestFormat.date(r.activity_date)) }
            if (isReschedule) CardField("New date") { Text(RequestFormat.date(r.new_date)) }
            CardField("Status", showDivider = r.status == "pre_approved") {
                if (isReschedule) Badge("Reschedule pending", Tone.Pending) else StatusBadge(r.status, r.status_label)
            }
            if (r.status == "pre_approved") {
                Text(
                    "Upload the signed form" + (r.signature_due_date?.let { " by ${RequestFormat.shortDate(it)}" } ?: "") + ".",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    "Download form · Upload scan",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = web.activeText,
                    modifier = Modifier.padding(vertical = 4.dp).clickable { onOpen(r.id) },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)) {
                DangerButton(onClick = onCancel, enabled = busy == null) {
                    Text(
                        when {
                            myBusy && isReschedule -> "Withdrawing…"
                            myBusy -> "Cancelling…"
                            isReschedule -> "Withdraw"
                            else -> "Cancel"
                        }
                    )
                }
                OutlinedButton(onClick = { onOpen(r.id) }) { Text("Details") }
            }
        }
    }
}

/** .my-requests-empty */
@Composable
private fun EmptyRow(text: String) {
    Card(Modifier.fillMaxWidth()) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.webColors.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
        )
    }
}

// ---------------------------------------------------------------- All requests / Activities

@Composable
private fun AllRequestsTab(
    vm: RequestsViewModel,
    isRequester: Boolean,
    role: String,
    campuses: List<CampusOption>,
    onOpen: (Int) -> Unit,
    onNewRequest: () -> Unit,
) {
    val isOsas = role == "osas_staff" || role == "osas_admin"
    PullToRefreshBox(
        isRefreshing = vm.refreshing,
        onRefresh = { vm.reload(pull = true) },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item { StatTiles(vm.stats, vm.group, vm.hasFilters, vm::filterByGroup) }
            item { Filters(vm, campuses) }
            listBody(vm, isRequester, role, isOsas, onOpen, onNewRequest)
        }
    }
}

/** .act-filters: search, campus (Super Admin), status, from and to dates, Reset. */
@Composable
private fun Filters(vm: RequestsViewModel, campuses: List<CampusOption>) {
    val focus = LocalFocusManager.current
    val earliest = remember { LocalDate.of(2020, 1, 1) }
    val latest = remember { LocalDate.now().plusYears(3) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = vm.query,
            onValueChange = vm::setSearch,
            placeholder = { Text("Search title, reference, or venue") },
            leadingIcon = { Icon(AppIcons.Search, null, tint = MaterialTheme.webColors.muted, modifier = Modifier.size(20.dp)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); vm.reload() }),
            modifier = Modifier.fillMaxWidth(),
        )
        if (campuses.isNotEmpty()) {
            DropdownField(
                label = "Campus",
                selectedText = campuses.firstOrNull { it.id == vm.campus }?.name ?: "All campuses",
                items = listOf<Int?>(null) + campuses.map { it.id },
                itemText = { id -> campuses.firstOrNull { it.id == id }?.name ?: "All campuses" },
                onSelect = { vm.filterByCampus(it?.toString()) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        DropdownField(
            label = "Status",
            selectedText = RequestFormat.statuses.firstOrNull { it.first == vm.status }?.second ?: "All statuses",
            items = listOf<String?>(null) + RequestFormat.statuses.map { it.first },
            itemText = { k -> RequestFormat.statuses.firstOrNull { it.first == k }?.second ?: "All statuses" },
            onSelect = vm::setStatusFilter,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DateField("From", vm.dateFrom.orEmpty(), { vm.filterByDates(it.ifEmpty { null }, vm.dateTo) }, earliest, latest, Modifier.weight(1f), clearable = true)
            DateField("To", vm.dateTo.orEmpty(), { vm.filterByDates(vm.dateFrom, it.ifEmpty { null }) }, earliest, latest, Modifier.weight(1f), clearable = true)
        }
        TextButton(onClick = vm::resetFilters, enabled = vm.hasFilters || vm.group != null, modifier = Modifier.align(Alignment.End)) {
            Text("Reset")
        }
    }
}

private fun LazyListScope.listBody(
    vm: RequestsViewModel,
    isRequester: Boolean,
    role: String,
    isOsas: Boolean,
    onOpen: (Int) -> Unit,
    onNewRequest: () -> Unit,
) {
    when {
        vm.loading && vm.items.isEmpty() -> item {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        vm.listError != null && vm.items.isEmpty() -> item { CenteredMessage(vm.listError!!, "Try again") { vm.reload() } }
        vm.items.isEmpty() -> item { EmptyList(vm, isRequester, onNewRequest) }
        else -> {
            item {
                Text(
                    "Showing 1–${vm.items.size} of ${vm.total}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.webColors.muted,
                )
            }
            items(vm.items, key = { it.id }) { r ->
                ActivityRow(r, showSubmitter = role != "student_rep", showCampus = isOsas) { onOpen(r.id) }
            }
            item {
                when {
                    vm.listError != null -> CenteredMessage(vm.listError!!, "Try again") { vm.loadMore() }
                    vm.hasMore -> {
                        LaunchedEffect(vm.items.size) { vm.loadMore() }
                        Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                        }
                    }
                }
            }
        }
    }
}

/** .act-empty: the website's empty-list messages. */
@Composable
private fun EmptyList(vm: RequestsViewModel, isRequester: Boolean, onNewRequest: () -> Unit) {
    val web = MaterialTheme.webColors
    val groupLabel = mapOf(
        "upcoming" to "upcoming activities", "pending" to "requests pending review",
        "signing" to "awaiting signatures", "approved" to "approved activities",
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 20.dp),
    ) {
        Icon(AppIcons.Clipboard, null, tint = web.muted, modifier = Modifier.size(32.dp))
        when {
            vm.group != null && !vm.hasFilters -> {
                Text("No ${groupLabel[vm.group]}", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                Text("Show all activities", color = web.activeText, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { vm.filterByGroup(null) })
            }
            vm.hasFilters -> {
                Text("No activities match your filters", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                Text("Try a different keyword, status, or date range.", color = web.muted, textAlign = TextAlign.Center)
            }
            else -> {
                Text("No activity requests yet", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                Text(
                    if (isRequester) "Requests you submit will appear here." else "Requests will appear here once they are submitted.",
                    color = web.muted, textAlign = TextAlign.Center,
                )
                if (isRequester) Button(onClick = onNewRequest, modifier = Modifier.padding(top = 8.dp)) { Text("New activity request") }
            }
        }
    }
}

@Composable
private fun CenteredMessage(text: String, button: String?, onClick: (() -> Unit)?) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(32.dp),
    ) {
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.webColors.muted)
        if (button != null && onClick != null) OutlinedButton(onClick = onClick) { Text(button) }
    }
}
